package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights

/**
 * Clean architecture use case resetting active scoring weights back to [ScoringWeights.DEFAULT].
 */
public fun interface ResetScoringWeightsUseCase {
  /**
   * Restores canonical default [ScoringWeights.DEFAULT] configuration.
   *
   * @return [Result] yielding [ScoringWeights.DEFAULT] on success or failure cause.
   */
  public suspend operator fun invoke(): Result<ScoringWeights>
}
