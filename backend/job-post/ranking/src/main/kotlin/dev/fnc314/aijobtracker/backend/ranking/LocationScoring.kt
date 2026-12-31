package dev.fnc314.aijobtracker.backend.ranking

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

private object LocationDefaults {
  /** Tier 1 destination bonus, in points. */
  public const val TIER1_BONUS: Int = 8

  /** Tier 2 destination bonus, in points. */
  public const val TIER2_BONUS: Int = 5

  /** Tier 3 destination bonus, in points. */
  public const val TIER3_BONUS: Int = 2

  /** Penalty for moderate conservative states, in points. */
  public const val MODERATE_CONSERVATIVE_PENALTY: Int = -5

  /** Penalty for strong conservative states, in points. */
  public const val STRONG_CONSERVATIVE_PENALTY: Int = -12

  /** Penalty for small, high-cost onsite cities, in points. */
  public const val SMALL_CITY_HIGH_COL_PENALTY: Int = -8

  /** Pittsburgh baseline population used to classify city size. */
  public const val BASELINE_POPULATION: Int = 303_255

  /** Pittsburgh baseline land area in square miles. */
  public const val BASELINE_LAND_AREA_SQ_MI: Double = 55.4

  /** Pittsburgh baseline cost-of-living index. */
  public const val BASELINE_COL_INDEX: Double = 100.0

  /** Fraction of the onsite small-city penalty applied to hybrid roles. */
  public const val HYBRID_PENALTY_FACTOR: Double = 0.5
}

/**
 * Work arrangement detected from a job posting location header and description body.
 */
public enum class WorkMode {
  /** Fully remote / distributed arrangement without mandatory in-office attendance. */
  REMOTE_FULL,

  /** Hybrid arrangement splitting time between home and office. */
  HYBRID,

  /** Full-time in-office / onsite arrangement. */
  ONSITE_FULL_TIME,

  /** Work arrangement could not be determined cleanly from posting text. */
  UNSPECIFIED,
}

/**
 * Geographic location scoring tier matching candidate preference and socio-political alignment.
 */
public enum class LocationTier {
  /** Tier 1: Fully remote or Pittsburgh PA (highest positive bonus). */
  TIER_1_POSITIVE,

  /** Tier 2: Major hubs including NYC, Chicago, DC, Atlanta, SF/LA corridors, Philly, Denver, San Jose, San Diego. */
  TIER_2_POSITIVE_MAJOR,

  /** Tier 3: Progressive/major metros including Miami, Seattle, Portland, Boston, Minneapolis, Columbus, Cleveland, Cincinnati. */
  TIER_3_POSITIVE_MODERATE,

  /** Tier 4: Neutral islands, conservative states, or small high-CoL onsite cities. */
  TIER_4_NEUTRAL_OR_NEGATIVE,

  /** Location influence explicitly overridden to 0%. */
  OVERRIDDEN,
}

/**
 * Reference city metadata for Pittsburgh baseline size/cost-of-living and progressive hub resolution.
 *
 * @property canonicalName Normalized lowercase city name.
 * @property aliases Lowercase aliases or neighborhood/corridor names mapped to this city.
 * @property stateCode Two-letter US state abbreviation.
 * @property population City proper population estimate.
 * @property landAreaSqMi City proper land area in square miles.
 * @property colIndex Cost-of-living index relative to Pittsburgh baseline (`100.0`).
 * @property metroHub Parent metro hub if this city belongs to a larger metro corridor (e.g., Silicon Valley / Greater LA).
 */
@Serializable
public data class CityMetadata(
  public val canonicalName: String,
  public val aliases: List<String> = emptyList(),
  public val stateCode: String,
  public val population: Int,
  public val landAreaSqMi: Double,
  public val colIndex: Double,
  public val metroHub: String? = null,
)

/**
 * Point bonuses awarded to preferred destination tiers.
 *
 * @property tier1 Bonus points for Tier 1 destinations (`Remote`, `Pittsburgh`).
 * @property tier2 Bonus points for Tier 2 major hubs and SV/LA corridors.
 * @property tier3 Bonus points for Tier 3 progressive/large metros.
 */
