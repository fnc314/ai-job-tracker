package dev.fnc314.aijobtracker.frontend.features.settings.domain.repository

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import kotlinx.coroutines.flow.StateFlow

/**
 * Repository contract managing dynamic job ranking [ScoringWeights] synced with Firestore
 * `meta/scoring-weights` and backend `/settings/scoring-weights`.
 */
public interface ScoringWeightsRepository {
  /**
   * Observable stream of the active [ScoringWeights].
   */
  public val scoringWeights: StateFlow<ScoringWeights>

  /**
   * Observable indicator of an in-flight remote fetch.
   */
  public val isLoading: StateFlow<Boolean>

  /**
   * Observable indicator of an in-flight remote save or reset operation.
   */
  public val isSaving: StateFlow<Boolean>

  /**
   * Observable human-readable error message from the latest failed operation, if any.
   */
  public val errorMessage: StateFlow<String?>

  /**
   * Refreshes active [ScoringWeights] from backend API or Firestore `meta/scoring-weights`.
   *
   * @return [Result] wrapping the refreshed [ScoringWeights] on success.
   */
  public suspend fun refresh(): Result<ScoringWeights>

  /**
   * Validates and persists updated [ScoringWeights] remotely.
   *
   * @param weights New [ScoringWeights] configuration.
   * @return [Result] wrapping the saved [ScoringWeights] on success or failure details.
   */
  public suspend fun updateWeights(weights: ScoringWeights): Result<ScoringWeights>

  /**
   * Restores [ScoringWeights.DEFAULT] remotely and locally.
   *
   * @return [Result] wrapping [ScoringWeights.DEFAULT] on success.
   */
  public suspend fun resetToDefaults(): Result<ScoringWeights>
}
