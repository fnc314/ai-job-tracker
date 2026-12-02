package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights

/**
 * Clean architecture use case validating and persisting updated [ScoringWeights].
 */
public fun interface UpdateScoringWeightsUseCase {
  /**
   * Validates and persists [weights] remotely.
   *
   * @param weights Updated [ScoringWeights] configuration.
   * @return [Result] yielding the saved [ScoringWeights] or failure cause.
   */
  public suspend operator fun invoke(weights: ScoringWeights): Result<ScoringWeights>
}
