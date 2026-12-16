package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.sync

import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTaskResult
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.LocalJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl.LocalJobApplicationsListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository.JobApplicationsListRepository
import kotlinx.coroutines.CancellationException
import kotlin.time.Instant

/** Creates a [BackgroundSyncTask] that force-refreshes job applications. */
public fun createApplicationsBackgroundSyncTask(
  repository: JobApplicationsListRepository,
  databaseHolder: DatabaseHolder,
): BackgroundSyncTask =
  ApplicationsBackgroundSyncTask(repository, LocalJobApplicationsListDataSourceImpl(databaseHolder))

/**
 * [BackgroundSyncTask] that force-refreshes job applications and detects status or timestamp deltas.
 */
internal class ApplicationsBackgroundSyncTask(
  private val repository: JobApplicationsListRepository,
  private val localDataSource: LocalJobApplicationsListDataSource,
) : BackgroundSyncTask {
  override val name: String = "applications"
  override val cacheKey: String = CacheFreshnessTracker.KEY_APPLICATIONS_LIST
  override val minInterval = CacheFreshnessTracker.DEFAULT_APPLICATIONS_TTL
  override val runOnlyOnDelta: Boolean = false

  override suspend fun sync(forceRefresh: Boolean): OperationResult<SyncTaskResult> = try {
    val previousSnapshot = localDataSource.getJobApplications().fingerprint()
    when (val result = repository(forceRefresh = true)) {
      is OperationResult.Success -> {
        val fresh = result.value
        val hasDelta = previousSnapshot != fresh.fingerprint()
        OperationResult.Success(SyncTaskResult(itemCount = fresh.size, hasDelta = hasDelta))
      }

      is OperationResult.Failure -> {
        result
      }
    }
  } catch (exception: CancellationException) {
    throw exception
  } catch (exception: IllegalStateException) {
    OperationResult.Failure(
      message = exception.message ?: "Failed to sync job applications",
      cause = exception,
    )
  } catch (exception: IllegalArgumentException) {
    OperationResult.Failure(
      message = exception.message ?: "Failed to sync job applications",
      cause = exception,
    )
  }

  private fun List<JobApplication>.fingerprint(): Map<String, Pair<TrackerStatus, Instant>> =
    associate { application -> application.id to (application.status to application.updatedAt) }
}
