package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.repository.JobApplicationDetailsRepository
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.RecordEventUseCase

/** Default [RecordEventUseCase] delegating to [JobApplicationDetailsRepository]. */
internal class RecordEventUseCaseImpl(private val repository: JobApplicationDetailsRepository) : RecordEventUseCase {
  override suspend fun invoke(params: RecordEventUseCase.Params): OperationResult<String> =
    repository.recordEvent(params.event)
}
