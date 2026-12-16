package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.LocalJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.NetworkJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.RemoteJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.repository.JobApplicationDetailsRepository
import kotlinx.coroutines.CancellationException

/**
 * Default [JobApplicationDetailsRepository] implementation coordinating remote, network, and local sources
 * with TTL-based cache freshness checks.
 */
internal class JobApplicationDetailsRepositoryImpl(
  private val remoteDataSource: RemoteJobApplicationDetailsDataSource,
  private val networkDataSource: NetworkJobApplicationDetailsDataSource,
  private val localDataSource: LocalJobApplicationDetailsDataSource,
  private val cacheFreshness: CacheFreshnessTracker,
) : JobApplicationDetailsRepository {

  override suspend fun getJobApplication(id: String): JobApplication? {
    val cacheKey = CacheFreshnessTracker.applicationDetailKey(id)
    val cached = runCatching { localDataSource.getJobApplication(id) }.getOrNull()
    if (cached != null && cacheFreshness.isFresh(cacheKey, CacheFreshnessTracker.DEFAULT_APPLICATIONS_TTL)) {
      return cached
    }
    val remote = runCatching { remoteDataSource.getJobApplication(id) }.getOrNull()
    if (remote != null) {
      try {
        localDataSource.saveJobApplication(remote)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Best-effort cache write.
      }
      cacheFreshness.markFresh(cacheKey)
      return remote
    }
    return cached
  }

  override suspend fun getCompanies(): List<Company> {
    val cached = runCatching { localDataSource.getCompanies() }.getOrDefault(emptyList())
    if (
      cached.isNotEmpty() &&
      cacheFreshness.isFresh(CacheFreshnessTracker.KEY_COMPANIES_LIST, CacheFreshnessTracker.DEFAULT_COMPANIES_TTL)
    ) {
      return cached
    }
    val remote = runCatching { remoteDataSource.getCompanies() }.getOrDefault(emptyList())
    if (remote.isNotEmpty()) {
      try {
        localDataSource.saveCompanies(remote)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Best-effort cache write.
      }
      cacheFreshness.markFresh(CacheFreshnessTracker.KEY_COMPANIES_LIST)
      return remote
    }
    return cached
  }

  override suspend fun getEvents(applicationId: String): List<TrackerEvent> = runCatching {
    remoteDataSource.getEvents(applicationId)
  }.getOrDefault(emptyList())

  override suspend fun updateStatus(
    id: String,
    status: TrackerStatus,
    date: String?,
    note: String?,
  ): OperationResult<JobApplication> {
    val result = remoteDataSource.updateStatus(id, status, date, note)
    if (result is OperationResult.Success) {
      try {
        localDataSource.saveJobApplication(result.value)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Best-effort cache write.
      }
      cacheFreshness.markFresh(CacheFreshnessTracker.applicationDetailKey(id))
      cacheFreshness.invalidate(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    }
    return result
  }

  override suspend fun recordEvent(event: TrackerEvent): OperationResult<String> = remoteDataSource.recordEvent(event)

  override suspend fun getArtifactSignedUrl(path: String): String = networkDataSource(path)

  override suspend fun getArtifacts(applicationId: String): List<TrackerArtifact> {
    val cacheKey = CacheFreshnessTracker.applicationArtifactsKey(applicationId)
    val cached = runCatching { localDataSource.getArtifacts(applicationId) }.getOrNull()
    if (cached != null && cacheFreshness.isFresh(cacheKey, CacheFreshnessTracker.DEFAULT_ARTIFACTS_TTL)) {
      return cached
    }
    val remote = runCatching { remoteDataSource.getArtifacts(applicationId) }.getOrDefault(emptyList())
    if (remote.isNotEmpty()) {
      try {
        localDataSource.saveArtifacts(applicationId, remote)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Best-effort cache write.
      }
      cacheFreshness.markFresh(cacheKey)
      return remote
    }
    return cached ?: emptyList()
  }
}
