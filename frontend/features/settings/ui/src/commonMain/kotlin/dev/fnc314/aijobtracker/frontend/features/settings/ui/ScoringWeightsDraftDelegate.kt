package dev.fnc314.aijobtracker.frontend.features.settings.ui

import dev.fnc314.aijobtracker.frontend.core.data.model.BonusMultipliers
import dev.fnc314.aijobtracker.frontend.core.data.model.DimensionWeights
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationBonuses
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationPenalties
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationScoringConfig
import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import kotlin.math.roundToInt

/**
 * Pure draft mutation helper for scoring weight adjustments in [SettingsViewModel].
 */
internal class ScoringWeightsDraftDelegate {
  /** Applies a draft-mutating [intent] to [current] weights, or returns `null` if unhandled. */
  internal fun applyDraftIntent(current: ScoringWeights, intent: SettingsUiIntent): ScoringWeights? = when (intent) {
    is SettingsUiIntent.UpdateDimensionWeights -> {
      updateDimensions(current, intent)
    }

    SettingsUiIntent.AutoBalanceDimensionWeights -> {
      autoBalanceDimensions(current)
    }

    is SettingsUiIntent.UpdateMultipliers -> {
      updateMultipliers(current, intent)
    }

    is SettingsUiIntent.ToggleLocationOverride -> {
      current.copy(
        location = current.location.copy(override = intent.enabled),
      )
    }

    is SettingsUiIntent.UpdateMaxLocationPenalty -> {
      val clamped = intent.maxPenalty.coerceIn(0, LocationScoringConfig.MAX_PENALTY_CAP)
      current.copy(location = current.location.copy(maxPenalty = clamped))
    }

    is SettingsUiIntent.UpdateLocationBonuses -> {
      updateLocationBonuses(current, intent)
    }

    is SettingsUiIntent.UpdateLocationPenalties -> {
      updateLocationPenalties(current, intent)
    }

    is SettingsUiIntent.AddDestinationToTier -> {
      addDestination(current, intent.bucket, intent.destination)
    }

    is SettingsUiIntent.RemoveDestinationFromTier -> {
      removeDestination(current, intent.bucket, intent.destination)
    }

    is SettingsUiIntent.MoveDestinationTier -> {
      moveDestination(current, intent.from, intent.to, intent.destination)
    }

    else -> {
      null
    }
  }

  private fun updateDimensions(
    current: ScoringWeights,
    intent: SettingsUiIntent.UpdateDimensionWeights,
  ): ScoringWeights = current.copy(
    dimensions =
    DimensionWeights(
      technical = roundTwoDecimals(intent.technical.coerceIn(MIN_DIMENSION_WEIGHT, MAX_DIMENSION_WEIGHT)),
      experience = roundTwoDecimals(intent.experience.coerceIn(MIN_DIMENSION_WEIGHT, MAX_DIMENSION_WEIGHT)),
      behavioral = roundTwoDecimals(intent.behavioral.coerceIn(MIN_DIMENSION_WEIGHT, MAX_DIMENSION_WEIGHT)),
      career = roundTwoDecimals(intent.career.coerceIn(MIN_DIMENSION_WEIGHT, MAX_DIMENSION_WEIGHT)),
    ),
  )

  private fun autoBalanceDimensions(current: ScoringWeights): ScoringWeights {
    val dims = current.dimensions
    val sum = dims.technical + dims.experience + dims.behavioral + dims.career
    val balanced =
      if (sum <= 0.0) {
        DimensionWeights()
      } else {
        val tech = roundTwoDecimals(dims.technical / sum)
        val exp = roundTwoDecimals(dims.experience / sum)
        val behav = roundTwoDecimals(dims.behavioral / sum)
        val career = roundTwoDecimals((1.0 - tech - exp - behav).coerceIn(MIN_DIMENSION_WEIGHT, MAX_DIMENSION_WEIGHT))
        DimensionWeights(technical = tech, experience = exp, behavioral = behav, career = career)
      }
    return current.copy(dimensions = balanced)
  }

  private fun updateMultipliers(current: ScoringWeights, intent: SettingsUiIntent.UpdateMultipliers): ScoringWeights =
    current.copy(
      multipliers =
      BonusMultipliers(
        roleLevel = roundTwoDecimals(intent.roleLevel.coerceIn(MIN_MULTIPLIER, MAX_MULTIPLIER)),
        sector = roundTwoDecimals(intent.sector.coerceIn(MIN_MULTIPLIER, MAX_MULTIPLIER)),
        location = roundTwoDecimals(intent.location.coerceIn(MIN_MULTIPLIER, MAX_MULTIPLIER)),
      ),
    )

  private fun updateLocationBonuses(
    current: ScoringWeights,
    intent: SettingsUiIntent.UpdateLocationBonuses,
  ): ScoringWeights = current.copy(
    location =
    current.location.copy(
      bonuses =
      LocationBonuses(
        tier1 = intent.tier1.coerceAtLeast(0),
        tier2 = intent.tier2.coerceAtLeast(0),
        tier3 = intent.tier3.coerceAtLeast(0),
      ),
    ),
  )

