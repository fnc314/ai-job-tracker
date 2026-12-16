package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus

/** Remote data source for fetching and mutating job application details, events, companies, and artifacts. */
internal interface RemoteJobApplicationDetailsDataSource {
  /** Fetches the [JobApplication] matching [id], or `null` if not found. */
  suspend fun getJobApplication(id: String): JobApplication?

  /** Fetches all tracked [Company] records. */
  suspend fun getCompanies(): List<Company>

  /** Fetches all timeline [TrackerEvent] entries for [applicationId]. */
  suspend fun getEvents(applicationId: String): List<TrackerEvent>

  /** Fetches all [TrackerArtifact] records attached to [applicationId]. */
  suspend fun getArtifacts(applicationId: String): List<TrackerArtifact>

  /** Updates the [status] of application [id] with optional [date] and [note]. */
  suspend fun updateStatus(
    id: String,
    status: TrackerStatus,
    date: String?,
    note: String?,
  ): OperationResult<JobApplication>

  /** Records a new timeline [event] remotely and returns its identifier on success. */
  suspend fun recordEvent(event: TrackerEvent): OperationResult<String>
}
