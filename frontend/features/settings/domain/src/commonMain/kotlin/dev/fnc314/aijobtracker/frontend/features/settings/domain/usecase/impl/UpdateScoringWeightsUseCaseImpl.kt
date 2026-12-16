package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.ScoringWeightsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.UpdateScoringWeightsUseCase

/** Default [UpdateScoringWeightsUseCase] persisting scoring weights via [ScoringWeightsRepository]. */
internal class UpdateScoringWeightsUseCaseImpl(private val repository: ScoringWeightsRepository) :
  UpdateScoringWeightsUseCase {
  override suspend operator fun invoke(weights: ScoringWeights): Result<ScoringWeights> =
    repository.updateWeights(weights)
}
