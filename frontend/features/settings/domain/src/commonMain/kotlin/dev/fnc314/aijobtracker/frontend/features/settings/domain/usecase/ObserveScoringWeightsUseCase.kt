package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import kotlinx.coroutines.flow.StateFlow

/**
 * Clean architecture use case observing the active [ScoringWeights] configuration stream.
 */
public fun interface ObserveScoringWeightsUseCase {
  /**
   * Returns the observable [StateFlow] of active [ScoringWeights].
   *
   * @return Observable [ScoringWeights] stream.
   */
  public operator fun invoke(): StateFlow<ScoringWeights>
}
