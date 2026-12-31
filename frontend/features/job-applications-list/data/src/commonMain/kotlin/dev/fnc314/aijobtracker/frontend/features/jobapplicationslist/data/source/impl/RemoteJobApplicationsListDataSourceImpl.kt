package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.ApplicationChannel
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.Timeline
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.util.InstantParser
import dev.fnc314.aijobtracker.frontend.core.data.util.RemoteLocationParser
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.RemoteJobApplicationsListDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Instant

/**
 * Default [RemoteJobApplicationsListDataSource] mapping remote application documents to [JobApplication] models.
 */
internal class RemoteJobApplicationsListDataSourceImpl(private val remoteDataSource: RemoteDataSource) :
  RemoteJobApplicationsListDataSource {
  private companion object {
    private const val TAG = "RemoteJobAppsListDS"
  }

  override suspend operator fun invoke(): List<JobApplication> = withContext(Dispatchers.Default) {
    AppLogger.d(TAG) { "Fetching applications collection" }
    remoteDataSource
      .getCollection("applications")
      .map(::mapRecordToJobApplication)
      .also { AppLogger.d(TAG) { "Fetched applications count=${it.size}" } }
  }

  private fun mapRecordToJobApplication(record: RemoteRecord): JobApplication {
    val timeline = parseTimeline(record.fields["timeline"] as? Map<*, *>)
    val createdAt = resolveCreatedAt(record)
    val updatedAt = resolveUpdatedAt(record, timeline, createdAt)
    val submittedAt = resolveSubmittedAt(record)
    val submissionConfirmedAt = resolveSubmissionConfirmedAt(record)

    return Factory.createJobApplication(
      id = record.id,
      company = record.nonBlankString("company") ?: record.nonBlankString("name") ?: "Unknown Company",
      role = record.nonBlankString("role") ?: record.nonBlankString("title"),
      location = RemoteLocationParser.formatDisplayString(record.fields["location"]),
      status = TrackerStatus.fromRemote(record.getString("status")),
      channel = ApplicationChannel.fromRemote(record.getString("channel")),
      jobId = record.getString("jobId"),
      jobUrl = record.getString("jobUrl"),
      description = record.getString("description"),
      fitRating = (record.getLong("fitScore") ?: record.getLong("fitRating"))?.toInt(),
      timeline = timeline,
      notesRendered = record.getString("notesRendered"),
      createdAt = createdAt,
      updatedAt = updatedAt,
      submittedAt = submittedAt,
      submissionConfirmedAt = submissionConfirmedAt,
    )
  }

  private fun parseTimeline(map: Map<*, *>?): Timeline? {
    if (map == null) {
      return null
    }
    return Timeline(
      firstActivityAt = InstantParser.parse(map["firstActivityAt"] ?: map["first_activity_at"]),
      lastActivityAt = InstantParser.parse(map["lastActivityAt"] ?: map["last_activity_at"]),
      daysSinceActivity = ((map["daysSinceActivity"] ?: map["days_since_activity"]) as? Number)?.toInt() ?: 0,
      nextFollowUpAt = InstantParser.parse(map["nextFollowUpAt"] ?: map["next_follow_up_at"]),
    )
  }

  private fun resolveCreatedAt(record: RemoteRecord): Instant {
    val rawCreatedAt = InstantParser.parse(record.fields["createdAt"] ?: record.fields["created_at"])
    return if (rawCreatedAt != Instant.DISTANT_PAST) {
      rawCreatedAt
    } else {
      InstantParser.parse(record.fields["date"])
    }
  }

  private fun resolveUpdatedAt(
    record: RemoteRecord,
    timeline: Timeline?,
    createdAt: Instant,
  ): Instant {
    val rawUpdatedAt = InstantParser.parse(record.fields["updatedAt"] ?: record.fields["updated_at"])
    return when {
      rawUpdatedAt != Instant.DISTANT_PAST -> rawUpdatedAt
      timeline != null && timeline.lastActivityAt != Instant.DISTANT_PAST -> timeline.lastActivityAt
      else -> createdAt
    }
  }

  private fun resolveSubmittedAt(record: RemoteRecord): Instant? {
    val submittedAt = record.getInstant("submittedAt")
    if (submittedAt != Instant.DISTANT_PAST) {
      return submittedAt
    }
    val legacyDate = record.getInstant("date")
    return if (legacyDate != Instant.DISTANT_PAST) {
      legacyDate
    } else {
      null
    }
  }

  private fun resolveSubmissionConfirmedAt(record: RemoteRecord): Instant? {
    val confirmedAt = record.getInstant("submissionConfirmedAt")
    return if (confirmedAt != Instant.DISTANT_PAST) {
      confirmedAt
    } else {
      null
    }
  }

  private fun RemoteRecord.nonBlankString(key: String): String? = getString(key)?.takeIf { it.isNotBlank() }
}
