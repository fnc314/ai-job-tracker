package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import kotlinx.coroutines.flow.Flow

/**
 * Domain repository contract querying the collection of job applications for list presentation.
 */
public interface JobApplicationsListRepository {

  /**
   * Retrieves all job applications, following a cache-first TTL query strategy backed by the local database
   * unless [forceRefresh] is true or the cache has been invalidated.
   *
   * @param forceRefresh When true, invalidates freshness, forces a remote fetch, and replaces the local cache.
   * @return [OperationResult.Success] with all known [JobApplication] records, or [OperationResult.Failure] on error.
   */
  public suspend operator fun invoke(forceRefresh: Boolean): OperationResult<List<JobApplication>>

  /**
   * Observes the current job applications as the local Room database or memory cache changes.
   *
   * @return A flow of the latest local [JobApplication] list.
   */
  public fun observeApplications(): Flow<List<JobApplication>>
}
