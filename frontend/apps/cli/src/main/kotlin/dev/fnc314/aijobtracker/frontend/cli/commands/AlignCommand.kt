package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.records.TrackerEvent
import dev.fnc314.aijobtracker.records.TrackerStatus
import dev.fnc314.aijobtracker.records.parser.ApplicationTimelineProjector
import dev.fnc314.aijobtracker.records.parser.EventChainBuilder

internal class AlignCommand : CliktCommand(name = "align") {
    private val applicationId: String? by argument("id", help = "Optional target application ID to align a single record").optional()
    private val dryRun: Boolean by option("--dry-run", help = "Report only without writing changes").flag(default = false)

    override fun run() {
        val t = Terminal()
        t.println(cyan("=== Aligning Job Application Records ==="))
        if (dryRun) {
            t.println(yellow("[DRY RUN MODE] Changes will not be persisted to Firestore."))
        } else {
            RemoteDataSourceProvider.assertWritesAllowed("application alignment")
        }

        val appsToProcess = loadApplicationsToAlign(RemoteDataSourceProvider.remote, t) ?: return
        var alignedCount = 0
        for (appDoc in appsToProcess) {
            alignApplication(appDoc, t)
            alignedCount++
        }
        t.println(green("✓ Aligned $alignedCount application record(s)."))
    }

    private fun loadApplicationsToAlign(db: Firestore, t: Terminal): List<DocumentSnapshot>? {
        val targetId = applicationId?.takeIf { it.isNotBlank() }
        return if (targetId != null) {
            val doc = db.collection("applications").document(targetId).get().get()
            if (!doc.exists()) {
                t.println(yellow("Application not found: $targetId"))
                null
            } else {
                listOf(doc)
            }
        } else {
            db.collection("applications").get().get().documents
        }
    }

    private fun alignApplication(appDoc: DocumentSnapshot, t: Terminal) {
        val appId = appDoc.reference.id
        val eventsColl = appDoc.reference.collection("events")
        val events = eventsColl.get().get().documents.map { doc ->
            TrackerEventMapper.mapDocToTrackerEvent(doc.id, doc.data)
        }
        val repairedEvents = repairEventChainIfNeeded(eventsColl, appId, events, t)
        val updates = buildAlignedParentUpdate(repairedEvents)

        if (!dryRun) {
            updates["updatedAt"] = Timestamp.now()
            appDoc.reference.set(updates, SetOptions.merge()).get()
        }
    }

    private fun repairEventChainIfNeeded(
        eventsColl: com.google.cloud.firestore.CollectionReference,
        appId: String,
        events: List<TrackerEvent>,
        t: Terminal,
    ): List<TrackerEvent> {
        val seqCounts = events.map { it.sequenceNumber }.toSet()
        val allSameSeq = events.size > 1 && seqCounts.size <= 1
        val hasMissingHashes = events.any { it.eventHash.isBlank() || it.prevEventHash.isBlank() }
        val hasInvalidGenesis = events.any { it.sequenceNumber > 1 && it.prevEventHash == EventChainBuilder.GENESIS_PREV_HASH }
        val needsChainRepair = events.size > 1 && (allSameSeq || hasMissingHashes || hasInvalidGenesis)
        if (!needsChainRepair) return events

        val repairedEvents = EventChainBuilder.chainEvents(events, appId)
        if (!dryRun) {
            t.println(yellow("  Repairing hash chain for $appId (${repairedEvents.size} events)"))
            for (repaired in repairedEvents) {
                val updateData = mapOf<String, Any?>(
                    "sequenceNumber" to repaired.sequenceNumber,
                    "prevEventHash" to repaired.prevEventHash,
                    "eventHash" to repaired.eventHash,
                )
                eventsColl.document(repaired.id).set(updateData, SetOptions.merge()).get()
            }
        }
        return repairedEvents
    }

    private fun buildAlignedParentUpdate(repairedEvents: List<TrackerEvent>): MutableMap<String, Any?> {
        val timeline = ApplicationTimelineProjector.projectTimeline(repairedEvents)
        val confirmation = ApplicationTimelineProjector.projectSubmissionConfirmation(null, repairedEvents)
        val counters = ApplicationTimelineProjector.projectCounters(repairedEvents)
        val notesRendered = ApplicationTimelineProjector.projectNotes(repairedEvents)
        val latestStatus = ApplicationTimelineProjector.latestStatus(repairedEvents)

        val updates = mutableMapOf<String, Any?>(
            "notesRendered" to notesRendered,
            "timeline" to TrackerEventMapper.buildTimelineMap(timeline),
            "submissionConfirmation" to TrackerEventMapper.buildSubmissionConfirmationMap(confirmation),
            "counters" to counters,
            "schemaVersion" to ALIGNED_SCHEMA_VERSION,
        )
        if (latestStatus != null && latestStatus != TrackerStatus.TRACKER_STATUS_UNSPECIFIED) {
            updates["status"] = latestStatus.name
        }
        return updates
    }

    private companion object {
        private const val ALIGNED_SCHEMA_VERSION = 10
    }
}
