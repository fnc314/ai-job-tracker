package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository.JobApplicationsListRepository
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.LoadAllJobApplicationsUseCase

/** Creates a [LoadAllJobApplicationsUseCase] backed by [repository]. */
public fun createLoadAllJobApplicationsUseCase(
  repository: JobApplicationsListRepository,
): LoadAllJobApplicationsUseCase = LoadAllJobApplicationsUseCaseImpl(repository)

/** Default [LoadAllJobApplicationsUseCase] delegating to [JobApplicationsListRepository]. */
internal class LoadAllJobApplicationsUseCaseImpl(private val repository: JobApplicationsListRepository) :
  LoadAllJobApplicationsUseCase {
  override suspend fun invoke(params: LoadAllJobApplicationsUseCase.Params): OperationResult<List<JobApplication>> =
    repository(forceRefresh = params.forceRefresh)
}
