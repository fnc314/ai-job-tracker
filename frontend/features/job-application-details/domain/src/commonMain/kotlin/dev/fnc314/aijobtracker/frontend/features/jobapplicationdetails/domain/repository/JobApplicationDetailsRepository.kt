package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.repository

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus

/**
 * Domain repository contract managing detail queries, status transitions, and audit events for a single application.
 */
public interface JobApplicationDetailsRepository {

  /**
   * Retrieves an individual job application by its slug or UUID identifier.
   *
   * @param id The application slug or UUID.
   * @return The matched [JobApplication] or null if not found.
   */
  public suspend fun getJobApplication(id: String): JobApplication?

  /**
   * Retrieves the collection of known employer companies.
   *
   * @return List of [Company] profiles.
   */
  public suspend fun getCompanies(): List<Company>

  /**
   * Retrieves all audit events for a specific application from its timeline subcollection.
   *
   * @param applicationId The target application identifier.
   * @return List of [TrackerEvent] records ordered chronologically.
   */
  public suspend fun getEvents(applicationId: String): List<TrackerEvent>

  /**
   * Mutates the lifecycle status of an application, appending an audit event and updating timestamps.
   *
   * @param id The target application identifier.
   * @param status The new [TrackerStatus] to apply.
   * @param date Optional effective ISO date string.
   * @param note Optional context notes explaining the status change.
   * @return [OperationResult.Success] with the updated [JobApplication], or [OperationResult.Failure] on error.
   */
  public suspend fun updateStatus(
    id: String,
    status: TrackerStatus,
    date: String?,
    note: String?,
  ): OperationResult<JobApplication>

  /**
   * Appends an immutable audit event to the application's timeline subcollection.
   *
   * @param event The [TrackerEvent] to record.
   * @return [OperationResult.Success] with the generated event identifier, or [OperationResult.Failure] on error.
   */
  public suspend fun recordEvent(event: TrackerEvent): OperationResult<String>

  /**
   * Requests a time-limited signed download URL for an artifact stored in Google Cloud Storage.
   *
   * @param path The cloud storage object path.
   * @return A signed HTTPS URL for direct artifact viewing.
   */
  public suspend fun getArtifactSignedUrl(path: String): String

  /**
   * Retrieves all attached artifacts for the specified job application.
   *
   * @param applicationId Unique application identifier or slug.
   * @return List of [TrackerArtifact] records associated with this opportunity.
   */
  public suspend fun getArtifacts(applicationId: String): List<TrackerArtifact>
}
