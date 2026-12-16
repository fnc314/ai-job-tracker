package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.FilterJobApplicationsUseCase

/** Creates a [FilterJobApplicationsUseCase]. */
public fun createFilterJobApplicationsUseCase(): FilterJobApplicationsUseCase = FilterJobApplicationsUseCaseImpl()

/**
 * Default [FilterJobApplicationsUseCase] applying the filter criteria defined on
 * [FilterJobApplicationsUseCase.Params].
 */
internal class FilterJobApplicationsUseCaseImpl : FilterJobApplicationsUseCase {
  override suspend fun invoke(params: FilterJobApplicationsUseCase.Params): List<JobApplication> = params.filter()
}
