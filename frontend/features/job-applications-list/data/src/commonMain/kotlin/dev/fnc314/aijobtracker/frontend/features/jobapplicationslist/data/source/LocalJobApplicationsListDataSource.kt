package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import kotlinx.coroutines.flow.Flow

internal interface LocalJobApplicationsListDataSource {
  suspend fun getJobApplications(): List<JobApplication>
  fun observeJobApplications(): Flow<List<JobApplication>>
  suspend fun saveJobApplications(applications: List<JobApplication>): Unit
  suspend fun clearAndSaveJobApplications(applications: List<JobApplication>): Unit
}
