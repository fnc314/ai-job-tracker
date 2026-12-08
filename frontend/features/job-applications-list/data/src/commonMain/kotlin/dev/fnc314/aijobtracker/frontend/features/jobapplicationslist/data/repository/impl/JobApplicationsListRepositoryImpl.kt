package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.LocalJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.RemoteJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository.JobApplicationsListRepository
import kotlinx.coroutines.CancellationException

internal class JobApplicationsListRepositoryImpl(
  private val remoteDataSource: RemoteJobApplicationsListDataSource,
  private val localDataSource: LocalJobApplicationsListDataSource,
) : JobApplicationsListRepository {
  override suspend operator fun invoke(forceRefresh: Boolean): List<JobApplication> {
    if (!forceRefresh) {
      val cached = runCatching { localDataSource.getJobApplications() }.getOrDefault(emptyList())
      if (cached.isNotEmpty()) {
        return cached
      }
      val remote = runCatching { remoteDataSource() }.getOrDefault(emptyList())
      if (remote.isNotEmpty()) {
        try {
          localDataSource.saveJobApplications(remote)
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          // Best-effort cache write.
        }
        return remote
      }
      return cached
    }

    val remoteResult = runCatching { remoteDataSource() }
    val remote = remoteResult.getOrNull()
    if (remote != null) {
      try {
        localDataSource.clearAndSaveJobApplications(remote)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Best-effort cache write.
      }
      return remote
    }

    return runCatching { localDataSource.getJobApplications() }.getOrDefault(emptyList())
  }
}
