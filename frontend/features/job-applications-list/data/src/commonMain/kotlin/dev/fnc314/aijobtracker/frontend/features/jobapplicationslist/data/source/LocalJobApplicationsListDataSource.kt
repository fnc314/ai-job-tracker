package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import kotlinx.coroutines.flow.Flow

/** Local persistence and in-memory cache data source for the job applications list. */
internal interface LocalJobApplicationsListDataSource {
  /** Returns all locally cached [JobApplication] records. */
  suspend fun getJobApplications(): List<JobApplication>

  /** Emits updates whenever the locally cached [JobApplication] list changes. */
  fun observeJobApplications(): Flow<List<JobApplication>>

  /** Upserts [applications] into the local cache. */
  suspend fun saveJobApplications(applications: List<JobApplication>): Unit

  /** Replaces all locally cached entries with [applications]. */
  suspend fun clearAndSaveJobApplications(applications: List<JobApplication>): Unit
}
