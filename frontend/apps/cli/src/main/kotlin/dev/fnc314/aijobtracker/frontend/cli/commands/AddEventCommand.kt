package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.SetOptions
import com.google.protobuf.Timestamp as ProtoTimestamp
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.records.EventActor
import dev.fnc314.aijobtracker.records.TrackerEvent
import dev.fnc314.aijobtracker.records.TrackerEventType
import dev.fnc314.aijobtracker.records.parser.ApplicationTimelineProjector
import dev.fnc314.aijobtracker.records.parser.EventChainBuilder
import java.time.Instant
import java.util.UUID

internal class AddEventCommand : CliktCommand(name = "event") {
    private val applicationId: String by argument("id", help = "Application slug ID")
    private val eventType: String by argument("event_type", help = "Event type name (e.g. SEND_FOLLOW_UP, INTERVIEW)")
    private val note: String? by option("--note", help = "Optional context note")
    private val emailMessageId: String? by option("--email-message-id", help = "Associated email message ID")

    override fun run() {
        val t = Terminal()
        RemoteDataSourceProvider.assertWritesAllowed("timeline event append")

        val db = RemoteDataSourceProvider.remote
        val docRef = db.collection("applications").document(applicationId)
        if (!docRef.get().get().exists()) {
            t.println(red("Application not found: $applicationId"))
            return
        }

        val eventsColl = docRef.collection("events")
        val existingEvents = eventsColl.get().get().documents.map { doc ->
            TrackerEventMapper.mapDocToTrackerEvent(
                id = doc.id,
                data = doc.data,
                includeStatusFields = false,
                includeNote = false,
            )
        }

        val nowInstant = Instant.now()
        val chained = buildChainedEvent(existingEvents, nowInstant)
        persistEvent(eventsColl, chained, nowInstant)
        updateParentProjections(docRef, existingEvents + chained)

        val emailSuffix = emailMessageId?.let { " (linked email: $it)" }.orEmpty()
        t.println(green("✓ Successfully appended cryptographic event ${chained.type.name} (#${chained.sequenceNumber}) to $applicationId$emailSuffix"))
    }

    private fun buildChainedEvent(existingEvents: List<TrackerEvent>, nowInstant: Instant): TrackerEvent {
        val resolvedType = TrackerEventType.entries.firstOrNull { it.name == eventType.uppercase() }
            ?: TrackerEventType.ADD_NOTE
        val incomingBuilder = TrackerEvent.newBuilder()
            .setId(UUID.randomUUID().toString())
            .setApplicationId(applicationId)
            .setActor(EventActor.ACTOR_USER)
            .setType(resolvedType)
            .setCreatedAt(
                ProtoTimestamp.newBuilder()
                    .setSeconds(nowInstant.epochSecond)
                    .setNanos(nowInstant.nano)
                    .build(),
            )
        note?.let { incomingBuilder.setNote(it) }
        emailMessageId?.let { incomingBuilder.setEmailMessageId(it) }

        return EventChainBuilder.computeNextLink(
            existingEvents = existingEvents,
            newEvent = incomingBuilder.build(),
            applicationId = applicationId,
        )
    }

    private fun persistEvent(
        eventsColl: com.google.cloud.firestore.CollectionReference,
        chained: TrackerEvent,
        nowInstant: Instant,
    ) {
        val eventData = mutableMapOf<String, Any?>(
            "eventId" to chained.id,
            "ts" to nowInstant.toString(),
            "date" to nowInstant.toString().substringBefore("T"),
            "type" to chained.type.name,
            "actor" to chained.actor.name,
            "sequenceNumber" to chained.sequenceNumber,
            "prevEventHash" to chained.prevEventHash,
            "eventHash" to chained.eventHash,
        )
        note?.let { eventData["note"] = it }
        emailMessageId?.let { eventData["emailMessageId"] = it }
        eventsColl.document(chained.id).set(eventData).get()
    }

    private fun updateParentProjections(
        docRef: com.google.cloud.firestore.DocumentReference,
        updatedEvents: List<TrackerEvent>,
    ) {
        val timeline = ApplicationTimelineProjector.projectTimeline(updatedEvents)
        val confirmation = ApplicationTimelineProjector.projectSubmissionConfirmation(null, updatedEvents)
        val counters = ApplicationTimelineProjector.projectCounters(updatedEvents)
        val parentUpdate = mapOf<String, Any?>(
            "updatedAt" to Timestamp.now(),
            "timeline" to TrackerEventMapper.buildTimelineMap(timeline),
            "submissionConfirmation" to TrackerEventMapper.buildSubmissionConfirmationMap(confirmation),
            "counters" to counters,
        )
        docRef.set(parentUpdate, SetOptions.merge()).get()
    }
}
