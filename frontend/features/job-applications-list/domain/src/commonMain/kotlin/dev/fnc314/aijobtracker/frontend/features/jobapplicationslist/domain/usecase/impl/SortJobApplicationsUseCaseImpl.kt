package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.SortJobApplicationsUseCase

/** Creates a [SortJobApplicationsUseCase]. */
public fun createSortJobApplicationsUseCase(): SortJobApplicationsUseCase = SortJobApplicationsUseCaseImpl()

/** Default [SortJobApplicationsUseCase] applying the sort configuration on [SortJobApplicationsUseCase.Params]. */
internal class SortJobApplicationsUseCaseImpl : SortJobApplicationsUseCase {
  override suspend fun invoke(params: SortJobApplicationsUseCase.Params): List<JobApplication> = params.sort()
}
