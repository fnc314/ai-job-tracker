package dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.repository.UseCase
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.repository.AddJobApplicationRepository
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.usecase.impl.CreateLeadUseCaseImpl

/**
 * Use case capturing an informal unsubmitted opportunity lead in [dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus.DRAFTING] status.
 */
public fun interface CreateLeadUseCase : UseCase<CreateLeadUseCase.Params, String> {

  /**
   * Parameter carrier for creating an opportunity lead.
   *
   * @property company Hiring organization name.
   * @property contact Recruiter or internal referral contact name.
   * @property channel Sourcing channel identifier string.
   * @property notes Freeform strategy or initial outreach notes.
   * @property tags Categorization tags.
   */
  public data class Params(
    public val company: String,
    public val contact: String? = null,
    public val channel: String? = null,
    public val notes: List<String> = emptyList(),
    public val tags: List<String> = emptyList(),
  )
}

/**
 * Creates a [CreateLeadUseCase] backed by [repository].
 *
 * @param repository Repository persisting newly created leads.
 */
public fun createCreateLeadUseCase(repository: AddJobApplicationRepository): CreateLeadUseCase =
  CreateLeadUseCaseImpl(repository)
