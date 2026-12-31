package dev.fnc314.aijobtracker.records.parser

import dev.fnc314.aijobtracker.records.TrackerEvent
import dev.fnc314.aijobtracker.records.TrackerStatus
import java.time.Instant

/**
 * Pure domain logic for constructing, chaining, and verifying cryptographic
 * event hash chains (blockchain pattern) for job applications.
 */
public object EventChainBuilder {
  /**
   * Hash value representing the predecessor of the genesis (first) event in an application timeline.
   */
  public const val GENESIS_PREV_HASH: String = EventChainVerifier.GENESIS_PREV_HASH

  /**
   * Resolves the timestamp ISO string of an event for hash computation.
   */
  public fun resolveTimestampIso(event: TrackerEvent): String = if (event.hasCreatedAt()) {
    Instant
      .ofEpochSecond(
        event.createdAt.seconds,
        event.createdAt.nanos.toLong(),
      ).toString()
  } else {
    ""
  }

  /**
   * Given an existing sequence of events (which may be empty) and a new unchained event,
   * computes the next [TrackerEvent] with sequential [TrackerEvent.getSequenceNumber],
   * [TrackerEvent.getPrevEventHash], and SHA-256 [TrackerEvent.getEventHash].
   */
  public fun computeNextLink(
    existingEvents: List<TrackerEvent>,
    newEvent: TrackerEvent,
    applicationId: String,
  ): TrackerEvent {
    val sorted =
      existingEvents.sortedWith(
        compareBy<TrackerEvent> {
          if (it.sequenceNumber > 0) {
            it.sequenceNumber
          } else {
            Long.MAX_VALUE
          }
        }
          .thenBy { it.createdAt.seconds }
          .thenBy { it.id },
      )

    // Find the event with the highest sequence number that has a valid hash.
    // Events without hash chain fields (e.g. legacy CORRECT_STATUS) should be ignored
    // for chain resolution but still counted in the sequence.
    val chainedHead = sorted.asReversed().firstOrNull { it.eventHash.isNotBlank() }
    val maxSeq = sorted.maxOfOrNull { it.sequenceNumber } ?: 0L
    val headSeq = chainedHead?.sequenceNumber ?: 0L
    val nextSeq = maxSeq + 1L
    val prevHash = chainedHead?.eventHash ?: GENESIS_PREV_HASH
    val tsIso = resolveTimestampIso(newEvent)
    val statusToStr =
      if (newEvent.statusTo !=
        TrackerStatus.TRACKER_STATUS_UNSPECIFIED
      ) {
        newEvent.statusTo.name
      } else {
        null
      }

    val computedHash =
      EventChainVerifier.computeHash(
        sequenceNumber = nextSeq,
        prevEventHash = prevHash,
        eventId = newEvent.id,
        applicationId = applicationId,
        eventType = newEvent.type.name,
        timestampIso = tsIso,
        statusTo = statusToStr,
        actor = newEvent.actor.name,
      )

    return newEvent
      .toBuilder()
      .setApplicationId(applicationId)
      .setSequenceNumber(nextSeq)
      .setPrevEventHash(prevHash)
      .setEventHash(computedHash)
      .build()
  }

  /**
   * Takes an arbitrary collection of events for an application, sorts them chronologically,
   * and recalculates an unbroken hash chain from genesis to head.
   */
  public fun chainEvents(events: List<TrackerEvent>, applicationId: String): List<TrackerEvent> {
    val sorted =
      events.sortedWith(
        compareBy<TrackerEvent> {
          if (it.sequenceNumber > 0) {
            it.sequenceNumber
          } else {
            Long.MAX_VALUE
          }
        }
          .thenBy { it.createdAt.seconds }
          .thenBy { it.id },
      )

    val chained = mutableListOf<TrackerEvent>()
    var expectedPrevHash = GENESIS_PREV_HASH
    var expectedSequence = 1L

    for (event in sorted) {
      val tsIso = resolveTimestampIso(event)
      val statusToStr =
        if (event.statusTo !=
          TrackerStatus.TRACKER_STATUS_UNSPECIFIED
        ) {
          event.statusTo.name
        } else {
          null
        }

      val computedHash =
        EventChainVerifier.computeHash(
          sequenceNumber = expectedSequence,
          prevEventHash = expectedPrevHash,
          eventId = event.id,
          applicationId = applicationId,
          eventType = event.type.name,
          timestampIso = tsIso,
          statusTo = statusToStr,
          actor = event.actor.name,
        )

      val chainedEvent =
        event
          .toBuilder()
          .setApplicationId(applicationId)
          .setSequenceNumber(expectedSequence)
          .setPrevEventHash(expectedPrevHash)
          .setEventHash(computedHash)
          .build()

      chained.add(chainedEvent)
      expectedPrevHash = computedHash
      expectedSequence++
    }
    return chained
  }
}
