package dev.fnc314.aijobtracker.records.parser

import com.google.protobuf.Timestamp
import dev.fnc314.aijobtracker.records.EventActor
import dev.fnc314.aijobtracker.records.ScrapePortals
import dev.fnc314.aijobtracker.records.ScrapeQuery
import dev.fnc314.aijobtracker.records.ScrapeSession
import dev.fnc314.aijobtracker.records.ScrapeSessionCounts
import dev.fnc314.aijobtracker.records.ScrapeSessionStatus
import java.time.Instant

/**
 * Functional builder and mapper for [ScrapeSession] protobuf messages and [ScrapeSessionRecord] models.
 */
public object ScrapeSessionRecordBuilder {

  /**
   * Converts a [ScrapeSessionRecord] JSON contract into a [ScrapeSession] protobuf message.
   *
   * @param record Canonical scrape session record.
   * @return Populated [ScrapeSession] protobuf message.
   */
  public fun toProto(record: ScrapeSessionRecord): ScrapeSession {
    val sessionUuid = record.sessionId.ifBlank { UuidGenerator.newUuid() }
    val createdTs = parseTimestamp(record.createdAt)
    val completedTs = parseTimestamp(record.completedAt)

    return ScrapeSession.newBuilder()
      .setSessionId(sessionUuid)
      .setTriggeredBy(parseActor(record.triggeredBy))
      .setStatus(parseStatus(record.status))
      .setQuery(
        ScrapeQuery.newBuilder()
          .addAllTerms(record.query.terms)
          .setLocation(record.query.location)
          .build(),
      )
      .setPortals(
        ScrapePortals.newBuilder()
          .addAllRequested(record.portals.requested)
          .addAllSucceeded(record.portals.succeeded)
          .putAllFailed(record.portals.failed)
          .build(),
      )
      .setCounts(
        ScrapeSessionCounts.newBuilder()
          .setDiscovered(record.counts.discovered)
          .setNewPostings(record.counts.newPostings)
          .setDuplicates(record.counts.duplicates)
          .setMassPostingGroups(record.counts.massPostingGroups)
          .build(),
      )
      .addAllPostingUuids(record.postingUuids)
      .setCreatedAt(createdTs)
      .setCompletedAt(completedTs)
      .build()
  }

  /**
   * Converts a [ScrapeSession] protobuf message into a canonical [ScrapeSessionRecord].
   *
   * @param proto Protobuf scrape session payload.
   * @return Nested JSON-ready [ScrapeSessionRecord].
   */
  public fun fromProto(proto: ScrapeSession): ScrapeSessionRecord =
    ScrapeSessionRecord(
      sessionId = proto.sessionId,
      triggeredBy = proto.triggeredBy.name,
      status = proto.status.name,
      query = ScrapeQueryRecord(
        terms = proto.query.termsList,
        location = proto.query.location,
      ),
      portals = ScrapePortalsRecord(
        requested = proto.portals.requestedList,
        succeeded = proto.portals.succeededList,
        failed = proto.portals.failedMap,
      ),
      counts = ScrapeSessionCountsRecord(
        discovered = proto.counts.discovered,
        newPostings = proto.counts.newPostings,
        duplicates = proto.counts.duplicates,
        massPostingGroups = proto.counts.massPostingGroups,
      ),
      postingUuids = proto.postingUuidsList,
      createdAt = formatTimestamp(proto.createdAt),
      completedAt = formatTimestamp(proto.completedAt),
    )

  /**
   * Converts a [ScrapeSession] protobuf message into a nested remote persistence map.
   *
   * @param session Protobuf scrape session message.
   * @return Map suitable for remote document writes with nested `query`, `portals`, and `counts`.
   */
  public fun toRemoteMap(session: ScrapeSession): Map<String, Any?> =
    mapOf(
      "sessionId" to session.sessionId,
      "triggeredBy" to session.triggeredBy.wireKey.ifBlank { session.triggeredBy.name },
      "status" to session.status.wireKey.ifBlank { session.status.name },
      "query" to mapOf(
        "terms" to session.query.termsList,
        "location" to session.query.location,
      ),
      "portals" to mapOf(
        "requested" to session.portals.requestedList,
        "succeeded" to session.portals.succeededList,
        "failed" to session.portals.failedMap,
      ),
      "counts" to mapOf(
        "discovered" to session.counts.discovered,
        "newPostings" to session.counts.newPostings,
        "duplicates" to session.counts.duplicates,
        "massPostingGroups" to session.counts.massPostingGroups,
      ),
      "postingUuids" to session.postingUuidsList,
      "createdAt" to session.createdAt.seconds,
      "completedAt" to session.completedAt.seconds,
    )

  private fun parseTimestamp(raw: String): Timestamp {
    if (raw.isBlank()) {
      val now = Instant.now()
      return Timestamp.newBuilder()
        .setSeconds(now.epochSecond)
        .setNanos(now.nano)
        .build()
    }
    return runCatching {
      val parsed = Instant.parse(raw.trim())
      Timestamp.newBuilder()
        .setSeconds(parsed.epochSecond)
        .setNanos(parsed.nano)
        .build()
    }.getOrElse {
      TimestampConverter.isoToTimestamp(raw.trim())
    }
  }

  private fun formatTimestamp(ts: Timestamp): String {
    if (ts.seconds == 0L && ts.nanos == 0) return ""
    return Instant.ofEpochSecond(ts.seconds, ts.nanos.toLong()).toString()
  }

  private fun parseActor(raw: String): EventActor =
    when (raw.trim().uppercase()) {
      "USER", "ACTOR_USER" -> EventActor.ACTOR_USER
      "AGENT", "ACTOR_AGENT" -> EventActor.ACTOR_AGENT
      "EMAIL_SYNC", "ACTOR_EMAIL_SYNC" -> EventActor.ACTOR_EMAIL_SYNC
      "IMPORT", "ACTOR_IMPORT" -> EventActor.ACTOR_IMPORT
      "SCHEDULER", "ACTOR_SCHEDULER" -> EventActor.ACTOR_SCHEDULER
      else -> EventActor.EVENT_ACTOR_UNSPECIFIED
    }

  private fun parseStatus(raw: String): ScrapeSessionStatus =
    when (raw.trim().uppercase()) {
      "SCRAPE_RUNNING" -> ScrapeSessionStatus.SCRAPE_RUNNING
      "SCRAPE_COMPLETED" -> ScrapeSessionStatus.SCRAPE_COMPLETED
      "SCRAPE_PARTIAL_FAILURE" -> ScrapeSessionStatus.SCRAPE_PARTIAL_FAILURE
      "SCRAPE_FAILED" -> ScrapeSessionStatus.SCRAPE_FAILED
      else -> ScrapeSessionStatus.SCRAPE_SESSION_STATUS_UNSPECIFIED
    }
}
