package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository.JobApplicationsListRepository
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.ObserveJobApplicationsUseCase
import kotlinx.coroutines.flow.Flow

/** Creates an [ObserveJobApplicationsUseCase] backed by [repository]. */
public fun createObserveJobApplicationsUseCase(
  repository: JobApplicationsListRepository,
): ObserveJobApplicationsUseCase = ObserveJobApplicationsUseCaseImpl(repository)

/** Default [ObserveJobApplicationsUseCase] delegating to [JobApplicationsListRepository]. */
internal class ObserveJobApplicationsUseCaseImpl(private val repository: JobApplicationsListRepository) :
  ObserveJobApplicationsUseCase {
  override fun invoke(): Flow<List<JobApplication>> = repository.observeApplications()
}
