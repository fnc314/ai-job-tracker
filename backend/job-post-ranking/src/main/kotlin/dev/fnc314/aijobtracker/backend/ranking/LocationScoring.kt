package dev.fnc314.aijobtracker.backend.ranking

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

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
  public val tier1: Int = 8,
  public val tier2: Int = 5,
  public val tier3: Int = 2,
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
  public val moderateConservative: Int = -5,
  public val strongConservative: Int = -12,
  public val smallCityHighCol: Int = -8,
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
  public val population: Int = 303_255,
  public val landAreaSqMi: Double = 55.4,
  public val colIndex: Double = 100.0,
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
  /** Curated US city metadata catalog anchored against the Pittsburgh baseline. */
  public val US_CITY_CATALOG: List<CityMetadata> =
    listOf(
      // Baseline anchor
      CityMetadata("pittsburgh", listOf("pgh"), "PA", 303_255, 55.4, 100.0),
      // Tier 2 primary metros & corridors
      CityMetadata("new york", listOf("nyc", "manhattan", "brooklyn"), "NY", 8_258_035, 300.5, 178.0),
      CityMetadata("chicago", emptyList(), "IL", 2_664_452, 227.7, 118.0),
      CityMetadata("washington dc", listOf("washington, dc", "district of columbia"), "DC", 678_972, 61.1, 152.0),
      CityMetadata("atlanta", emptyList(), "GA", 510_823, 135.3, 109.0),
      CityMetadata("san francisco", listOf("sf"), "CA", 808_988, 46.9, 179.0),
      CityMetadata("los angeles", listOf("la"), "CA", 3_820_914, 469.5, 151.0),
      CityMetadata("philadelphia", listOf("philly"), "PA", 1_550_542, 134.4, 109.0),
      CityMetadata("denver", emptyList(), "CO", 716_577, 153.1, 116.0),
      CityMetadata("san jose", emptyList(), "CA", 969_655, 178.2, 165.0),
      CityMetadata("san diego", emptyList(), "CA", 1_388_320, 325.9, 147.0),
      // Silicon Valley & Bay Area corridor (never penalized as standalone small cities)
      CityMetadata("mountain view", emptyList(), "CA", 82_376, 12.0, 175.0, metroHub = "san jose"),
      CityMetadata("palo alto", emptyList(), "CA", 68_572, 23.9, 185.0, metroHub = "san jose"),
      CityMetadata("menlo park", emptyList(), "CA", 33_780, 9.8, 180.0, metroHub = "san jose"),
      CityMetadata("sunnyvale", emptyList(), "CA", 155_805, 22.1, 172.0, metroHub = "san jose"),
      CityMetadata("santa clara", emptyList(), "CA", 127_647, 18.3, 170.0, metroHub = "san jose"),
      CityMetadata("cupertino", emptyList(), "CA", 60_381, 11.3, 178.0, metroHub = "san jose"),
      CityMetadata("redwood city", emptyList(), "CA", 84_292, 19.3, 170.0, metroHub = "san francisco"),
      CityMetadata("san mateo", emptyList(), "CA", 105_661, 12.1, 172.0, metroHub = "san francisco"),
      CityMetadata("fremont", emptyList(), "CA", 230_504, 78.3, 158.0, metroHub = "san francisco"),
      CityMetadata("oakland", emptyList(), "CA", 436_504, 55.9, 146.0, metroHub = "san francisco"),
      CityMetadata("berkeley", emptyList(), "CA", 118_962, 10.4, 155.0, metroHub = "san francisco"),
      CityMetadata("south san francisco", emptyList(), "CA", 66_105, 9.2, 168.0, metroHub = "san francisco"),
      // Greater Los Angeles / Orange County corridor
      CityMetadata("santa monica", emptyList(), "CA", 93_076, 8.4, 170.0, metroHub = "los angeles"),
      CityMetadata("culver city", emptyList(), "CA", 40_779, 5.1, 162.0, metroHub = "los angeles"),
      CityMetadata("burbank", emptyList(), "CA", 107_337, 17.4, 150.0, metroHub = "los angeles"),
      CityMetadata("pasadena", emptyList(), "CA", 138_699, 23.0, 152.0, metroHub = "los angeles"),
      CityMetadata("el segundo", emptyList(), "CA", 17_272, 5.5, 155.0, metroHub = "los angeles"),
      CityMetadata("playa vista", emptyList(), "CA", 12_000, 1.3, 160.0, metroHub = "los angeles"),
      CityMetadata("irvine", emptyList(), "CA", 307_670, 65.6, 156.0, metroHub = "los angeles"),
      CityMetadata("glendale", emptyList(), "CA", 196_543, 30.5, 148.0, metroHub = "los angeles"),
      CityMetadata("long beach", emptyList(), "CA", 466_742, 50.7, 142.0, metroHub = "los angeles"),
      CityMetadata("costa mesa", emptyList(), "CA", 111_918, 15.8, 152.0, metroHub = "los angeles"),
      CityMetadata("venice", emptyList(), "CA", 37_705, 3.1, 165.0, metroHub = "los angeles"),
      CityMetadata("beverly hills", emptyList(), "CA", 32_701, 5.7, 185.0, metroHub = "los angeles"),
      CityMetadata("west hollywood", emptyList(), "CA", 35_757, 1.9, 172.0, metroHub = "los angeles"),
      CityMetadata("anaheim", emptyList(), "CA", 346_824, 50.3, 144.0, metroHub = "los angeles"),
      // Tier 3 metros & Seattle/Boston corridors
      CityMetadata("miami", emptyList(), "FL", 455_924, 36.0, 128.0),
      CityMetadata("seattle", emptyList(), "WA", 755_078, 83.8, 150.0),
      CityMetadata("bellevue", emptyList(), "WA", 151_854, 33.5, 152.0, metroHub = "seattle"),
      CityMetadata("redmond", emptyList(), "WA", 73_256, 16.5, 150.0, metroHub = "seattle"),
      CityMetadata("portland", emptyList(), "OR", 630_498, 133.5, 122.0),
      CityMetadata("boston", emptyList(), "MA", 653_833, 48.3, 148.0),
      CityMetadata("cambridge", emptyList(), "MA", 118_214, 6.4, 155.0, metroHub = "boston"),
      CityMetadata("somerville", emptyList(), "MA", 81_045, 4.1, 148.0, metroHub = "boston"),
      CityMetadata("minneapolis", emptyList(), "MN", 425_115, 54.0, 107.0),
      CityMetadata("st. paul", listOf("saint paul"), "MN", 303_820, 52.0, 104.0),
      CityMetadata("columbus", emptyList(), "OH", 913_175, 220.0, 96.0),
      CityMetadata("cleveland", emptyList(), "OH", 362_656, 77.7, 92.0),
      CityMetadata("cincinnati", emptyList(), "OH", 311_097, 77.8, 95.0),
      CityMetadata("baltimore", emptyList(), "MD", 565_239, 80.9, 108.0),
      CityMetadata("madison", emptyList(), "WI", 280_305, 79.6, 106.0),
      CityMetadata("ann arbor", emptyList(), "MI", 119_381, 28.2, 108.0),
      CityMetadata("sacramento", emptyList(), "CA", 526_384, 98.6, 121.0),
      // Progressive islands in conservative states
      CityMetadata("austin", emptyList(), "TX", 979_882, 319.9, 107.0),
      CityMetadata("chapel hill", emptyList(), "NC", 61_960, 21.3, 110.0),
      CityMetadata("durham", emptyList(), "NC", 296_186, 112.9, 104.0),
      CityMetadata("asheville", emptyList(), "NC", 95_056, 45.2, 107.0),
      CityMetadata("savannah", emptyList(), "GA", 147_780, 106.8, 97.0),
      CityMetadata("st. petersburg", listOf("saint petersburg"), "FL", 263_553, 61.8, 106.0),
      // Standalone small high-CoL cities (<= Pittsburgh pop 303,255 & <= area 55.4 sq mi & CoL > 100.0)
      CityMetadata("boulder", emptyList(), "CO", 105_485, 26.3, 135.0),
      CityMetadata("bend", emptyList(), "OR", 104_557, 33.3, 126.0),
      CityMetadata("santa barbara", emptyList(), "CA", 88_665, 19.5, 165.0),
      CityMetadata("stamford", emptyList(), "CT", 135_470, 37.6, 132.0),
      CityMetadata("burlington", emptyList(), "VT", 44_743, 10.3, 118.0),
      CityMetadata("bozeman", emptyList(), "MT", 56_127, 20.9, 125.0),
      CityMetadata("napa", emptyList(), "CA", 79_246, 18.1, 148.0),
      CityMetadata("sarasota", emptyList(), "FL", 57_602, 14.7, 112.0),
      CityMetadata("provo", emptyList(), "UT", 115_162, 41.7, 106.0),
      // Major conservative-state cities (not progressive islands)
      CityMetadata("dallas", emptyList(), "TX", 1_302_868, 339.6, 105.0),
      CityMetadata("houston", emptyList(), "TX", 2_314_157, 640.4, 99.0),
      CityMetadata("san antonio", emptyList(), "TX", 1_495_295, 498.8, 93.0),
      CityMetadata("charlotte", emptyList(), "NC", 911_311, 308.3, 101.0),
      CityMetadata("raleigh", emptyList(), "NC", 482_295, 147.1, 103.0),
      CityMetadata("nashville", emptyList(), "TN", 687_788, 475.8, 103.0),
      CityMetadata("salt lake city", emptyList(), "UT", 209_593, 110.3, 107.0),
      CityMetadata("tampa", emptyList(), "FL", 403_364, 114.0, 106.0),
      CityMetadata("orlando", emptyList(), "FL", 320_742, 110.6, 105.0),
      CityMetadata("jacksonville", emptyList(), "FL", 985_843, 747.3, 97.0),
      CityMetadata("new orleans", emptyList(), "LA", 364_136, 169.4, 98.0),
      CityMetadata("indianapolis", emptyList(), "IN", 879_293, 361.7, 94.0),
      CityMetadata("phoenix", emptyList(), "AZ", 1_650_070, 518.0, 107.0),
    )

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
      Regex("""\bremote\s*-\s*us\b""", RegexOption.IGNORE_CASE),
      Regex("""\bremote\s*\(\s*us\s*\)""", RegexOption.IGNORE_CASE),
      Regex("""\bremote only\b""", RegexOption.IGNORE_CASE),
      Regex("""\bwork from home\b""", RegexOption.IGNORE_CASE),
      Regex("""\bwfh\b""", RegexOption.IGNORE_CASE),
    )

  private val HYBRID_CUES: List<Regex> =
    listOf(
      Regex("""\bhybrid\b""", RegexOption.IGNORE_CASE),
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
  public fun detectWorkMode(
    locationHeader: String?,
    fullText: String,
  ): WorkMode {
    val header = locationHeader.orEmpty().trim()
    val combined = if (header.isNotEmpty()) "$header\n$fullText" else fullText

    val headerIsHybrid = header.isNotEmpty() && HYBRID_CUES.any { it.containsMatchIn(header) }
    val headerIsOnsite = header.isNotEmpty() && ONSITE_CUES.any { it.containsMatchIn(header) }
    val headerHasRemote =
      header.isNotEmpty() && Regex("""\bremote\b""", RegexOption.IGNORE_CASE).containsMatchIn(header)

    if (headerIsHybrid) return WorkMode.HYBRID
    if (headerHasRemote && !headerIsOnsite) return WorkMode.REMOTE_FULL
    if (headerIsOnsite) return WorkMode.ONSITE_FULL_TIME

    if (HYBRID_CUES.any { it.containsMatchIn(combined) }) return WorkMode.HYBRID
    val hasOnsite = ONSITE_CUES.any { it.containsMatchIn(combined) }
    val hasStrongRemote = REMOTE_CUES.any { it.containsMatchIn(combined) }
    if (hasStrongRemote && !hasOnsite) return WorkMode.REMOTE_FULL
    if (hasOnsite) return WorkMode.ONSITE_FULL_TIME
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
    if (config.override || weights.multipliers.location == 0.0) {
      return LocationEvaluationResult(
        points = 0,
        workMode = detectWorkMode(locationHeader, fullText),
        tier = LocationTier.OVERRIDDEN,
        status = "OVERRIDDEN",
        reason = "Location weighting overridden to 0%",
      )
    }

    val workMode = detectWorkMode(locationHeader, fullText)
    val rawSearchText = locationHeader?.takeIf { it.isNotBlank() } ?: fullText

    // Step 1: Remote full-time shortcut when "remote" is in Tier 1 destinations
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

    val matchedCatalogCity =
      matchCityMetadata(rawSearchText)
        ?: if (locationHeader.isNullOrBlank()) null else matchCityMetadata(fullText)

    // Step 2: Custom per-city explicit adjustment overrides
    val customMatch =
      matchDestination(rawSearchText, config.customCityAdjustments.keys.toList())
        ?: if (locationHeader.isNullOrBlank()) {
          null
        } else {
          matchDestination(
            fullText,
            config.customCityAdjustments.keys.toList(),
          )
        }
    if (customMatch != null) {
      val rawPoints =
        config.customCityAdjustments[customMatch]
          ?: config.customCityAdjustments.entries
            .firstOrNull {
              it.key.equals(
                customMatch,
                ignoreCase = true,
              )
            }?.value
          ?: 0
      val pts = scaleAndClamp(rawPoints, weights)
      val tier = if (pts >= 0) LocationTier.TIER_3_POSITIVE_MODERATE else LocationTier.TIER_4_NEUTRAL_OR_NEGATIVE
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

    // Step 3: Tier 1 destinations (non-remote, e.g., Pittsburgh PA)
    val tier1Tokens = config.tiers.tier1.filterNot { it.equals("remote", ignoreCase = true) }
    val tier1Match =
      matchDestination(rawSearchText, tier1Tokens)
        ?: if (locationHeader.isNullOrBlank()) null else matchDestination(fullText, tier1Tokens)
    if (tier1Match != null) {
      val pts = scaleAndClamp(config.bonuses.tier1, weights)
      return LocationEvaluationResult(
        points = pts,
        workMode = workMode,
        tier = LocationTier.TIER_1_POSITIVE,
        status = "PASS",
        reason = "Tier 1 destination '$tier1Match' (+$pts pts)",
        matchedDestination = tier1Match,
        matchedState = matchedCatalogCity?.stateCode,
      )
    }

    // Step 4: Tier 2 destinations (Major positive hubs & Bay Area / LA corridors)
    val tier2Match =
      matchDestination(rawSearchText, config.tiers.tier2)
        ?: if (locationHeader.isNullOrBlank()) null else matchDestination(fullText, config.tiers.tier2)
    if (tier2Match != null) {
      val pts = scaleAndClamp(config.bonuses.tier2, weights)
      return LocationEvaluationResult(
        points = pts,
        workMode = workMode,
        tier = LocationTier.TIER_2_POSITIVE_MAJOR,
        status = "POSITIVE_MAJOR",
        reason = "Tier 2 hub '$tier2Match' (+$pts pts)",
        matchedDestination = tier2Match,
        matchedState = matchedCatalogCity?.stateCode,
      )
    }

    // Step 5: Tier 3 destinations (Moderate positive progressive/major metros)
    val tier3Match =
      matchDestination(rawSearchText, config.tiers.tier3)
        ?: if (locationHeader.isNullOrBlank()) null else matchDestination(fullText, config.tiers.tier3)
    if (tier3Match != null) {
      val pts = scaleAndClamp(config.bonuses.tier3, weights)
      return LocationEvaluationResult(
        points = pts,
        workMode = workMode,
        tier = LocationTier.TIER_3_POSITIVE_MODERATE,
        status = "POSITIVE_MODERATE",
        reason = "Tier 3 metro '$tier3Match' (+$pts pts)",
        matchedDestination = tier3Match,
        matchedState = matchedCatalogCity?.stateCode,
      )
    }

    // Step 6: Evaluate conservative state penalty (shielded by progressive islands) & small-city high-CoL penalty
    val islandMatch =
      matchDestination(rawSearchText, config.regions.progressiveIslands)
        ?: if (locationHeader.isNullOrBlank()) {
          null
        } else {
          matchDestination(
            fullText,
            config.regions.progressiveIslands,
          )
        }
    val detectedState =
      detectStateCode(rawSearchText, matchedCatalogCity)
        ?: if (locationHeader.isNullOrBlank()) null else detectStateCode(fullText, matchedCatalogCity)

    var rawPenalty = 0
    val reasons = mutableListOf<String>()

    if (islandMatch == null && detectedState != null) {
      when {
        config.regions.strongConservativeStates.any { it.equals(detectedState, ignoreCase = true) } -> {
          rawPenalty += config.penalties.strongConservative
          reasons.add("strong conservative state $detectedState (${config.penalties.strongConservative} pts)")
        }

        config.regions.moderateConservativeStates.any { it.equals(detectedState, ignoreCase = true) } -> {
          rawPenalty += config.penalties.moderateConservative
          reasons.add(
            "moderate conservative state $detectedState (${config.penalties.moderateConservative} pts)",
          )
        }
      }
    } else if (islandMatch != null) {
      reasons.add("progressive island '$islandMatch' shields state penalty")
    }

    // Step 7: Pittsburgh baseline check (standalone small city <= PGH size AND CoL > PGH)
    if (matchedCatalogCity != null &&
      matchedCatalogCity.metroHub == null &&
      matchedCatalogCity.population <= config.baseline.population &&
      matchedCatalogCity.landAreaSqMi <= config.baseline.landAreaSqMi &&
      matchedCatalogCity.colIndex > config.baseline.colIndex
    ) {
      val smallCityAdj =
        when (workMode) {
          WorkMode.ONSITE_FULL_TIME -> config.penalties.smallCityHighCol
          WorkMode.HYBRID -> (config.penalties.smallCityHighCol * config.hybridPenaltyFactor).roundToInt()
          WorkMode.REMOTE_FULL, WorkMode.UNSPECIFIED -> 0
        }
      if (smallCityAdj < 0) {
        rawPenalty += smallCityAdj
        reasons.add(
          "small high-CoL city '${matchedCatalogCity.canonicalName}' (${workMode.name.lowercase()}, $smallCityAdj pts)",
        )
      }
    }

    if (rawPenalty < 0) {
      val clamped = scaleAndClamp(rawPenalty, weights)
      val cap = config.maxPenalty.coerceIn(0, LocationScoringConfig.MAX_PENALTY_CAP)
      val status = if (clamped < 0) "PENALTY" else "NEUTRAL"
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
        rawSearchText.isNotBlank() && locationHeader != null -> "Location '$locationHeader' (neutral 0 pts)"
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

  private fun scaleAndClamp(
    rawPoints: Int,
    weights: ScoringWeights,
  ): Int {
    val scaled = (rawPoints * weights.multipliers.location).roundToInt()
    val maxPenalty = weights.location.maxPenalty.coerceIn(0, LocationScoringConfig.MAX_PENALTY_CAP)
    return if (scaled < 0) maxOf(scaled, -maxPenalty) else scaled
  }

  private fun matchCityMetadata(text: String): CityMetadata? {
    if (text.isBlank()) return null
    val candidates =
      US_CITY_CATALOG
        .flatMap { city ->
          (listOf(city.canonicalName) + city.aliases).map { alias -> alias to city }
        }.sortedByDescending { it.first.length }

    for ((alias, city) in candidates) {
      if (matchesToken(text, alias)) return city
    }
    return null
  }

  private fun matchDestination(
    text: String,
    tokens: List<String>,
  ): String? {
    if (text.isBlank() || tokens.isEmpty()) return null
    val sorted =
      tokens
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals("remote", ignoreCase = true) }
        .distinctBy { it.lowercase() }
        .sortedByDescending { it.length }
        .toList()

    for (token in sorted) {
      if (matchesToken(text, token)) return token.lowercase()
    }
    return null
  }

  private fun matchesToken(
    text: String,
    token: String,
  ): Boolean {
    val normalized = token.trim().lowercase()
    // Disambiguate Los Angeles shorthand "la" from Louisiana state suffix (", LA")
    if (normalized == "la") {
      val explicitLaPhrase =
        Regex("""\b(los angeles|l\.a\.|greater la|la metro|la,\s*ca)\b""", RegexOption.IGNORE_CASE)
      if (explicitLaPhrase.containsMatchIn(text)) return true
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
    text: String,
    matchedCity: CityMetadata?,
  ): String? {
    if (matchedCity != null) return matchedCity.stateCode
    if (text.isBlank()) return null

    // Check uppercase 2-letter state codes (e.g., "Dallas, TX" or standalone header "NC")
    val upperCode =
      HEADER_UPPER_STATE_REGEX
        .findAll(text)
        .map { it.groupValues[1] }
        .firstOrNull { it != "US" && it != "UK" }
    if (upperCode != null) return upperCode

    // Check full state names with word boundaries (case-insensitive)
    for ((stateName, code) in STATE_NAMES_TO_CODES) {
      val regex = Regex("""\b${Regex.escape(stateName)}\b""", RegexOption.IGNORE_CASE)
      if (regex.containsMatchIn(text)) return code
    }
    return null
  }
}