  private fun updateLocationPenalties(
    current: ScoringWeights,
    intent: SettingsUiIntent.UpdateLocationPenalties,
  ): ScoringWeights = current.copy(
    location =
    current.location.copy(
      penalties =
      LocationPenalties(
        moderateConservative = intent.moderateConservative.coerceAtMost(0),
        strongConservative = intent.strongConservative.coerceAtMost(0),
        smallCityHighCol = intent.smallCityHighCol.coerceAtMost(0),
      ),
      hybridPenaltyFactor =
      roundTwoDecimals(
        intent.hybridPenaltyFactor.coerceIn(MIN_HYBRID_PENALTY_FACTOR, MAX_HYBRID_PENALTY_FACTOR),
      ),
    ),
  )

  private fun addDestination(
    current: ScoringWeights,
    bucket: LocationDestinationBucket,
    rawDestination: String,
  ): ScoringWeights? {
    val token = normalizeDestination(bucket, rawDestination)
    if (token.isEmpty()) {
      return null
    }
    return mutateBucket(current, bucket) { list ->
      if (list.any { it.equals(token, ignoreCase = true) }) {
        list
      } else {
        list + token
      }
    }
  }

  private fun removeDestination(
    current: ScoringWeights,
    bucket: LocationDestinationBucket,
    destination: String,
  ): ScoringWeights = mutateBucket(current, bucket) { list ->
    list.filterNot { it.equals(destination, ignoreCase = true) }
  }

  private fun moveDestination(
    current: ScoringWeights,
    from: LocationDestinationBucket,
    to: LocationDestinationBucket,
    destination: String,
  ): ScoringWeights? {
    if (from == to) {
      return null
    }
    val normalizedTarget = normalizeDestination(to, destination)
    if (normalizedTarget.isEmpty()) {
      return null
    }
    val removed =
      mutateBucket(current, from) { list ->
        list.filterNot { it.equals(destination, ignoreCase = true) }
      }
    return mutateBucket(removed, to) { list ->
      if (list.any { it.equals(normalizedTarget, ignoreCase = true) }) {
        list
      } else {
        list + normalizedTarget
      }
    }
  }

  private fun mutateBucket(
    weights: ScoringWeights,
    bucket: LocationDestinationBucket,
    transform: (List<String>) -> List<String>,
  ): ScoringWeights {
    val loc = weights.location
    val updatedLocation =
      when (bucket) {
        LocationDestinationBucket.TIER_1 -> {
          loc.copy(tiers = loc.tiers.copy(tier1 = transform(loc.tiers.tier1)))
        }

        LocationDestinationBucket.TIER_2 -> {
          loc.copy(tiers = loc.tiers.copy(tier2 = transform(loc.tiers.tier2)))
        }

        LocationDestinationBucket.TIER_3 -> {
          loc.copy(tiers = loc.tiers.copy(tier3 = transform(loc.tiers.tier3)))
        }

        LocationDestinationBucket.PROGRESSIVE_ISLANDS -> {
          loc.copy(regions = loc.regions.copy(progressiveIslands = transform(loc.regions.progressiveIslands)))
        }

        LocationDestinationBucket.MODERATE_CONSERVATIVE_STATES -> {
          loc.copy(
            regions =
            loc.regions.copy(
              moderateConservativeStates = transform(loc.regions.moderateConservativeStates),
            ),
          )
        }

        LocationDestinationBucket.STRONG_CONSERVATIVE_STATES -> {
          loc.copy(
            regions = loc.regions.copy(strongConservativeStates = transform(loc.regions.strongConservativeStates)),
          )
        }
      }
    return weights.copy(location = updatedLocation)
  }

  private fun normalizeDestination(bucket: LocationDestinationBucket, raw: String): String {
    val trimmed = raw.trim()
    return when (bucket) {
      LocationDestinationBucket.MODERATE_CONSERVATIVE_STATES,
      LocationDestinationBucket.STRONG_CONSERVATIVE_STATES,
      -> trimmed.uppercase()

      else -> trimmed.lowercase()
    }
  }

  private fun roundTwoDecimals(value: Double): Double =
    (value * PERCENT_ROUNDING_SCALE).roundToInt() / PERCENT_ROUNDING_SCALE

  private companion object {
    private const val MIN_DIMENSION_WEIGHT: Double = 0.0
    private const val MAX_DIMENSION_WEIGHT: Double = 1.0
    private const val MIN_MULTIPLIER: Double = 0.0
    private const val MAX_MULTIPLIER: Double = 3.0
    private const val MIN_HYBRID_PENALTY_FACTOR: Double = 0.0
    private const val MAX_HYBRID_PENALTY_FACTOR: Double = 1.0
    private const val PERCENT_ROUNDING_SCALE: Double = 100.0
  }
}
