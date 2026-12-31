package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.Timestamp
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.FirestoreException
import com.google.cloud.firestore.SetOptions
import com.google.cloud.firestore.Transaction
import com.google.firebase.FirebaseException
import dev.fnc314.aijobtracker.backend.BackendBootstrap
import dev.fnc314.aijobtracker.records.EventActor
import dev.fnc314.aijobtracker.records.SubmissionConfirmation
import dev.fnc314.aijobtracker.records.Timeline
import dev.fnc314.aijobtracker.records.TrackerEvent
import dev.fnc314.aijobtracker.records.TrackerEventType
import dev.fnc314.aijobtracker.records.TrackerStatus
import dev.fnc314.aijobtracker.records.parser.ApplicationTimelineProjector
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.parser.EventChainBuilder
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID
import java.util.concurrent.ExecutionException
import com.google.protobuf.Timestamp as ProtoTimestamp

/**
 * Handles transactional event appending, hash chaining, and timeline projection alignment.
 */
internal object EventTimelineService {
  /** Atomically appends a hash-chained event to [applicationId], updates projections, and refreshes company metrics. */
  internal fun appendEventTransactional(
    applicationId: String,
    eventPayload: Map<String, Any?>,
    idempotencyKey: String?,
  ): Map<String, Any?> {
    val db = BackendBootstrap.remoteDatabase
    val appRef = db.collection("applications").document(applicationId)
    val eventsColl = appRef.collection("events")
    val targetEventId = idempotencyKey?.takeIf { it.isNotBlank() }
      ?: eventPayload["eventId"] as? String
      ?: UUID.randomUUID().toString()
    val incomingMessageId = eventPayload["emailMessageId"] as? String

    var companyIdToRefresh: String? = null
    val result = db.runTransaction<Map<String, Any?>> { transaction ->
      val outcome = executeAppendTransaction(
        transaction = transaction,
        appRef = appRef,
        eventsColl = eventsColl,
        applicationId = applicationId,
        targetEventId = targetEventId,
        incomingMessageId = incomingMessageId,
        eventPayload = eventPayload,
      )
      companyIdToRefresh = outcome.companyIdToRefresh
      outcome.response
    }.get()

    val refreshId = companyIdToRefresh
    if (!refreshId.isNullOrBlank() && refreshId != "unknown") {
      recalculateCompanyMetricsSafely(refreshId)
    }
    return result
  }

  private fun executeAppendTransaction(
    transaction: Transaction,
    appRef: DocumentReference,
    eventsColl: CollectionReference,
    applicationId: String,
    targetEventId: String,
    incomingMessageId: String?,
    eventPayload: Map<String, Any?>,
  ): AppendOutcome {
    val appSnap = transaction.get(appRef).get()
    if (!appSnap.exists()) {
      throw IllegalArgumentException("Application not found: $applicationId")
    }

    val existingEventSnap = transaction.get(eventsColl.document(targetEventId)).get()
    if (existingEventSnap.exists()) {
      return AppendOutcome(duplicateResponse(applicationId, targetEventId, existingEventSnap.data ?: emptyMap()))
    }

    val allEventsDocs = eventsColl.get().get().documents
    val duplicateByEmail = findDuplicateByMessageId(allEventsDocs, incomingMessageId)
    if (duplicateByEmail != null) {
      return AppendOutcome(duplicateResponse(applicationId, duplicateByEmail.id, duplicateByEmail.data.orEmpty()))
    }

    val existingEvents = allEventsDocs.map { doc -> mapToTrackerEvent(doc.id, doc.data) }
    val tsIso = (eventPayload["ts"] as? String) ?: (eventPayload["date"] as? String) ?: Instant.now().toString()
    val newEvent = buildNewProtoEvent(applicationId, targetEventId, eventPayload, incomingMessageId, tsIso)
    val chained = EventChainBuilder.computeNextLink(existingEvents, newEvent, applicationId)

    val eventDoc = buildEventDocumentMap(chained, tsIso)
    transaction.set(eventsColl.document(chained.id), eventDoc)
    transaction.set(
      appRef,
      buildParentApplicationUpdate(existingEvents + chained, includeUpdatedAt = true),
      SetOptions.merge(),
    )

    val refreshCompanyId = if (chained.statusTo != TrackerStatus.TRACKER_STATUS_UNSPECIFIED) {
      resolveCompanyIdFromSnap(appSnap)
    } else {
      null
    }
    return AppendOutcome(
      companyIdToRefresh = refreshCompanyId,
      response = mapOf(
        "status" to "SUCCESS",
        "applicationId" to applicationId,
        "eventId" to chained.id,
        "sequenceNumber" to chained.sequenceNumber,
        "eventHash" to chained.eventHash,
        "prevEventHash" to chained.prevEventHash,
        "event" to eventDoc,
      ),
    )
  }

  private fun duplicateResponse(
    applicationId: String,
    eventId: String,
    data: Map<String, Any?>,
  ): Map<String, Any?> = mapOf(
    "status" to "DUPLICATE",
    "event" to data,
    "applicationId" to applicationId,
    "eventId" to eventId,
  )

