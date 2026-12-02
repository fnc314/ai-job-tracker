package dev.fnc314.aijobtracker.backend.ranking

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val MIN_WEIGHT_SUM: Double = 0.99
private const val MAX_WEIGHT_SUM: Double = 1.01

/**
 * Bucketed keyword matching dimension weights (must sum to `1.0`).
 *
 * @property technical Weight for technical keyword matching (default `0.30`).
 * @property experience Weight for experience keyword matching (default `0.25`).
 * @property behavioral Weight for behavioral/cultural keyword matching (default `0.15`).
 * @property career Weight for career alignment keyword matching (default `0.30`).
 */
@Serializable
public data class DimensionWeights(
  public val technical: Double = 0.30,
  public val experience: Double = 0.25,
  public val behavioral: Double = 0.15,
  public val career: Double = 0.30,
) {
  /**
   * Validates that all dimension weights are non-negative and sum to `1.0`.
   *
   * @throws IllegalArgumentException if weights are negative or do not sum to `1.0`.
   */
  public fun validate(): Unit {
    val sum = technical + experience + behavioral + career
    if (sum < MIN_WEIGHT_SUM || sum > MAX_WEIGHT_SUM) {
      throw IllegalArgumentException(
        "Dimension weights must sum to 1.0, got $sum " +
          "(technical=$technical, experience=$experience, behavioral=$behavioral, career=$career)",
      )
    }
    if (technical < 0 || experience < 0 || behavioral < 0 || career < 0) {
      throw IllegalArgumentException("Dimension weights must be non-negative")
    }
  }
}

/**
 * Bucketed scaling multipliers applied to role-level, sector, and location adjustments.
 *
 * @property roleLevel Multiplier for role-level detection bonuses (default `1.0`).
 * @property sector Multiplier for sector alignment bonuses (default `1.0`).
 * @property location Multiplier for location alignment bonuses and penalties (default `1.0`).
 */
@Serializable
public data class BonusMultipliers(
  public val roleLevel: Double = 1.0,
  public val sector: Double = 1.0,
  public val location: Double = 1.0,
) {
  /**
   * Validates that all scaling multipliers are non-negative.
   *
   * @throws IllegalArgumentException if any multiplier is negative.
   */
  public fun validate(): Unit {
    if (roleLevel < 0 || sector < 0 || location < 0) {
      throw IllegalArgumentException("Multipliers must be non-negative")
    }
  }
}

/**
 * Bucketed dynamic weights configuration for the deterministic job fit scorer.
 *
 * Users can adjust dimension weights, scaling multipliers, and multi-factor location policies
 * to influence scoring without manually overriding fit values.
 *
 * @property dimensions Keyword dimension weights ([DimensionWeights]).
 * @property multipliers Role-level, sector, and location scaling multipliers ([BonusMultipliers]).
 * @property location Multi-factor location parameters and user-editable destination tiers ([LocationScoringConfig]).
 */
@Serializable
public data class ScoringWeights(
  /** Keyword dimension weights (must sum to 1.0). */
  public val dimensions: DimensionWeights = DimensionWeights(),
  /** Scaling multipliers for role-level, sector, and location adjustments. */
  public val multipliers: BonusMultipliers = BonusMultipliers(),
  /** Bucketed multi-factor location configuration and destination tiers. */
  public val location: LocationScoringConfig = LocationScoringConfig.DEFAULT,
) {
  /**
   * Predefined presets and JSON serialization helpers for scoring weight configurations.
   */
  public companion object {
    /** Upper bound (15%) on location miss penalties. */
    public const val MAX_LOCATION_PENALTY_CAP: Int = LocationScoringConfig.MAX_PENALTY_CAP

    private val compactJson: Json =
      Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
      }

    private val prettyJson: Json =
      Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
      }

    /**
     * Default baseline scoring weights reflecting standard candidate profile calibration.
     */
    public val DEFAULT: ScoringWeights = ScoringWeights()

    /**
     * Parses a JSON string into [ScoringWeights].
     *
     * Accepts both the canonical bucketed schema (`{"dimensions": {...}, "multipliers": {...}, "location": {...}}`)
     * and legacy flat CLI flags (`{"technical": 0.4, "locationOverride": true, ...}`).
     *
     * @param json Serialized [ScoringWeights] JSON string.
     * @return Deserialized [ScoringWeights].
     */
    public fun fromJson(json: String): ScoringWeights {
      val obj = compactJson.parseToJsonElement(json).jsonObject
      val hasBucketedKeys = "dimensions" in obj || "multipliers" in obj || "location" in obj
      val hasFlatKeys =
        listOf(
          "technical",
          "experience",
          "behavioral",
          "career",
          "roleLevelMultiplier",
          "sectorMultiplier",
          "locationMultiplier",
          "maxLocationPenalty",
          "locationOverride",
        ).any { it in obj }

      if (hasBucketedKeys || !hasFlatKeys) {
        return compactJson.decodeFromString(json)
      }

      // Backward-compatible lift for flat CLI --weights snippets
      return ScoringWeights(
        dimensions =
          DimensionWeights(
            technical = obj["technical"]?.jsonPrimitive?.doubleOrNull ?: DEFAULT.dimensions.technical,
            experience = obj["experience"]?.jsonPrimitive?.doubleOrNull ?: DEFAULT.dimensions.experience,
            behavioral = obj["behavioral"]?.jsonPrimitive?.doubleOrNull ?: DEFAULT.dimensions.behavioral,
            career = obj["career"]?.jsonPrimitive?.doubleOrNull ?: DEFAULT.dimensions.career,
          ),
        multipliers =
          BonusMultipliers(
            roleLevel = obj["roleLevelMultiplier"]?.jsonPrimitive?.doubleOrNull ?: DEFAULT.multipliers.roleLevel,
            sector = obj["sectorMultiplier"]?.jsonPrimitive?.doubleOrNull ?: DEFAULT.multipliers.sector,
            location = obj["locationMultiplier"]?.jsonPrimitive?.doubleOrNull ?: DEFAULT.multipliers.location,
          ),
        location =
          LocationScoringConfig.DEFAULT.copy(
            maxPenalty =
              obj["maxLocationPenalty"]?.jsonPrimitive?.intOrNull ?: LocationScoringConfig.DEFAULT.maxPenalty,
            override =
              obj["locationOverride"]?.jsonPrimitive?.booleanOrNull ?: LocationScoringConfig.DEFAULT.override,
          ),
      )
    }
  }

  /**
   * Serializes this [ScoringWeights] instance to bucketed JSON.
   *
   * @param pretty Whether to format JSON with indentation and line breaks.
   * @return JSON string representation including default values.
   */
  public fun toJson(pretty: Boolean = false): String =
    if (pretty) prettyJson.encodeToString(this) else compactJson.encodeToString(this)

  /**
   * Validates all nested buckets (`dimensions`, `multipliers`, and `location`).
   *
   * @throws IllegalArgumentException if any weight, multiplier, or location rule is invalid.
   */
  public fun validate(): Unit {
    dimensions.validate()
    multipliers.validate()
    location.validate()
  }
}
