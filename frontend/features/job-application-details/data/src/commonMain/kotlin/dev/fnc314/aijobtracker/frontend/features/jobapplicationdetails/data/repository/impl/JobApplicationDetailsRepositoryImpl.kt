package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.LocalJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.NetworkJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.RemoteJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.repository.JobApplicationDetailsRepository
import kotlinx.coroutines.CancellationException

internal class JobApplicationDetailsRepositoryImpl(
  private val remoteDataSource: RemoteJobApplicationDetailsDataSource,
  private val networkDataSource: NetworkJobApplicationDetailsDataSource,
  private val localDataSource: LocalJobApplicationDetailsDataSource,
) : JobApplicationDetailsRepository {

  override suspend fun getJobApplication(id: String): JobApplication? {
    val cached = runCatching { localDataSource.getJobApplication(id) }.getOrNull()
    if (cached != null) return cached
    val remote = runCatching { remoteDataSource.getJobApplication(id) }.getOrNull()
    if (remote != null) {
      try {
        localDataSource.saveJobApplication(remote)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Best-effort cache write.
      }
    }
    return remote
  }

  override suspend fun getCompanies(): List<Company> {
    val cached = runCatching { localDataSource.getCompanies() }.getOrDefault(emptyList())
    if (cached.isNotEmpty()) return cached
    val remote = runCatching { remoteDataSource.getCompanies() }.getOrDefault(emptyList())
    if (remote.isNotEmpty()) {
      try {
        localDataSource.saveCompanies(remote)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Best-effort cache write.
      }
    }
    return remote
  }

  override suspend fun getEvents(applicationId: String): List<TrackerEvent> = runCatching {
    remoteDataSource.getEvents(applicationId)
  }.getOrDefault(emptyList())

  override suspend fun updateStatus(
    id: String,
    status: TrackerStatus,
    date: String?,
    note: String?,
  ): JobApplication {
    val updated = remoteDataSource.updateStatus(id, status, date, note)
    try {
      localDataSource.saveJobApplication(updated)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Best-effort cache write.
    }
    return updated
  }

  override suspend fun recordEvent(event: TrackerEvent): String = remoteDataSource.recordEvent(event)

  override suspend fun getArtifactSignedUrl(path: String): String = networkDataSource(path)

  override suspend fun getArtifacts(applicationId: String): List<TrackerArtifact> {
    val cached = runCatching { localDataSource.getArtifacts(applicationId) }.getOrNull()
    if (cached != null) return cached
    val remote = runCatching { remoteDataSource.getArtifacts(applicationId) }.getOrDefault(emptyList())
    if (remote.isNotEmpty()) {
      try {
        localDataSource.saveArtifacts(applicationId, remote)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Best-effort cache write.
      }
    }
    return remote
  }
}
