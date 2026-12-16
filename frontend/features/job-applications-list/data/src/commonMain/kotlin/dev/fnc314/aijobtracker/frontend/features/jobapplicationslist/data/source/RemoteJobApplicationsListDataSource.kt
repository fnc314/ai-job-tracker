package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication

/** Remote data source for fetching all tracked job applications. */
internal fun interface RemoteJobApplicationsListDataSource {
  /** Fetches the full list of [JobApplication] records from the remote backend. */
  suspend operator fun invoke(): List<JobApplication>
}
