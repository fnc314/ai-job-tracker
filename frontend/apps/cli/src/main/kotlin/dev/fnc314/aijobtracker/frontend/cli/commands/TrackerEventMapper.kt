package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.FirestoreException
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.records.EventActor
import dev.fnc314.aijobtracker.records.SubmissionConfirmation
import dev.fnc314.aijobtracker.records.Timeline
import dev.fnc314.aijobtracker.records.TrackerEvent
import dev.fnc314.aijobtracker.records.TrackerEventType
import dev.fnc314.aijobtracker.records.TrackerStatus
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.concurrent.ExecutionException
import com.google.protobuf.Timestamp as ProtoTimestamp

/**
 * Shared mapper and projection utilities for Firestore tracker event documents in CLI commands.
 */
internal object TrackerEventMapper {
  private val TERMINAL_STATUSES = setOf(
    "OFFER_DECLINED",
    "HIRED",
    "REJECTED",
    "WITHDRAWN",
    "NO_RESPONSE",
  )

  /** Returns whether [status] represents a terminal application lifecycle state. */
  internal fun isTerminalStatus(status: String): Boolean = status.uppercase() in TERMINAL_STATUSES

  /** Converts a Firestore event document [data] map into a [TrackerEvent] protobuf message. */
  internal fun mapDocToTrackerEvent(
    id: String,
    data: Map<String, Any?>,
    includeStatusFields: Boolean = true,
    includeNote: Boolean = true,
  ): TrackerEvent {
    val builder = TrackerEvent.newBuilder().setId(id)
    val typeStr = (data["type"] as? String) ?: (data["eventType"] as? String) ?: "ADD_NOTE"
    val resolvedType = TrackerEventType.entries.firstOrNull { it.name == typeStr.uppercase() }
      ?: TrackerEventType.ADD_NOTE
    builder.setType(resolvedType)

    val actorStr = (data["actor"] as? String) ?: "ACTOR_USER"
    val resolvedActor = EventActor.entries.firstOrNull { it.name == actorStr.uppercase() }
      ?: EventActor.ACTOR_USER
    builder.setActor(resolvedActor)

    (data["sequenceNumber"] as? Number)?.let { builder.setSequenceNumber(it.toLong()) }
    (data["eventHash"] as? String)?.let { builder.setEventHash(it) }
    (data["prevEventHash"] as? String)?.let { builder.setPrevEventHash(it) }
    if (includeNote) {
      (data["note"] as? String)?.let { builder.setNote(it) }
    }
    if (includeStatusFields) {
      applyStatusFields(builder, data)
    }
    extractTimestampString(data)?.let { tsStr ->
      parseInstantOrNull(tsStr, id)?.let { inst ->
        builder.setCreatedAt(
          ProtoTimestamp.newBuilder()
            .setSeconds(inst.epochSecond)
            .setNanos(inst.nano)
            .build(),
        )
      }
    }
    return builder.build()
  }

  /** Serializes a projected [Timeline] protobuf into a Firestore-compatible map. */
  internal fun buildTimelineMap(timeline: Timeline): Map<String, Any?> = mapOf(
    "submittedAt" to formatProtoTimestamp(timeline.hasSubmittedAt(), timeline.submittedAt.seconds),
    "submissionConfirmedAt" to formatProtoTimestamp(
      timeline.hasSubmissionConfirmedAt(),
      timeline.submissionConfirmedAt.seconds,
    ),
    "firstActivityAt" to formatProtoTimestamp(timeline.hasFirstActivityAt(), timeline.firstActivityAt.seconds),
    "lastActivityAt" to formatProtoTimestamp(timeline.hasLastActivityAt(), timeline.lastActivityAt.seconds),
    "daysSinceActivity" to timeline.daysSinceActivity,
  )

  /** Serializes a projected [SubmissionConfirmation] protobuf into a Firestore-compatible map. */
  internal fun buildSubmissionConfirmationMap(confirmation: SubmissionConfirmation): Map<String, Any?> = mapOf(
    "isConfirmed" to confirmation.isConfirmed,
    "confidence" to confirmation.confidence.name,
    "submittedAt" to formatProtoTimestamp(confirmation.hasSubmittedAt(), confirmation.submittedAt.seconds),
    "confirmedAt" to formatProtoTimestamp(confirmation.hasConfirmedAt(), confirmation.confirmedAt.seconds),
    "confirmationEmailMessageId" to confirmation.confirmationEmailMessageId.takeIf { it.isNotBlank() },
    "sourceSubject" to confirmation.sourceSubject.takeIf { it.isNotBlank() },
  )

  /** Triggers company metrics recalculation for [companyId], printing a warning on failure. */
  internal fun recalculateCompanyMetricsSafely(companyId: String, t: Terminal) {
    try {
      BackendService.recalculateCompanyMetrics(companyId)
    } catch (e: ExecutionException) {
      t.println(yellow("Warning: could not recalculate company metrics for $companyId: ${e.message}"))
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      t.println(yellow("Warning: interrupted while recalculating company metrics for $companyId: ${e.message}"))
    } catch (e: FirestoreException) {
      t.println(yellow("Warning: could not recalculate company metrics for $companyId: ${e.message}"))
    } catch (e: IllegalStateException) {
      t.println(yellow("Warning: could not recalculate company metrics for $companyId: ${e.message}"))
    }
  }

  private fun applyStatusFields(builder: TrackerEvent.Builder, data: Map<String, Any?>) {
    (data["statusFrom"] as? String)?.takeIf { it.isNotBlank() }?.let { raw ->
      TrackerStatus.entries.firstOrNull { it.name == raw.uppercase() }?.let { builder.setStatusFrom(it) }
    }
    (data["statusTo"] as? String)?.takeIf { it.isNotBlank() }?.let { raw ->
      TrackerStatus.entries.firstOrNull { it.name == raw.uppercase() }?.let { builder.setStatusTo(it) }
    }
  }

  private fun extractTimestampString(data: Map<String, Any?>): String? =
    formatTimestampField(data["ts"]) ?: formatTimestampField(data["date"])

  private fun formatTimestampField(value: Any?): String? = when (value) {
    is String -> value.takeIf { it.isNotBlank() }
    is Timestamp -> Instant.ofEpochSecond(value.seconds, value.nanos.toLong()).toString()
    else -> null
  }

  private fun parseInstantOrNull(raw: String, eventId: String): Instant? = try {
    Instant.parse(raw)
  } catch (e: DateTimeParseException) {
    System.err.println("Warning: ignoring unparseable timestamp '$raw' for event '$eventId': ${e.message}")
    null
  }

  private fun formatProtoTimestamp(hasValue: Boolean, seconds: Long): String? = if (hasValue && seconds > 0) {
    Instant.ofEpochSecond(seconds).toString()
  } else {
    null
  }
}
