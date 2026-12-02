package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights

/**
 * Clean architecture use case refreshing active [ScoringWeights] from backend or Firestore.
 */
public fun interface RefreshScoringWeightsUseCase {
  /**
   * Fetches the latest persisted [ScoringWeights] configuration.
   *
   * @return [Result] yielding the latest [ScoringWeights] or failure cause.
   */
  public suspend operator fun invoke(): Result<ScoringWeights>
}
