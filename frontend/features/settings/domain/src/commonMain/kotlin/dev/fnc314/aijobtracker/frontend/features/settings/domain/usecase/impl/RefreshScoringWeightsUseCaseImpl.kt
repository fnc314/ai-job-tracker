package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.ScoringWeightsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.RefreshScoringWeightsUseCase

/** Default [RefreshScoringWeightsUseCase] refreshing scoring weights via [ScoringWeightsRepository]. */
internal class RefreshScoringWeightsUseCaseImpl(private val repository: ScoringWeightsRepository) :
  RefreshScoringWeightsUseCase {
  override suspend operator fun invoke(): Result<ScoringWeights> = repository.refresh()
}
