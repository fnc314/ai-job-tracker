package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.repository.JobApplicationDetailsRepository
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.UpdateApplicationStatusUseCase

/** Default [UpdateApplicationStatusUseCase] delegating to [JobApplicationDetailsRepository]. */
internal class UpdateApplicationStatusUseCaseImpl(private val repository: JobApplicationDetailsRepository) :
  UpdateApplicationStatusUseCase {
  override suspend fun invoke(params: UpdateApplicationStatusUseCase.Params): OperationResult<JobApplication> =
    repository.updateStatus(params.id, params.status, params.date, params.note)
}