  private fun findDuplicateByMessageId(docs: List<DocumentSnapshot>, incomingMessageId: String?): DocumentSnapshot? {
    if (incomingMessageId.isNullOrBlank()) {
      return null
    }
    return docs.firstOrNull { it.data?.get("emailMessageId") == incomingMessageId }
  }

  private fun buildNewProtoEvent(
    applicationId: String,
    targetEventId: String,
    eventPayload: Map<String, Any?>,
    incomingMessageId: String?,
    tsIso: String,
  ): TrackerEvent {
    val builder = TrackerEvent.newBuilder()
      .setId(targetEventId)
      .setApplicationId(applicationId)
      .setType(parseEnumOrNull<TrackerEventType>(eventPayload["type"] as? String) ?: TrackerEventType.ADD_NOTE)
      .setActor(parseEnumOrNull<EventActor>(eventPayload["actor"] as? String) ?: EventActor.ACTOR_USER)

    parseEnumOrNull<TrackerStatus>(eventPayload["statusTo"] as? String)?.let(builder::setStatusTo)
    parseEnumOrNull<TrackerStatus>(eventPayload["statusFrom"] as? String)?.let(builder::setStatusFrom)
    (eventPayload["note"] as? String)?.let(builder::setNote)
    incomingMessageId?.let(builder::setEmailMessageId)

    val instant = parseInstantOrNull(tsIso) ?: Instant.now()
    builder.setCreatedAt(
      ProtoTimestamp.newBuilder()
        .setSeconds(instant.epochSecond)
        .setNanos(instant.nano)
        .build(),
    )
    return builder.build()
  }

  private fun buildEventDocumentMap(chained: TrackerEvent, tsIso: String): Map<String, Any?> {
    val eventDoc = mutableMapOf<String, Any?>(
      "eventId" to chained.id,
      "type" to chained.type.name,
      "actor" to chained.actor.name,
      "ts" to tsIso,
      "date" to tsIso.substringBefore("T"),
      "sequenceNumber" to chained.sequenceNumber,
      "prevEventHash" to chained.prevEventHash,
      "eventHash" to chained.eventHash,
    )
    if (chained.statusTo != TrackerStatus.TRACKER_STATUS_UNSPECIFIED) {
      eventDoc["statusTo"] = chained.statusTo.name
    }
    if (chained.statusFrom != TrackerStatus.TRACKER_STATUS_UNSPECIFIED) {
      eventDoc["statusFrom"] = chained.statusFrom.name
    }
    if (chained.note.isNotBlank()) {
      eventDoc["note"] = chained.note
    }
    if (chained.emailMessageId.isNotBlank()) {
      eventDoc["emailMessageId"] = chained.emailMessageId
    }
    return eventDoc
  }

  private fun resolveCompanyIdFromSnap(appSnap: DocumentSnapshot): String? {
    val rawCompanyId = appSnap.getString("companyId")?.takeIf { it.isNotBlank() }
    val rawCompanyName = appSnap.getString("company")?.takeIf { it.isNotBlank() }
    return when {
      rawCompanyId != null -> DocumentIdGenerator.slug(rawCompanyId, fallback = rawCompanyId)
      rawCompanyName != null -> DocumentIdGenerator.slug(rawCompanyName, fallback = "unknown")
      else -> null
    }
  }

  private fun recalculateCompanyMetricsSafely(companyId: String) {
    try {
      CompanyMetricsService.recalculateCompanyMetrics(companyId)
    } catch (e: FirestoreException) {
      println("Warning: recalculateCompanyMetrics after status change: ${e.message}")
    } catch (e: FirebaseException) {
      println("Warning: recalculateCompanyMetrics after status change: ${e.message}")
    } catch (e: ExecutionException) {
      println("Warning: recalculateCompanyMetrics after status change: ${e.message}")
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      println("Warning: recalculateCompanyMetrics after status change: ${e.message}")
    } catch (e: IllegalArgumentException) {
      println("Warning: recalculateCompanyMetrics after status change: ${e.message}")
    } catch (e: IllegalStateException) {
      println("Warning: recalculateCompanyMetrics after status change: ${e.message}")
    }
  }

  /** Recomputes and optionally persists projected timeline, counters, and status fields for [applicationId]. */
  internal fun alignApplication(applicationId: String, dryRun: Boolean): Map<String, Any?> {
    val db = BackendBootstrap.remoteDatabase
    val appRef = db.collection("applications").document(applicationId)
    val snap = appRef.get().get()
    if (!snap.exists()) {
      throw IllegalArgumentException("Application not found: $applicationId")
    }

    val eventsDocs = appRef.collection("events").get().get().documents
    val existingEvents = eventsDocs.map { mapToTrackerEvent(it.id, it.data) }
    val updates = buildParentApplicationUpdate(existingEvents, includeUpdatedAt = !dryRun)

    if (!dryRun) {
      appRef.set(updates, SetOptions.merge()).get()
    }

    return mapOf(
      "status" to "SUCCESS",
      "applicationId" to applicationId,
      "dryRun" to dryRun,
      "updates" to updates,
    )
  }

