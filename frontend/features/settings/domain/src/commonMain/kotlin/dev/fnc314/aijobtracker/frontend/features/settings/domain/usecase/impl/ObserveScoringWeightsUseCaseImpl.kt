package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.ScoringWeightsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ObserveScoringWeightsUseCase
import kotlinx.coroutines.flow.StateFlow

/** Default [ObserveScoringWeightsUseCase] exposing scoring weights from [ScoringWeightsRepository]. */
internal class ObserveScoringWeightsUseCaseImpl(private val repository: ScoringWeightsRepository) :
  ObserveScoringWeightsUseCase {
  override operator fun invoke(): StateFlow<ScoringWeights> = repository.scoringWeights
}