@Serializable
public data class LocationBonuses(
  public val tier1: Int = LocationDefaults.TIER1_BONUS,
  public val tier2: Int = LocationDefaults.TIER2_BONUS,
  public val tier3: Int = LocationDefaults.TIER3_BONUS,
) {
  /**
   * Validates that all tier bonuses are non-negative.
   *
   * @throws IllegalArgumentException if any bonus is negative.
   */
  public fun validate() {
    require(tier1 >= 0) { "bonuses.tier1 must be non-negative (got $tier1)" }
    require(tier2 >= 0) { "bonuses.tier2 must be non-negative (got $tier2)" }
    require(tier3 >= 0) { "bonuses.tier3 must be non-negative (got $tier3)" }
  }
}

/**
 * Signed point penalties applied to non-preferred location attributes.
 *
 * @property moderateConservative Penalty for moderate conservative states outside progressive islands.
 * @property strongConservative Penalty for strong conservative states outside progressive islands.
 * @property smallCityHighCol Penalty for full-time onsite roles in standalone small high-CoL cities.
 */
@Serializable
public data class LocationPenalties(
  public val moderateConservative: Int = LocationDefaults.MODERATE_CONSERVATIVE_PENALTY,
  public val strongConservative: Int = LocationDefaults.STRONG_CONSERVATIVE_PENALTY,
  public val smallCityHighCol: Int = LocationDefaults.SMALL_CITY_HIGH_COL_PENALTY,
) {
  /**
   * Validates that all penalties are `<= 0`.
   *
   * @throws IllegalArgumentException if any penalty is positive.
   */
  public fun validate() {
    require(moderateConservative <= 0) {
      "penalties.moderateConservative must be <= 0 (got $moderateConservative)"
    }
    require(strongConservative <= 0) {
      "penalties.strongConservative must be <= 0 (got $strongConservative)"
    }
    require(smallCityHighCol <= 0) {
      "penalties.smallCityHighCol must be <= 0 (got $smallCityHighCol)"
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
@Serializable
public data class LocationBaseline(
  public val population: Int = LocationDefaults.BASELINE_POPULATION,
  public val landAreaSqMi: Double = LocationDefaults.BASELINE_LAND_AREA_SQ_MI,
  public val colIndex: Double = LocationDefaults.BASELINE_COL_INDEX,
) {
  /**
   * Validates that all baseline anchor metrics are strictly positive.
   *
   * @throws IllegalArgumentException if any anchor metric is not positive.
   */
  public fun validate() {
    require(population > 0) { "baseline.population must be positive (got $population)" }
    require(landAreaSqMi > 0.0) { "baseline.landAreaSqMi must be positive (got $landAreaSqMi)" }
    require(colIndex > 0.0) { "baseline.colIndex must be positive (got $colIndex)" }
  }
}

/**
 * User-editable city and destination token lists grouped by preference tier.
 *
 * @property tier1 Lowercase Tier 1 destination tokens (`remote`, `pittsburgh`).
 * @property tier2 Lowercase Tier 2 destination tokens including Silicon Valley / Bay Area & Greater LA corridors.
 * @property tier3 Lowercase Tier 3 progressive/major metro tokens.
 */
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
@Serializable
public data class LocationRegions(
  public val progressiveIslands: List<String> = LocationScoringConfig.DEFAULT_PROGRESSIVE_ISLANDS,
  public val moderateConservativeStates: List<String> = LocationScoringConfig.DEFAULT_MODERATE_CONSERVATIVE_STATES,
  public val strongConservativeStates: List<String> = LocationScoringConfig.DEFAULT_STRONG_CONSERVATIVE_STATES,
)

/**
 * Bucketed multi-factor location scoring configuration nested under `location` in [ScoringWeights].
 *
 * Mirrors `frontend/core/data` `LocationScoringConfig` and Firestore `meta/scoring-weights` schema v15.
 *
 * @property override When true, overrides location weighting to 0% regardless of location miss.
 * @property maxPenalty Maximum point penalty (`0..15`, i.e., max 15% of 100) for a location miss.
 * @property hybridPenaltyFactor Attenuation factor (`0.0..1.0`) applied to small-city penalties when work mode is hybrid.
 * @property bonuses Tier bonus points ([LocationBonuses]).
 * @property penalties Conservative state and small-city penalty magnitudes ([LocationPenalties]).
 * @property baseline Pittsburgh baseline size and CoL metrics ([LocationBaseline]).
 * @property tiers User-editable destination tier lists ([LocationTiers]).
 * @property regions User-editable progressive island and conservative state lists ([LocationRegions]).
 * @property customCityAdjustments Optional per-city explicit point overrides keyed by lowercase city name.
 */
@Serializable
public data class LocationScoringConfig(
  public val override: Boolean = false,
  public val maxPenalty: Int = MAX_PENALTY_CAP,
  public val hybridPenaltyFactor: Double = LocationDefaults.HYBRID_PENALTY_FACTOR,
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
   * @throws IllegalArgumentException if any field violates domain bounds.
   */
  public fun validate() {
    require(maxPenalty in 0..MAX_PENALTY_CAP) {
      "location.maxPenalty must be in 0..$MAX_PENALTY_CAP (got $maxPenalty)"
    }
    require(hybridPenaltyFactor in 0.0..1.0) {
      "location.hybridPenaltyFactor must be in 0.0..1.0 (got $hybridPenaltyFactor)"
    }
    bonuses.validate()
    penalties.validate()
    baseline.validate()
  }

  /** Canonical default destination lists and config instance. */
  public companion object {
    /** Upper bound (15%) on location miss penalties. */
    public const val MAX_PENALTY_CAP: Int = 15

    /** Default Tier 1 destination tokens. */
    public val DEFAULT_TIER1_DESTINATIONS: List<String> =
      listOf(
        "remote",
        "pittsburgh",
      )

    /** Default Tier 2 destination tokens including Silicon Valley / Bay Area & Greater LA corridors. */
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

    /** Default Tier 3 destination tokens. */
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
 * Structured output returned by [LocationScorer.evaluate].
 *
 * @property points Net signed score adjustment clamped at `-location.maxPenalty` when negative.
 * @property workMode Detected work mode ([WorkMode]).
 * @property tier Resolved preference tier ([LocationTier]).
 * @property status Short verdict code (`PASS`, `POSITIVE_MAJOR`, `POSITIVE_MODERATE`, `NEUTRAL`, `PENALTY`, or `OVERRIDDEN`).
 * @property reason Human-readable explanation suitable for gaps and markdown summaries.
 * @property matchedDestination Matched city or destination token, if any.
 * @property matchedState Matched conservative state code, if any.
 */
@Serializable
public data class LocationEvaluationResult(
  public val points: Int,
  public val workMode: WorkMode,
  public val tier: LocationTier,
  public val status: String,
  public val reason: String,
  public val matchedDestination: String? = null,
  public val matchedState: String? = null,
)

/**
 * Multi-factor location evaluator implementing Pittsburgh size/CoL baseline comparisons,
 * destination tiers, conservative state scaling, progressive island shielding, hard penalty caps,
 * and anytime 0% location override.
 */
public object LocationScorer {
  private val catalogJson: Json = Json { ignoreUnknownKeys = true }

  /** Curated US city metadata catalog anchored against the Pittsburgh baseline. */
  public val US_CITY_CATALOG: List<CityMetadata> by lazy {
    val stream =
      requireNotNull(LocationScorer::class.java.getResourceAsStream("/city-metadata.json")) {
        "Missing classpath resource /city-metadata.json"
      }
    stream.bufferedReader(Charsets.UTF_8).use { reader ->
      catalogJson.decodeFromString<List<CityMetadata>>(reader.readText())
    }
  }

  private val STATE_NAMES_TO_CODES: Map<String, String> =
    mapOf(
      "alabama" to "AL",
      "alaska" to "AK",
      "arizona" to "AZ",
      "arkansas" to "AR",
      "florida" to "FL",
      "georgia" to "GA",
      "idaho" to "ID",
      "indiana" to "IN",
      "iowa" to "IA",
      "kansas" to "KS",
      "kentucky" to "KY",
      "louisiana" to "LA",
      "mississippi" to "MS",
      "missouri" to "MO",
      "montana" to "MT",
      "nebraska" to "NE",
      "north carolina" to "NC",
      "north dakota" to "ND",
      "ohio" to "OH",
      "oklahoma" to "OK",
      "south carolina" to "SC",
      "south dakota" to "SD",
      "tennessee" to "TN",
      "texas" to "TX",
      "utah" to "UT",
      "west virginia" to "WV",
      "wyoming" to "WY",
    )

  private val REMOTE_CUES: List<Regex> =
    listOf(
      Regex("""\bfully remote\b""", RegexOption.IGNORE_CASE),
      Regex("""\b100% remote\b""", RegexOption.IGNORE_CASE),
      Regex("""\bremote\s*-\s*u\.?s\.?a?\.?\b""", RegexOption.IGNORE_CASE),
      Regex("""\bremote\s*\(\s*u\.?s\.?a?\.?\s*\)""", RegexOption.IGNORE_CASE),
      Regex("""\bremote only\b""", RegexOption.IGNORE_CASE),
      Regex("""\bwork from home\b""", RegexOption.IGNORE_CASE),
      Regex("""\bwfh\b""", RegexOption.IGNORE_CASE),
      Regex(
        """(?:[-–—]\s*remote|\(\s*remote\s*\))(?=\s*$|\s+at\b|\s*[,;|])""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
      ),
    )

  private val HYBRID_CUES: List<Regex> =
    listOf(
      Regex("""\bhybrid\b""", RegexOption.IGNORE_CASE),
      Regex("""\b\d\s*(?:-\s*\d)?\s*days?\s*(?:a|per)?\s*week\s*in[\s-]office\b""", RegexOption.IGNORE_CASE),
      Regex("""\bdays?\s+in\s+(?:the\s+)?office\b""", RegexOption.IGNORE_CASE),
    )

  private val BODY_HYBRID_CUES: List<Regex> =
    listOf(
      Regex(
        """\bhybrid\b(?!\s+(?:mobile|app|apps|cloud|architecture|framework|stack|sdk|sdks|model|models|search|approach|system|systems))""",
        RegexOption.IGNORE_CASE,
      ),
      Regex("""\b\d\s*(?:-\s*\d)?\s*days?\s*(?:a|per)?\s*week\s*in[\s-]office\b""", RegexOption.IGNORE_CASE),
      Regex("""\bdays?\s+in\s+(?:the\s+)?office\b""", RegexOption.IGNORE_CASE),
    )

  private val ONSITE_CUES: List<Regex> =
    listOf(
      Regex("""\bon[\s-]?site\b""", RegexOption.IGNORE_CASE),
      Regex("""\bin[\s-]office\b""", RegexOption.IGNORE_CASE),
      Regex("""\bin[\s-]person\b""", RegexOption.IGNORE_CASE),
      Regex("""\bfull[\s-]?time in[\s-]office\b""", RegexOption.IGNORE_CASE),
    )

  private val HEADER_UPPER_STATE_REGEX: Regex =
    Regex("""(?:^|,\s*|\b[A-Za-z.]+\s+)([A-Z]{2})\b""")

  /**
   * Detects the role's work arrangement ([WorkMode]) from an optional `Location:` header
   * and the full posting text.
   *
   * @param locationHeader Extracted `Location:` header value, or `null`/blank when absent.
   * @param fullText Complete posting text.
   * @return Classified [WorkMode].
   */
  public fun detectWorkMode(locationHeader: String?, fullText: String): WorkMode {
    val header = locationHeader.orEmpty().trim()
    val combined = if (header.isNotEmpty()) {
      "$header\n$fullText"
    } else {
      fullText
    }

    val headerIsHybrid = header.isNotEmpty() && HYBRID_CUES.any { it.containsMatchIn(header) }
    val headerIsOnsite = header.isNotEmpty() && ONSITE_CUES.any { it.containsMatchIn(header) }
    val headerHasRemote =
      header.isNotEmpty() && Regex("""\bremote\b""", RegexOption.IGNORE_CASE).containsMatchIn(header)

    if (headerIsHybrid) {
      return WorkMode.HYBRID
    }
    if (headerHasRemote && !headerIsOnsite) {
      return WorkMode.REMOTE_FULL
    }
    if (headerIsOnsite) {
      return WorkMode.ONSITE_FULL_TIME
    }

    if (BODY_HYBRID_CUES.any { it.containsMatchIn(combined) }) {
      return WorkMode.HYBRID
    }
    val hasOnsite = ONSITE_CUES.any { it.containsMatchIn(combined) }
    val hasStrongRemote = REMOTE_CUES.any { it.containsMatchIn(combined) }
    if (hasStrongRemote && !hasOnsite) {
      return WorkMode.REMOTE_FULL
    }
    if (hasOnsite) {
      return WorkMode.ONSITE_FULL_TIME
    }
    return WorkMode.UNSPECIFIED
  }

  /**
   * Evaluates location alignment for a job posting under bucketed [weights].
   *
   * @param locationHeader Extracted `Location:` header value, or `null` if none.
   * @param fullText Full job posting text.
   * @param weights Active bucketed [ScoringWeights] carrying `multipliers.location` and `location` config.
   * @return Detailed [LocationEvaluationResult] with signed adjustment, work mode, tier, and explanation.
   */
  public fun evaluate(
    locationHeader: String?,
    fullText: String,
    weights: ScoringWeights = ScoringWeights.DEFAULT,
  ): LocationEvaluationResult {
    val config = weights.location
    val workMode = detectWorkMode(locationHeader, fullText)
    if (config.override || weights.multipliers.location == 0.0) {
      return LocationEvaluationResult(
        points = 0,
        workMode = workMode,
        tier = LocationTier.OVERRIDDEN,
        status = "OVERRIDDEN",
        reason = "Location weighting overridden to 0%",
      )
    }

    if (workMode == WorkMode.REMOTE_FULL &&
      config.tiers.tier1.any { it.equals("remote", ignoreCase = true) }
    ) {
      val pts = scaleAndClamp(config.bonuses.tier1, weights)
      return LocationEvaluationResult(
        points = pts,
        workMode = workMode,
        tier = LocationTier.TIER_1_POSITIVE,
        status = "PASS",
        reason = "Fully remote role (+$pts pts, Tier 1)",
        matchedDestination = "remote",
      )
    }

    val matchedCatalogCity = matchCityMetadata(locationHeader, fullText)
    return evaluateCustomCityMatch(locationHeader, fullText, workMode, weights)
      ?: evaluateTierMatch(locationHeader, fullText, workMode, matchedCatalogCity, weights)
      ?: evaluatePenaltyOrNeutral(locationHeader, fullText, workMode, matchedCatalogCity, weights)
  }

  private fun evaluateCustomCityMatch(
    locationHeader: String?,
    fullText: String,
    workMode: WorkMode,
    weights: ScoringWeights,
  ): LocationEvaluationResult? {
    val adjustments = weights.location.customCityAdjustments
    val customMatch = matchDestination(locationHeader, fullText, adjustments.keys.toList()) ?: return null
    val rawPoints =
      adjustments[customMatch]
        ?: adjustments.entries.firstOrNull { it.key.equals(customMatch, ignoreCase = true) }?.value
        ?: 0
    val pts = scaleAndClamp(rawPoints, weights)
    val tier = if (pts >= 0) {
      LocationTier.TIER_3_POSITIVE_MODERATE
    } else {
      LocationTier.TIER_4_NEUTRAL_OR_NEGATIVE
    }
    val status =
      when {
        pts > 0 -> "POSITIVE_MODERATE"
        pts < 0 -> "PENALTY"
        else -> "NEUTRAL"
      }
    return LocationEvaluationResult(
      points = pts,
      workMode = workMode,
      tier = tier,
      status = status,
      reason = "Custom location rule '$customMatch' ($pts pts)",
      matchedDestination = customMatch,
    )
  }

  private fun evaluateTierMatch(
    locationHeader: String?,
    fullText: String,
    workMode: WorkMode,
    matchedCatalogCity: CityMetadata?,
    weights: ScoringWeights,
  ): LocationEvaluationResult? {
    val config = weights.location
    val tierSpecs =
      listOf(
        TierRule(
          tokens = config.tiers.tier1.filterNot { it.equals("remote", ignoreCase = true) },
          bonus = config.bonuses.tier1,
          tier = LocationTier.TIER_1_POSITIVE,
          status = "PASS",
          label = "Tier 1 destination",
        ),
        TierRule(
          tokens = config.tiers.tier2,
          bonus = config.bonuses.tier2,
          tier = LocationTier.TIER_2_POSITIVE_MAJOR,
          status = "POSITIVE_MAJOR",
          label = "Tier 2 hub",
        ),
        TierRule(
          tokens = config.tiers.tier3,
          bonus = config.bonuses.tier3,
          tier = LocationTier.TIER_3_POSITIVE_MODERATE,
          status = "POSITIVE_MODERATE",
          label = "Tier 3 metro",
        ),
      )

    for (spec in tierSpecs) {
      val matched = matchDestination(locationHeader, fullText, spec.tokens) ?: continue
      val pts = scaleAndClamp(spec.bonus, weights)
      return LocationEvaluationResult(
        points = pts,
        workMode = workMode,
        tier = spec.tier,
        status = spec.status,
        reason = "${spec.label} '$matched' (+$pts pts)",
        matchedDestination = matched,
        matchedState = matchedCatalogCity?.stateCode,
      )
    }
    return null
  }

  private fun evaluatePenaltyOrNeutral(
    locationHeader: String?,
    fullText: String,
    workMode: WorkMode,
    matchedCatalogCity: CityMetadata?,
    weights: ScoringWeights,
  ): LocationEvaluationResult {
    val config = weights.location
    val islandMatch = matchDestination(locationHeader, fullText, config.regions.progressiveIslands)
    val detectedState = detectStateCode(locationHeader, fullText, matchedCatalogCity)
    val reasons = mutableListOf<String>()
    val rawPenalty = statePenalty(islandMatch, detectedState, config, reasons) +
      smallCityPenalty(matchedCatalogCity, workMode, config, reasons)

    if (rawPenalty < 0) {
      val clamped = scaleAndClamp(rawPenalty, weights)
      val cap = config.maxPenalty.coerceIn(0, LocationScoringConfig.MAX_PENALTY_CAP)
      val status = if (clamped < 0) {
        "PENALTY"
      } else {
        "NEUTRAL"
      }
      return LocationEvaluationResult(
        points = clamped,
        workMode = workMode,
        tier = LocationTier.TIER_4_NEUTRAL_OR_NEGATIVE,
        status = status,
        reason = "Location penalty ($clamped pts, cap -$cap%): ${reasons.joinToString("; ")}",
        matchedDestination = matchedCatalogCity?.canonicalName ?: islandMatch,
        matchedState = detectedState,
      )
    }

    val neutralReason =
      when {
        islandMatch != null -> "Progressive island '$islandMatch' (neutral 0 pts)"
        !locationHeader.isNullOrBlank() -> "Location '$locationHeader' (neutral 0 pts)"
        else -> "No location penalty applied (neutral 0 pts)"
      }
    return LocationEvaluationResult(
      points = 0,
      workMode = workMode,
      tier = LocationTier.TIER_4_NEUTRAL_OR_NEGATIVE,
      status = "NEUTRAL",
      reason = neutralReason,
      matchedDestination = matchedCatalogCity?.canonicalName ?: islandMatch,
      matchedState = detectedState,
    )
  }

  private fun statePenalty(
    islandMatch: String?,
    detectedState: String?,
    config: LocationScoringConfig,
    reasons: MutableList<String>,
  ): Int {
    if (islandMatch != null) {
      reasons.add("progressive island '$islandMatch' shields state penalty")
      return 0
    }

    val state = detectedState ?: return 0
    val (category, penalty) = when {
      config.regions.strongConservativeStates.any { it.equals(state, ignoreCase = true) } -> {
        "strong" to config.penalties.strongConservative
      }

      config.regions.moderateConservativeStates.any { it.equals(state, ignoreCase = true) } -> {
        "moderate" to config.penalties.moderateConservative
      }

      else -> {
        return 0
      }
    }
    reasons.add("$category conservative state $state ($penalty pts)")
    return penalty
  }

  private fun smallCityPenalty(
    city: CityMetadata?,
    workMode: WorkMode,
    config: LocationScoringConfig,
    reasons: MutableList<String>,
  ): Int {
    val candidate = city ?: return 0
    if (candidate.metroHub != null ||
      candidate.population > config.baseline.population ||
      candidate.landAreaSqMi > config.baseline.landAreaSqMi ||
      candidate.colIndex <= config.baseline.colIndex
    ) {
      return 0
    }

    val adjustment = when (workMode) {
      WorkMode.ONSITE_FULL_TIME -> config.penalties.smallCityHighCol
      WorkMode.HYBRID -> (config.penalties.smallCityHighCol * config.hybridPenaltyFactor).roundToInt()
      WorkMode.REMOTE_FULL, WorkMode.UNSPECIFIED -> 0
    }
    if (adjustment < 0) {
      reasons.add(
        "small high-CoL city '${candidate.canonicalName}' (${workMode.name.lowercase()}, $adjustment pts)",
      )
      return adjustment
    }
    return 0
  }

  private fun scaleAndClamp(rawPoints: Int, weights: ScoringWeights): Int {
    val scaled = (rawPoints * weights.multipliers.location).roundToInt()
    val maxPenalty = weights.location.maxPenalty.coerceIn(0, LocationScoringConfig.MAX_PENALTY_CAP)
    return if (scaled < 0) {
      maxOf(scaled, -maxPenalty)
    } else {
      scaled
    }
  }

  private fun matchCityMetadata(locationHeader: String?, fullText: String): CityMetadata? {
    val candidates =
      US_CITY_CATALOG
        .flatMap { city ->
          (listOf(city.canonicalName) + city.aliases).map { alias -> alias to city }
        }.sortedByDescending { it.first.length }

    val searchTexts =
      listOfNotNull(
        locationHeader?.takeIf { it.isNotBlank() },
        fullText.takeIf { it.isNotBlank() },
      )
    for (text in searchTexts) {
      val matched = candidates.firstOrNull { (alias, _) -> matchesToken(text, alias) }?.second
      if (matched != null) {
        return matched
      }
    }
    return null
  }

  private fun matchDestination(
    locationHeader: String?,
    fullText: String,
    tokens: List<String>,
  ): String? {
    val sorted =
      tokens
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals("remote", ignoreCase = true) }
        .distinctBy { it.lowercase() }
        .sortedByDescending { it.length }
        .toList()
    if (sorted.isEmpty()) {
      return null
    }

    val searchTexts =
      listOfNotNull(
        locationHeader?.takeIf { it.isNotBlank() },
        fullText.takeIf { it.isNotBlank() },
      )
    for (text in searchTexts) {
      val matched = sorted.firstOrNull { token -> matchesToken(text, token) }
      if (matched != null) {
        return matched.lowercase()
      }
    }
    return null
  }

  private fun matchesToken(text: String, token: String): Boolean {
    val normalized = token.trim().lowercase()
    // Disambiguate Los Angeles shorthand "la" from Louisiana state suffix (", LA")
    if (normalized == "la") {
      val explicitLaPhrase =
        Regex("""\b(los angeles|l\.a\.|greater la|la metro|la,\s*ca)\b""", RegexOption.IGNORE_CASE)
      if (explicitLaPhrase.containsMatchIn(text)) {
        return true
      }
      val standaloneUpperLa = Regex("""(?<!,\s)\bLA\b(?!\s*,)""")
      return standaloneUpperLa.containsMatchIn(text) && !Regex(""",\s*LA\b""").containsMatchIn(text)
    }

    // Disambiguate two-letter state codes if user added state abbreviations directly
    if (normalized.length == 2 && token == token.uppercase()) {
      return HEADER_UPPER_STATE_REGEX.findAll(text).any { it.groupValues[1] == token }
    }

    val escaped = Regex.escape(normalized)
    val boundaryRegex = Regex("""(?:^|[\s,;/(\-])$escaped(?=$|[\s,;.)/\-])""", RegexOption.IGNORE_CASE)
    return boundaryRegex.containsMatchIn(text)
  }

  private fun detectStateCode(
    locationHeader: String?,
    fullText: String,
    matchedCity: CityMetadata?,
  ): String? {
    if (matchedCity != null) {
      return matchedCity.stateCode
    }
    val searchTexts =
      listOfNotNull(
        locationHeader?.takeIf { it.isNotBlank() },
        fullText.takeIf { it.isNotBlank() },
      )
    for (text in searchTexts) {
      val upperCode =
        HEADER_UPPER_STATE_REGEX
          .findAll(text)
          .map { it.groupValues[1] }
          .firstOrNull { it != "US" && it != "UK" }
      if (upperCode != null) {
        return upperCode
      }

      for ((stateName, code) in STATE_NAMES_TO_CODES) {
        val regex = Regex("""\b${Regex.escape(stateName)}\b""", RegexOption.IGNORE_CASE)
        if (regex.containsMatchIn(text)) {
          return code
        }
      }
    }
    return null
  }

  /**
   * Describes a location tier rule and its resulting score classification.
   *
   * @property tokens Location aliases that activate this rule.
   * @property bonus Points awarded when the rule matches.
   * @property tier Public scoring tier assigned to the match.
   * @property status Evaluation status emitted for the match.
   * @property label Human-readable reason label for the match.
   */
  private data class TierRule(
    public val tokens: List<String>,
    public val bonus: Int,
    public val tier: LocationTier,
    public val status: String,
    public val label: String,
  )
}
