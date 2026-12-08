package dev.fnc314.aijobtracker.frontend.core.data.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.time.Instant

private const val WEIGHT_SUM_TOLERANCE: Double = 0.01
private const val MIN_MULTIPLIER: Double = 0.0
private const val MAX_MULTIPLIER: Double = 3.0
private const val DEFAULT_MODERATE_CONSERVATIVE_PENALTY: Int = -5
private const val DEFAULT_STRONG_CONSERVATIVE_PENALTY: Int = -12
private const val DEFAULT_SMALL_CITY_HIGH_COL_PENALTY: Int = -8

/**
 * Bucketed keyword matching dimension weights (must sum to `1.0`).
 *
 * @property technical Weight for technical keyword matching (default `0.30`).
 * @property experience Weight for experience keyword matching (default `0.25`).
 * @property behavioral Weight for behavioral/cultural keyword matching (default `0.15`).
 * @property career Weight for career alignment keyword matching (default `0.30`).
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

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
   * @return List of validation errors (empty when valid).
   */
  public fun validate(): List<String> = buildList {
    val sum = technical + experience + behavioral + career
    if (abs(sum - 1.0) > WEIGHT_SUM_TOLERANCE) {
      add("Dimension weights must sum to 1.0 (currently ${(sum * PERCENT_MULTIPLIER).toInt()}%)")
    }
    if (technical < 0.0 || experience < 0.0 || behavioral < 0.0 || career < 0.0) {
      add("Dimension weights must be non-negative")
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
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class BonusMultipliers(
  public val roleLevel: Double = 1.0,
  public val sector: Double = 1.0,
  public val location: Double = 1.0,
) {
  /**
   * Validates that all multipliers fall within `0.0..3.0`.
   *
   * @return List of validation errors (empty when valid).
   */
  public fun validate(): List<String> = buildList {
    val validRange = MIN_MULTIPLIER..MAX_MULTIPLIER
    if (roleLevel !in validRange || sector !in validRange || location !in validRange) {
      add("Multipliers must be between $MIN_MULTIPLIER and $MAX_MULTIPLIER")
    }
  }
}

/**
 * Point bonuses awarded to preferred location tiers.
 *
 * @property tier1 Bonus points for Tier 1 destinations (Remote, Pittsburgh).
 * @property tier2 Bonus points for Tier 2 major hubs and SV/LA corridors.
 * @property tier3 Bonus points for Tier 3 progressive/large metros.
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class LocationBonuses(
  public val tier1: Int = 8,
  public val tier2: Int = 5,
  public val tier3: Int = 2,
) {
  /**
   * Validates that all tier bonuses are non-negative.
   *
   * @return List of validation errors (empty when valid).
   */
  public fun validate(): List<String> = buildList {
    if (tier1 < 0) add("tier1 bonus must be non-negative (got $tier1)")
    if (tier2 < 0) add("tier2 bonus must be non-negative (got $tier2)")
    if (tier3 < 0) add("tier3 bonus must be non-negative (got $tier3)")
  }
}

/**
 * Signed point penalties applied to non-preferred location attributes.
 *
 * @property moderateConservative Penalty for moderate conservative states outside progressive islands.
 * @property strongConservative Penalty for strong conservative states outside progressive islands.
 * @property smallCityHighCol Penalty for full-time onsite roles in standalone small high-CoL cities.
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class LocationPenalties(
  public val moderateConservative: Int = DEFAULT_MODERATE_CONSERVATIVE_PENALTY,
  public val strongConservative: Int = DEFAULT_STRONG_CONSERVATIVE_PENALTY,
  public val smallCityHighCol: Int = DEFAULT_SMALL_CITY_HIGH_COL_PENALTY,
) {
  /**
   * Validates that all penalties are `<= 0`.
   *
   * @return List of validation errors (empty when valid).
   */
  public fun validate(): List<String> = buildList {
    if (moderateConservative > 0) {
      add("moderateConservative penalty must be <= 0 (got $moderateConservative)")
    }
    if (strongConservative > 0) {
      add("strongConservative penalty must be <= 0 (got $strongConservative)")
    }
    if (smallCityHighCol > 0) {
      add("smallCityHighCol penalty must be <= 0 (got $smallCityHighCol)")
    }
  }
}

/**
 * Pittsburgh baseline size and cost-of-living comparison anchors.
 *
 * @property population City proper population anchor (`303_255`).
 * @property landAreaSqMi City proper land area in square miles (`55.4`).
 * @property colIndex Relative cost-of-living index (`100.0` = Pittsburgh).
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class LocationBaseline(
  public val population: Int = 303_255,
  public val landAreaSqMi: Double = 55.4,
  public val colIndex: Double = 100.0,
) {
  /**
   * Validates that all baseline anchor metrics are strictly positive.
   *
   * @return List of validation errors (empty when valid).
   */
  public fun validate(): List<String> = buildList {
    if (population <= 0) add("baseline population must be positive (got $population)")
    if (landAreaSqMi <= 0.0) add("baseline landAreaSqMi must be positive (got $landAreaSqMi)")
    if (colIndex <= 0.0) add("baseline colIndex must be positive (got $colIndex)")
  }
}

