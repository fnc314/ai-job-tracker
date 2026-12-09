package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import kotlinx.coroutines.flow.Flow

/**
 * Observes local job application updates for reactive list presentation.
 */
public fun interface ObserveJobApplicationsUseCase {

  /**
   * Starts observing the latest job application collection.
   *
   * @return A flow emitting the local [JobApplication] snapshots.
   */
  public operator fun invoke(): Flow<List<JobApplication>>
}
