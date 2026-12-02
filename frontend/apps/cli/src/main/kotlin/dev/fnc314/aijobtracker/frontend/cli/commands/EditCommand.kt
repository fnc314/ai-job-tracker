package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.SetOptions
import com.google.protobuf.Timestamp as ProtoTimestamp
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.records.EventActor
import dev.fnc314.aijobtracker.records.TrackerEvent
import dev.fnc314.aijobtracker.records.TrackerEventType
import dev.fnc314.aijobtracker.records.TrackerStatus
import dev.fnc314.aijobtracker.records.parser.EventChainBuilder
import java.time.Instant
import java.util.UUID

internal class EditCommand : CliktCommand(name = "edit") {
    private val applicationId: String by argument("id", help = "Application slug ID")
    private val company: String? by option("--company", help = "New company name")
    private val role: String? by option("--role", help = "New role title")
    private val status: String? by option("--status", help = "New funnel status")
    private val channel: String? by option("--channel", help = "Application channel")
    private val jobUrl: String? by option("--job-url", help = "Job posting URL")
    private val note: String? by option("--note", help = "Optional context note for the event")

    override fun run() {
        val t = Terminal()
        RemoteDataSourceProvider.assertWritesAllowed("edit application")

        val db = RemoteDataSourceProvider.remote
        val docRef = db.collection("applications").document(applicationId)
        val snap = docRef.get().get()
        if (!snap.exists()) {
            t.println(red("Application not found: $applicationId"))
            return
        }

        val updates = buildUpdatesMap()
        if (updates.isEmpty()) {
            t.println(yellow("No changes specified. Use --company, --role, --status, --channel, or --job-url."))
            return
        }
        updates["updatedAt"] = Timestamp.now()

        val eventsColl = docRef.collection("events")
        val existingEvents = eventsColl.get().get().documents.map { doc ->
            TrackerEventMapper.mapDocToTrackerEvent(doc.id, doc.data, includeNote = false)
        }
        val previousStatus = snap.getString("status") ?: "UNKNOWN"
        val nowInstant = Timestamp.now().let { Instant.ofEpochSecond(it.seconds, it.nanos.toLong()) }
        val chained = buildChainedEvent(existingEvents, previousStatus, nowInstant)

        persistEditEvent(eventsColl, chained, previousStatus, nowInstant)
        docRef.set(updates, SetOptions.merge()).get()

        val updatedKeys = updates.keys.filter { it != "updatedAt" }.joinToString(", ")
        t.println(green("✓ Successfully updated $applicationId: $updatedKeys"))
    }

    private fun buildUpdatesMap(): MutableMap<String, Any> {
        val updates = mutableMapOf<String, Any>()
        company?.let { updates["company"] = it }
        role?.let { updates["role"] = it }
        channel?.let { updates["channel"] = it }
        jobUrl?.let { updates["jobUrl"] = it }
        status?.let { targetStatus ->
            updates["status"] = targetStatus
            updates["isOpen"] = !TrackerEventMapper.isTerminalStatus(targetStatus)
        }
        return updates
    }

    private fun buildChainedEvent(
        existingEvents: List<TrackerEvent>,
        previousStatus: String,
        nowInstant: Instant,
    ): TrackerEvent {
        val eventType = if (status != null) TrackerEventType.CORRECT_STATUS else TrackerEventType.ADD_NOTE
        val incomingBuilder = TrackerEvent.newBuilder()
            .setId(UUID.randomUUID().toString())
            .setApplicationId(applicationId)
            .setActor(EventActor.ACTOR_USER)
            .setType(eventType)
            .setCreatedAt(
                ProtoTimestamp.newBuilder()
                    .setSeconds(nowInstant.epochSecond)
                    .setNanos(nowInstant.nano)
                    .build(),
            )
        note?.let { incomingBuilder.setNote(it) }
        status?.let { targetStatus ->
            val resolvedFrom = TrackerStatus.entries.firstOrNull { it.name == previousStatus.uppercase() }
                ?: TrackerStatus.TRACKER_STATUS_UNSPECIFIED
            incomingBuilder.setStatusFrom(resolvedFrom)
            incomingBuilder.setStatusTo(TrackerStatus.valueOf(targetStatus.uppercase()))
        }
        return EventChainBuilder.computeNextLink(
            existingEvents = existingEvents,
            newEvent = incomingBuilder.build(),
            applicationId = applicationId,
        )
    }

    private fun persistEditEvent(
        eventsColl: com.google.cloud.firestore.CollectionReference,
        chained: TrackerEvent,
        previousStatus: String,
        nowInstant: Instant,
    ) {
        val eventData = mutableMapOf<String, Any?>(
            "eventId" to chained.id,
            "ts" to nowInstant.toString(),
            "type" to chained.type.name,
            "actor" to chained.actor.name,
            "sequenceNumber" to chained.sequenceNumber,
            "prevEventHash" to chained.prevEventHash,
            "eventHash" to chained.eventHash,
        )
        note?.let { eventData["note"] = it }
        status?.let { targetStatus ->
            eventData["statusFrom"] = previousStatus
            eventData["statusTo"] = targetStatus
        }
        eventsColl.document(chained.id).set(eventData).get()
    }
}