  private fun buildParentApplicationUpdate(
    events: List<TrackerEvent>,
    includeUpdatedAt: Boolean,
  ): MutableMap<String, Any?> {
    val timeline = ApplicationTimelineProjector.projectTimeline(events)
    val submissionConfirmation = ApplicationTimelineProjector.projectSubmissionConfirmation(null, events)
    val counters = ApplicationTimelineProjector.projectCounters(events)
    val notesRendered = ApplicationTimelineProjector.projectNotes(events)
    val latestStatus = ApplicationTimelineProjector.latestStatus(events)

    val updates = mutableMapOf<String, Any?>(
      "notesRendered" to notesRendered,
      "timeline" to buildTimelineMap(timeline),
      "submissionConfirmation" to buildSubmissionConfirmationMap(submissionConfirmation),
      "counters" to counters,
    )
    if (latestStatus != null && latestStatus != TrackerStatus.TRACKER_STATUS_UNSPECIFIED) {
      updates["status"] = latestStatus.name
    }
    if (includeUpdatedAt) {
      updates["updatedAt"] = Timestamp.now()
    }
    return updates
  }

  private fun buildTimelineMap(timeline: Timeline): Map<String, Any?> = mapOf(
    "submittedAt" to formatProtoTimestampOrNull(timeline.hasSubmittedAt(), timeline.submittedAt.seconds),
    "submissionConfirmedAt" to formatProtoTimestampOrNull(
      timeline.hasSubmissionConfirmedAt(),
      timeline.submissionConfirmedAt.seconds,
    ),
    "firstActivityAt" to formatProtoTimestampOrNull(timeline.hasFirstActivityAt(), timeline.firstActivityAt.seconds),
    "lastActivityAt" to formatProtoTimestampOrNull(timeline.hasLastActivityAt(), timeline.lastActivityAt.seconds),
    "daysSinceActivity" to timeline.daysSinceActivity,
  )

  private fun buildSubmissionConfirmationMap(confirmation: SubmissionConfirmation): Map<String, Any?> = mapOf(
    "isConfirmed" to confirmation.isConfirmed,
    "confidence" to confirmation.confidence.name,
    "submittedAt" to formatProtoTimestampOrNull(confirmation.hasSubmittedAt(), confirmation.submittedAt.seconds),
    "confirmedAt" to formatProtoTimestampOrNull(confirmation.hasConfirmedAt(), confirmation.confirmedAt.seconds),
    "confirmationEmailMessageId" to confirmation.confirmationEmailMessageId.takeIf { it.isNotBlank() },
    "sourceSubject" to confirmation.sourceSubject.takeIf { it.isNotBlank() },
    "notes" to confirmation.notes.takeIf { it.isNotBlank() },
  )

  private fun formatProtoTimestampOrNull(hasTimestamp: Boolean, seconds: Long): String? =
    if (hasTimestamp && seconds > 0) {
      Instant.ofEpochSecond(seconds).toString()
    } else {
      null
    }

  private fun mapToTrackerEvent(id: String, data: Map<String, Any?>): TrackerEvent {
    val builder = TrackerEvent.newBuilder()
      .setId(id)
      .setType(parseEnumOrNull<TrackerEventType>(data["type"] as? String) ?: TrackerEventType.ADD_NOTE)
      .setActor(parseEnumOrNull<EventActor>(data["actor"] as? String) ?: EventActor.ACTOR_USER)

    parseEnumOrNull<TrackerStatus>(data["statusTo"] as? String)?.let(builder::setStatusTo)
    parseEnumOrNull<TrackerStatus>(data["statusFrom"] as? String)?.let(builder::setStatusFrom)
    (data["note"] as? String)?.let(builder::setNote)
    (data["emailMessageId"] as? String)?.let(builder::setEmailMessageId)
    (data["sequenceNumber"] as? Number)?.let { builder.setSequenceNumber(it.toLong()) }
    (data["prevEventHash"] as? String)?.let(builder::setPrevEventHash)
    (data["eventHash"] as? String)?.let(builder::setEventHash)

    val ts = (data["ts"] as? String) ?: (data["date"] as? String)
    parseInstantOrNull(ts)?.let { inst ->
      builder.setCreatedAt(
        ProtoTimestamp.newBuilder()
          .setSeconds(inst.epochSecond)
          .setNanos(inst.nano)
          .build(),
      )
    }
    return builder.build()
  }

  private inline fun <reified T : Enum<T>> parseEnumOrNull(raw: String?): T? {
    val normalized = raw?.uppercase() ?: return null
    return enumValues<T>().firstOrNull { it.name == normalized }
  }

  private fun parseInstantOrNull(raw: String?): Instant? {
    if (raw.isNullOrBlank()) {
      return null
    }
    return try {
      Instant.parse(raw)
    } catch (_: DateTimeParseException) {
      null
    }
  }

  /** Result of appending a timeline event along with any company needing metrics refresh. */
  private data class AppendOutcome(
    /** Serializable response map returned to the caller. */
    internal val response: Map<String, Any?>,
    /** Company slug whose metrics should be recalculated after the transaction, if status changed. */
    internal val companyIdToRefresh: String? = null,
  )
}
