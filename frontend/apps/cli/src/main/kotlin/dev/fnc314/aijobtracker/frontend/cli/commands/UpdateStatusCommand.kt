package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.protobuf.Timestamp as ProtoTimestamp
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.records.EventActor
import dev.fnc314.aijobtracker.records.TrackerEvent
import dev.fnc314.aijobtracker.records.TrackerEventType
import dev.fnc314.aijobtracker.records.TrackerStatus
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.parser.EventChainBuilder
import dev.fnc314.aijobtracker.records.parser.StatusNormalizer
import java.time.Instant
import java.util.UUID

internal class UpdateStatusCommand : CliktCommand(name = "status") {
    private val applicationId: String by argument("id", help = "Application slug ID")
    private val newStatus: String by argument("status", help = "New funnel status value")
    private val note: String? by option("--note", help = "Optional context note")

    override fun run() {
        val t = Terminal()
        RemoteDataSourceProvider.assertWritesAllowed("status change")

        val db = RemoteDataSourceProvider.remote
        val docRef = db.collection("applications").document(applicationId)
        val snap = docRef.get().get()
        if (!snap.exists()) {
            t.println(red("Application not found: $applicationId"))
            return
        }

        val targetStatus = TrackerStatus.entries.firstOrNull { it.name == newStatus.uppercase() } ?: run {
            t.println(red("Invalid target status: $newStatus (must be a valid TrackerStatus enum value)"))
            return
        }

        val previousStatus = snap.getString("status") ?: "UNKNOWN"
        validateStatusTransition(previousStatus, t)

        val now = Timestamp.now()
        val nowInstant = Instant.ofEpochSecond(now.seconds, now.nanos.toLong())
        val eventsColl = docRef.collection("events")
        val existingEvents = eventsColl.get().get().documents.map { doc ->
            TrackerEventMapper.mapDocToTrackerEvent(doc.id, doc.data, includeNote = false)
        }

        val chained = buildStatusEvent(existingEvents, previousStatus, targetStatus, nowInstant)
        persistStatusEvent(eventsColl, chained, previousStatus, nowInstant)
        updateParentStatus(docRef, now)
        recalculateCompanyMetricsIfApplicable(snap, t)

        t.println(green("✓ Successfully updated $applicationId status: $previousStatus -> $newStatus"))
    }

    private fun validateStatusTransition(previousStatus: String, t: Terminal) {
        if (!StatusNormalizer.canTransitionStatus(previousStatus, newStatus)) {
            t.println(
                red(
                    "Error: cannot regress '$applicationId' from post-submission status '$previousStatus' " +
                        "back to pre-submission status '$newStatus'. Submitted application packets are immutable.",
                ),
            )
            throw ProgramResult(1)
        }
    }

    private fun buildStatusEvent(
        existingEvents: List<TrackerEvent>,
        previousStatus: String,
        targetStatus: TrackerStatus,
        nowInstant: Instant,
    ): TrackerEvent {
        val resolvedFrom = TrackerStatus.entries.firstOrNull { it.name == previousStatus.uppercase() }
            ?: TrackerStatus.TRACKER_STATUS_UNSPECIFIED
        val incomingBuilder = TrackerEvent.newBuilder()
            .setId(UUID.randomUUID().toString())
            .setApplicationId(applicationId)
            .setActor(EventActor.ACTOR_USER)
            .setType(TrackerEventType.CORRECT_STATUS)
            .setStatusFrom(resolvedFrom)
            .setStatusTo(targetStatus)
            .setCreatedAt(
                ProtoTimestamp.newBuilder()
                    .setSeconds(nowInstant.epochSecond)
                    .setNanos(nowInstant.nano)
                    .build(),
            )
        note?.let { incomingBuilder.setNote(it) }
        return EventChainBuilder.computeNextLink(
            existingEvents = existingEvents,
            newEvent = incomingBuilder.build(),
            applicationId = applicationId,
        )
    }

    private fun persistStatusEvent(
        eventsColl: com.google.cloud.firestore.CollectionReference,
        chained: TrackerEvent,
        previousStatus: String,
        nowInstant: Instant,
    ) {
        val eventData = mutableMapOf<String, Any?>(
            "eventId" to chained.id,
            "ts" to nowInstant.toString(),
            "type" to chained.type.name,
            "eventType" to chained.type.name,
            "actor" to chained.actor.name,
            "sequenceNumber" to chained.sequenceNumber,
            "prevEventHash" to chained.prevEventHash,
            "eventHash" to chained.eventHash,
            "statusFrom" to previousStatus,
            "statusTo" to newStatus,
        )
        note?.let { eventData["note"] = it }
        eventsColl.document(chained.id).set(eventData).get()
    }

    private fun updateParentStatus(docRef: com.google.cloud.firestore.DocumentReference, now: Timestamp) {
        docRef.update(
            mapOf(
                "status" to newStatus,
                "isOpen" to !TrackerEventMapper.isTerminalStatus(newStatus),
                "updatedAt" to now,
            ),
        ).get()
    }

    private fun recalculateCompanyMetricsIfApplicable(snap: DocumentSnapshot, t: Terminal) {
        val rawCompanyId = snap.getString("companyId")?.takeIf { it.isNotBlank() }
        val rawCompanyName = snap.getString("company")?.takeIf { it.isNotBlank() }
        val targetCompanyId = when {
            rawCompanyId != null -> DocumentIdGenerator.slug(rawCompanyId, fallback = rawCompanyId)
            rawCompanyName != null -> DocumentIdGenerator.slug(rawCompanyName, fallback = "unknown")
            else -> null
        }
        if (!targetCompanyId.isNullOrBlank() && targetCompanyId != "unknown") {
            TrackerEventMapper.recalculateCompanyMetricsSafely(targetCompanyId, t)
        }
    }
}
