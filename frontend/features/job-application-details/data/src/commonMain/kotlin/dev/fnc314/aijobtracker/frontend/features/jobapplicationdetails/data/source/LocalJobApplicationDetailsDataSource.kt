package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication

/** Local cache data source for job application details, companies, and artifacts. */
internal interface LocalJobApplicationDetailsDataSource {
  /** Returns the locally cached [JobApplication] matching [id], or `null` if not cached. */
  suspend fun getJobApplication(id: String): JobApplication?

  /** Saves [application] to the local cache. */
  suspend fun saveJobApplication(application: JobApplication)

  /** Returns all locally cached [Company] entries. */
  suspend fun getCompanies(): List<Company>

  /** Replaces the locally cached [Company] entries with [companies]. */
  suspend fun saveCompanies(companies: List<Company>)

  /** Returns the locally cached artifacts for [applicationId], or `null` if not cached. */
  suspend fun getArtifacts(applicationId: String): List<TrackerArtifact>?

  /** Caches [artifacts] for [applicationId]. */
  suspend fun saveArtifacts(applicationId: String, artifacts: List<TrackerArtifact>)
}
