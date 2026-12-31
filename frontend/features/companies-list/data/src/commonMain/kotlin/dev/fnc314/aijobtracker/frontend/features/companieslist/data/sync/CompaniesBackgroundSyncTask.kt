package dev.fnc314.aijobtracker.frontend.features.companieslist.data.sync

import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTaskResult
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.repository.CompaniesListRepository
import kotlinx.coroutines.CancellationException

/** Creates a [BackgroundSyncTask] that refreshes the cached companies list. */
public fun createCompaniesBackgroundSyncTask(companiesListRepository: CompaniesListRepository): BackgroundSyncTask =
  CompaniesBackgroundSyncTask(companiesListRepository)

/** Background synchronization task that refreshes the cached companies list. */
internal class CompaniesBackgroundSyncTask(private val companiesListRepository: CompaniesListRepository) :
  BackgroundSyncTask {
  override val name: String = "companies"
  override val cacheKey: String = CacheFreshnessTracker.KEY_COMPANIES_LIST
  override val minInterval = CacheFreshnessTracker.DEFAULT_COMPANIES_TTL
  override val runOnlyOnDelta: Boolean = true

  override suspend fun sync(forceRefresh: Boolean): OperationResult<SyncTaskResult> =
    runCatching { companiesListRepository(forceRefresh = true) }
      .fold(
        onSuccess = { companies ->
          OperationResult.Success(SyncTaskResult(itemCount = companies.size, hasDelta = true))
        },
        onFailure = { failure ->
          if (failure is CancellationException) {
            throw failure
          }
          OperationResult.Failure(
            message = failure.message ?: "Failed to sync companies",
            cause = failure,
          )
        },
      )
}