/**
 * User-editable city and destination token lists grouped by preference tier.
 *
 * @property tier1 Lowercase Tier 1 destinations (e.g. `remote`, `pittsburgh`).
 * @property tier2 Lowercase Tier 2 major hubs including Silicon Valley/Bay Area & Greater LA corridors.
 * @property tier3 Lowercase Tier 3 progressive/major metros.
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class LocationTiers(
  public val tier1: List<String> = LocationScoringConfig.DEFAULT_TIER1_DESTINATIONS,
  public val tier2: List<String> = LocationScoringConfig.DEFAULT_TIER2_DESTINATIONS,
  public val tier3: List<String> = LocationScoringConfig.DEFAULT_TIER3_DESTINATIONS,
)

/**
 * User-editable regional socio-political lists driving progressive island shielding and state penalties.
 *
 * @property progressiveIslands Lowercase progressive/LGBTQ+-friendly cities shielded from state penalties.
 * @property moderateConservativeStates Two-letter state codes receiving moderate conservative penalty.
 * @property strongConservativeStates Two-letter state codes receiving strong conservative penalty.
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class LocationRegions(
  public val progressiveIslands: List<String> = LocationScoringConfig.DEFAULT_PROGRESSIVE_ISLANDS,
  public val moderateConservativeStates: List<String> = LocationScoringConfig.DEFAULT_MODERATE_CONSERVATIVE_STATES,
  public val strongConservativeStates: List<String> = LocationScoringConfig.DEFAULT_STRONG_CONSERVATIVE_STATES,
)

/**
 * Bucketed multi-factor location scoring configuration nested under `location` in [ScoringWeights].
 *
 * @property override When true, overrides location weighting to 0% regardless of location miss.
 * @property maxPenalty Maximum point penalty (`0..15`, i.e., max 15% of 100) for a location miss.
 * @property hybridPenaltyFactor Attenuation factor (`0.0..1.0`) for small-city high-CoL penalties in hybrid mode.
 * @property bonuses Tier bonus points ([LocationBonuses]).
 * @property penalties Conservative state and small-city penalty magnitudes ([LocationPenalties]).
 * @property baseline Pittsburgh baseline size and CoL metrics ([LocationBaseline]).
 * @property tiers User-editable destination tier lists ([LocationTiers]).
 * @property regions User-editable progressive island and conservative state lists ([LocationRegions]).
 * @property customCityAdjustments Optional per-city explicit point overrides keyed by lowercase city name.
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class LocationScoringConfig(
  public val override: Boolean = false,
  public val maxPenalty: Int = MAX_PENALTY_CAP,
  public val hybridPenaltyFactor: Double = 0.5,
  public val bonuses: LocationBonuses = LocationBonuses(),
  public val penalties: LocationPenalties = LocationPenalties(),
  public val baseline: LocationBaseline = LocationBaseline(),
  public val tiers: LocationTiers = LocationTiers(),
  public val regions: LocationRegions = LocationRegions(),
  public val customCityAdjustments: Map<String, Int> = emptyMap(),
) {
  /**
   * Validates all nested location configuration buckets and scalar bounds.
   *
   * @return List of validation error descriptions (empty when valid).
   */
  public fun validate(): List<String> = buildList {
    if (maxPenalty !in 0..MAX_PENALTY_CAP) {
      add("Max location penalty must be between 0 and $MAX_PENALTY_CAP (got $maxPenalty)")
    }
    if (hybridPenaltyFactor < 0.0 || hybridPenaltyFactor > 1.0) {
      add("hybridPenaltyFactor must be in 0.0..1.0 (got $hybridPenaltyFactor)")
    }
    addAll(bonuses.validate())
    addAll(penalties.validate())
    addAll(baseline.validate())
  }

  /** Canonical default destination/region lists and config instance. */
  public companion object {
    /** Upper bound on location miss penalty in points/percentage (15%). */
    public const val MAX_PENALTY_CAP: Int = 15

    /** Default Tier 1 destinations. */
    public val DEFAULT_TIER1_DESTINATIONS: List<String> =
      listOf(
        "remote",
        "pittsburgh",
      )

    /** Default Tier 2 destinations including SV/Bay Area & Greater LA corridors. */
    public val DEFAULT_TIER2_DESTINATIONS: List<String> =
      listOf(
        "new york",
        "nyc",
        "manhattan",
        "brooklyn",
        "chicago",
        "washington dc",
        "washington, dc",
        "district of columbia",
        "atlanta",
        "san francisco",
        "sf",
        "los angeles",
        "la",
        "philadelphia",
        "philly",
        "denver",
        "san jose",
        "san diego",
        "mountain view",
        "palo alto",
        "menlo park",
        "sunnyvale",
        "santa clara",
        "cupertino",
        "redwood city",
        "san mateo",
        "fremont",
        "oakland",
        "berkeley",
        "south san francisco",
        "santa monica",
        "culver city",
        "burbank",
        "pasadena",
        "el segundo",
        "playa vista",
        "irvine",
        "glendale",
        "long beach",
        "costa mesa",
        "venice",
        "beverly hills",
        "west hollywood",
        "anaheim",
      )

    /** Default Tier 3 destinations. */
    public val DEFAULT_TIER3_DESTINATIONS: List<String> =
      listOf(
        "miami",
        "seattle",
        "portland",
        "boston",
        "cambridge",
        "somerville",
        "minneapolis",
        "st. paul",
        "saint paul",
        "columbus",
        "cleveland",
        "cincinnati",
        "baltimore",
        "madison",
        "ann arbor",
        "sacramento",
        "bellevue",
        "redmond",
      )

    /** Default progressive islands inside conservative states. */
    public val DEFAULT_PROGRESSIVE_ISLANDS: List<String> =
      listOf(
        "atlanta",
        "miami",
        "columbus",
        "cleveland",
        "cincinnati",
        "austin",
        "chapel hill",
        "durham",
        "asheville",
        "savannah",
        "st. petersburg",
      )

    /** Default moderate conservative two-letter state codes. */
    public val DEFAULT_MODERATE_CONSERVATIVE_STATES: List<String> =
      listOf(
        "NC",
        "SC",
        "GA",
        "OH",
        "AZ",
        "NE",
        "IA",
        "KS",
        "MT",
        "AK",
      )

    /** Default strong conservative two-letter state codes. */
    public val DEFAULT_STRONG_CONSERVATIVE_STATES: List<String> =
      listOf(
        "TX",
        "FL",
        "TN",
        "AL",
        "MS",
        "LA",
        "AR",
        "OK",
        "MO",
        "IN",
        "KY",
        "WV",
        "ID",
        "WY",
        "ND",
        "SD",
        "UT",
      )

    /** Default location scoring configuration matching canonical schema v15. */
    public val DEFAULT: LocationScoringConfig = LocationScoringConfig()
  }
}

