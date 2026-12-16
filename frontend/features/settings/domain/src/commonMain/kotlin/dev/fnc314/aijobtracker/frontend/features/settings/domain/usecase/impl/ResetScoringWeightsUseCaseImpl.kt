package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.ScoringWeightsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ResetScoringWeightsUseCase

/** Default [ResetScoringWeightsUseCase] resetting scoring weights via [ScoringWeightsRepository]. */
internal class ResetScoringWeightsUseCaseImpl(private val repository: ScoringWeightsRepository) :
  ResetScoringWeightsUseCase {
  override suspend operator fun invoke(): Result<ScoringWeights> = repository.resetToDefaults()
}
