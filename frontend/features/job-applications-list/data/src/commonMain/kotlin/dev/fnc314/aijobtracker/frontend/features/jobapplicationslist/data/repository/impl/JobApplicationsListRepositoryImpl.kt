package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.LocalJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.RemoteJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl.LocalJobApplicationsListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl.RemoteJobApplicationsListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository.JobApplicationsListRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/** Creates a [JobApplicationsListRepository] from [remoteDataSource], [databaseHolder], and [cacheFreshness]. */
public fun createJobApplicationsListRepository(
  remoteDataSource: RemoteDataSource,
  databaseHolder: DatabaseHolder,
  cacheFreshness: CacheFreshnessTracker,
): JobApplicationsListRepository = JobApplicationsListRepositoryImpl(
  RemoteJobApplicationsListDataSourceImpl(remoteDataSource),
  LocalJobApplicationsListDataSourceImpl(databaseHolder),
  cacheFreshness,
)

/**
 * Default [JobApplicationsListRepository] coordinating remote fetches, local caching, and TTL freshness checks.
 */
internal class JobApplicationsListRepositoryImpl(
  private val remoteDataSource: RemoteJobApplicationsListDataSource,
  private val localDataSource: LocalJobApplicationsListDataSource,
  private val cacheFreshness: CacheFreshnessTracker,
) : JobApplicationsListRepository {

  override suspend operator fun invoke(forceRefresh: Boolean): OperationResult<List<JobApplication>> {
    if (forceRefresh) {
      return fetchRemoteAndReplaceCache(allowStaleFallback = false)
    }

    val cached = readLocalCacheSafely()
    val isCacheFresh = cacheFreshness.isFresh(
      CacheFreshnessTracker.KEY_APPLICATIONS_LIST,
      CacheFreshnessTracker.DEFAULT_APPLICATIONS_TTL,
    )
    if (cached.isNotEmpty() && isCacheFresh) {
      return OperationResult.Success(cached)
    }

    return fetchRemoteAndReplaceCache(allowStaleFallback = cached.isNotEmpty(), staleFallback = cached)
  }

  override fun observeApplications(): Flow<List<JobApplication>> = localDataSource.observeJobApplications()

  private suspend fun fetchRemoteAndReplaceCache(
    allowStaleFallback: Boolean,
    staleFallback: List<JobApplication> = emptyList(),
  ): OperationResult<List<JobApplication>> {
    if (!allowStaleFallback) {
      cacheFreshness.invalidate(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
      cacheFreshness.invalidatePrefix(CacheFreshnessTracker.PREFIX_APPLICATION_DETAIL)
    }

    val remoteResult = runCatching { remoteDataSource() }
    val remoteFailure = remoteResult.exceptionOrNull()
    if (remoteFailure is CancellationException) {
      throw remoteFailure
    }
    val remote = remoteResult.getOrNull()
    if (remote == null) {
      if (allowStaleFallback) {
        return OperationResult.Success(staleFallback)
      }
      return OperationResult.Failure(
        message = remoteFailure?.message ?: "Failed to refresh applications from server",
        cause = remoteFailure,
      )
    }

    persistCacheSafely(remote)
    cacheFreshness.markFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    return OperationResult.Success(remote)
  }

  private suspend fun readLocalCacheSafely(): List<JobApplication> = try {
    localDataSource.getJobApplications()
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
    emptyList()
  }

  private suspend fun persistCacheSafely(applications: List<JobApplication>) {
    try {
      localDataSource.clearAndSaveJobApplications(applications)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Best-effort cache write.
    }
  }
}