/**
 * Bucketed dynamic weights configuration for deterministic fit scoring.
 *
 * @property dimensions Keyword dimension weights ([DimensionWeights]).
 * @property multipliers Role-level, sector, and location scaling multipliers ([BonusMultipliers]).
 * @property location Multi-factor location parameters and editable destination tiers ([LocationScoringConfig]).
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class ScoringWeights(
  public val dimensions: DimensionWeights = DimensionWeights(),
  public val multipliers: BonusMultipliers = BonusMultipliers(),
  public val location: LocationScoringConfig = LocationScoringConfig.DEFAULT,
) {
  /**
   * Validates all nested weight buckets.
   *
   * @return List of validation error descriptions (empty when valid).
   */
  public fun validate(): List<String> = buildList {
    addAll(dimensions.validate())
    addAll(multipliers.validate())
    addAll(location.validate())
  }

  /** Default standard weights configuration. */
  public companion object {
    /** Upper bound on location miss penalty in points/percentage (15%). */
    public const val MAX_LOCATION_PENALTY_CAP: Int = LocationScoringConfig.MAX_PENALTY_CAP

    /** Default scoring weights instance. */
    public val DEFAULT: ScoringWeights = ScoringWeights()
  }
}

/**
 * Singleton Firestore `meta/scoring-weights` configuration payload.
 *
 * @property weights Active bucketed [ScoringWeights] configuration.
 * @property schemaVersion Schema version integer (currently 15).
 * @property updatedAt ISO-8601 timestamp string of the latest persisted update.
 */
@Immutable
private const val PERCENT_MULTIPLIER = 100

@Serializable
public data class ScoringConfigRecord(
  public val weights: ScoringWeights = ScoringWeights.DEFAULT,
  public val schemaVersion: Int = 15,
  public val updatedAt: String = "",
)

/**
 * Objective candidate-to-role fit evaluation and gap assessment against verified candidate experience.
 *
 * Grounded in the candidate profile (`01-candidate-profile.md`), this model encapsulates rubric scores
 * and technical or geographical gap tags.
 *
 * @property rubricVersion Evaluation rubric algorithm version.
 * @property score Calculated alignment score on a scale from 0 to 100.
 * @property evaluatedAt Timestamp when the fit assessment was computed.
 * @property gaps List of identified alignment deficiencies (e.g. `"fit:gap-ios"`, `"compensation:below-band"`).
 * @property weights Dynamic scoring weights used for this evaluation.
 */
public data class TrackerFit(
  public val rubricVersion: Int = 1,
  public val score: Int? = null,
  public val evaluatedAt: Instant?,
  public val gaps: ImmutableList<String>,
  public val weights: ScoringWeights? = null,
)
