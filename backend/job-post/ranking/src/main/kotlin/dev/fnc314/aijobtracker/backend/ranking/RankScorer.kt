package dev.fnc314.aijobtracker.backend.ranking

import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * Unified deterministic job fit scorer.
 *
 * Combines word-boundary keyword dimension scoring with role-level detection,
 * sector alignment, location scoring, calibration rules, and deal-breaker penalties.
 * Absorbs all rules from the former FitEvaluator.
 *
 * Scoring pipeline:
 * 1. Keyword dimension scoring (Technical/Experience/Behavioral/Career)
 * 2. Role-level detection bonuses
 * 3. Sector alignment bonuses
 * 4. Location scoring bonuses
 * 5. Calibration caps and overrides
 * 6. Deal-breaker penalties
 * 7. Verdict band assignment
 */
public object RankScorer {
  private const val MAX_SCORE_PERCENT: Int = 100
  private const val PERCENT_MULTIPLIER: Int = 100

  private const val KEYWORD_SATURATION_RATIO: Double = 0.3
  private const val MODERATE_TECH_WEIGHT: Double = 0.15
  private const val CORE_ANDROID_KOTLIN_BONUS: Int = 10
  private const val ROLE_BONUS_PRINCIPAL_ANDROID: Int = 15
  private const val ROLE_BONUS_SENIOR_ANDROID: Int = 10
  private const val ROLE_BONUS_MOBILE: Int = 5
  private const val SECTOR_FINSERV_BONUS: Int = 5
  private const val CALIBRATION_LOW_CONVERSION_CAP: Int = 75
  private const val WEAK_TECH_PENALTY_PER_MATCH: Int = 10
  private const val VERDICT_STRONG_FIT: Int = 85
  private const val VERDICT_GOOD_FIT: Int = 70
  private const val VERDICT_MODERATE_FIT: Int = 55
  private const val VERDICT_WEAK_FIT: Int = 40
  private const val DIMENSION_STRENGTH_THRESHOLD: Int = 60

  // === Keyword Lists ===

  /**
   * Primary technical keywords with highest scoring affinity for mobile architecture and Kotlin roles.
   */
  public val STRONG_TECH_KEYWORDS: List<String> = listOf(
    "kotlin", "android", "jetpack compose", "kmp", "kotlin multiplatform",
    "gradle", "mobile architecture", "mobile architect", "devex",
    "technical leadership", "staff", "principal", "tech lead",
    "mobile payments", "fido", "mfa", "samsung knox",
    "ci/cd", "jenkins", "github actions", "fastlane",
    "clean architecture", "mvi", "coroutines", "flow",
  )

  /**
   * Secondary technical keywords providing moderate positive scoring weight.
   */
  public val MODERATE_TECH_KEYWORDS: List<String> = listOf(
    "react native", "firebase", "gcp", "google cloud",
    "javascript", "typescript", "web development",
    "security", "authentication",
  )

  /**
   * Peripheral technical keywords penalized when the role is focused away from native Android.
   */
  public val WEAK_TECH_KEYWORDS: List<String> = listOf(
    "swift",
    "objective-c",
    "ios",
    "embedded systems",
    "firmware",
    "data engineering",
    "flutter",
    "dart",
  )

  /**
   * Experience and enterprise leadership keywords representing senior and staff-level scale.
   */
  public val EXPERIENCE_KEYWORDS: List<String> = listOf(
    "enterprise", "financial services", "fintech", "finserv",
    "banking", "payments", "mobile banking",
    "large scale", "scale", "3m+", "10m+", "millions",
    "modular", "multi-module", "build optimization",
    "technical debt", "refactor", "migration",
    "mentoring", "mentorship", "team lead", "architect",
    "cross-functional", "stakeholder",
  )

  /**
   * Behavioral and culture traits representing ownership, best-practice default, and engineering discipline.
   */
  public val BEHAVIORAL_KEYWORDS: List<String> = listOf(
    "best practice", "standard", "process", "governance",
    "documentation", "knowledge sharing",
    "autonomous", "independent", "ownership",
    "modernization", "transformation", "redesign",
    "developer experience", "devex", "tooling",
  )

  /**
   * Career aspirations and domain targeting keywords matching the candidate profile.
   */
  public val CAREER_KEYWORDS: List<String> = listOf(
    "staff", "principal", "lead architect", "mobile architect",
    "technical strategy", "technical direction",
    "fintech", "finserv", "financial services", "banking",
    "remote", "pittsburgh",
    "modernization", "platform",
  )

  // === Sector Keywords ===

  private val FINSERV_COMPANY_KEYWORDS: List<String> = listOf(
    "bank", "banking", "capital one", "pnc", "financial", "fintech", "finserv",
    "chase", "coinbase", "robinhood", "stripe", "block", "square", "chime",
    "plaid", "sofi", "paypal", "venmo", "brex", "ramp", "affirm", "klarna",
    "jpmorgan", "goldman", "wells fargo", "fidelity", "schwab", "vanguard",
    "visa", "mastercard", "american express", "amex",
  )

  private val FINSERV_DESCRIPTION_KEYWORDS: List<String> = listOf(
    "financial services", "fintech", "finserv", "banking", "mobile banking",
    "mobile payments", "payment processing", "payment platform", "payments platform",
    "digital banking", "neobank", "credit card", "brokerage", "wealth management",
    "lending", "capital one", "pnc", "coinbase", "robinhood", "stripe",
  )

  // === Role Level Keywords ===

  private val PRINCIPAL_STAFF_KEYWORDS: List<String> = listOf(
    "principal",
    "staff",
    "architect",
    "lead",
    "director",
    "head",
  )

  private val SENIOR_KEYWORDS: List<String> = listOf(
    "senior",
    "sr",
    "engineer 4",
    "iv",
    "level 5",
  )

  private val LOW_CONVERSION_COMPANIES: List<String> = listOf(
    "reddit",
    "playlist",
    "instacart",
    "sentilink",
    "ulta beauty",
    "thomson reuters",
    "eight sleep",
  )

  // === Core Scoring Functions ===

  /**
   * Score a dimension based on word-boundary keyword matches in the job text.
   * Normalizes to 0-100, capped at `keywords.size * 0.3` threshold.
   */
  public fun scoreDimension(text: String, keywords: List<String>): Int {
    if (keywords.isEmpty() || text.isBlank()) {
      return 0
    }
    val matches = KeywordMatcher.countDimensionMatches(text, keywords)
    val score = (matches / maxOf(keywords.size * KEYWORD_SATURATION_RATIO, 1.0)).coerceAtMost(1.0)
    return (score * MAX_SCORE_PERCENT).toInt()
  }

  /**
   * Check for deal-breaker patterns in the job text using word-boundary and role-aware matching.
   * Returns a list of deal-breaker category names found.
   */
  public fun checkDealBreakers(text: String): List<String> = DealBreakerEvaluator.checkDealBreakers(text)

  /**
   * Try to extract company, role, and location from job text.
   * Prioritizes explicit `Title:` / `Role:` / `Company:` / `Location:` headers before
   * falling back to `"Role at Company"` or `"Company - Role"` patterns in the first 10 lines.
   */
  public fun extractJobInfo(text: String): JobInfo = JobInfoExtractor.extract(text)

  // === Role-Level Detection (from FitEvaluator) ===

  /**
   * Detect role level and return a score bonus.
   * +15 for principal/staff IC + Android, +10 for senior + Android, +5 for mobile/Android only.
   */
  public fun detectRoleLevelBonus(role: String, description: String): Int {
    if (DealBreakerEvaluator.isPeopleManagementTitle(role)) {
      return 0
    }
    val isPrincipalStaff = KeywordMatcher.containsAny(role, PRINCIPAL_STAFF_KEYWORDS)
    val isSenior = KeywordMatcher.containsAny(role, SENIOR_KEYWORDS)
    val isAndroid = KeywordMatcher.containsKeyword(role, "android") ||
      KeywordMatcher.containsKeyword(description, "android")
    val isMobile = KeywordMatcher.containsKeyword(role, "mobile") || isAndroid

    return when {
      isPrincipalStaff && isAndroid -> ROLE_BONUS_PRINCIPAL_ANDROID
      isSenior && isAndroid -> ROLE_BONUS_SENIOR_ANDROID
      isMobile -> ROLE_BONUS_MOBILE
      else -> 0
    }
  }

  // === Sector Alignment (from FitEvaluator) ===

  /**
   * Check sector alignment and return a score bonus.
   * +5 for FinTech/FinServ company brands or domain phrases (word-boundary safe, excluding
   * generic boilerplate mentions of "bank", "payment", or "financial").
   */
  public fun detectSectorBonus(company: String, description: String): Int =
    if (KeywordMatcher.containsAny(company, FINSERV_COMPANY_KEYWORDS) ||
      KeywordMatcher.containsAny(description, FINSERV_DESCRIPTION_KEYWORDS)
    ) {
      SECTOR_FINSERV_BONUS
    } else {
      0
    }

  // === Location Scoring (via multi-factor LocationScorer) ===

  /**
   * Evaluate location against [ScoringWeights.DEFAULT] using multi-factor [LocationScorer].
   *
   * Location misses never hard-veto a posting and are capped by `ScoringWeights.maxLocationPenalty`.
   * Returns a pair of (adjustment, status verdict).
   */
  public fun detectLocationBonus(location: String, role: String): Pair<Int, String> {
    val evaluated = LocationScorer.evaluate(
      locationHeader = location.takeIf { it.isNotBlank() },
      fullText = role,
      weights = ScoringWeights.DEFAULT,
    )
    return evaluated.points to evaluated.status
  }

  // === Calibration (from FitEvaluator) ===

  /**
   * Apply calibration rules to a score.
   * Override takes precedence over cap, and role-scoped rules only apply when their [CalibrationRule.rolePattern] matches.
   */
  public fun applyCalibration(
    score: Int,
    company: String,
    role: String,
  ): Int {
    val companyLower = company.lowercase()
    val roleLower = role.lowercase()

    val slug = companyLower
      .replace(Regex("(inc|llc|corp|company|ltd|the|of|and)\\b"), "")
      .replace(Regex("[^a-z0-9]+"), "-")
      .trim('-')

    val rule = CALIBRATION_RULES[slug]
    if (rule != null && (rule.rolePattern == null || rule.rolePattern in roleLower)) {
      return when {
        rule.overrideScore != null -> rule.overrideScore
        rule.maxScore != null -> minOf(score, rule.maxScore)
        else -> score
      }
    }

    if (LOW_CONVERSION_COMPANIES.any { it in companyLower }) {
      return minOf(score, CALIBRATION_LOW_CONVERSION_CAP)
    }

    return score
  }

  // === Deal-Breaker Penalties (from FitEvaluator) ===

  /**
   * Apply deal-breaker penalties based on role and description.
   * Returns the total negative penalty amount (or `0`).
   */
  public fun calculateDealBreakerPenalties(role: String, description: String): Int =
    DealBreakerEvaluator.calculatePenalties(role, description)

  // === Full Evaluation ===

  /**
   * Evaluate a job description and return scoring results.
   *
   * @param text The full job description text.
   * @param weights Dynamic scoring weights configuration.
   * @return A [RankResult] with overall score, verdict, dimension scores, and analysis.
   */
  public fun evaluate(text: String, weights: ScoringWeights = ScoringWeights.DEFAULT): RankResult {
    weights.validate()

    val jobInfo = extractJobInfo(text)
    val technicalScore = computeTechnicalScore(text)
    val experienceScore = scoreDimension(text, EXPERIENCE_KEYWORDS)
    val behavioralScore = scoreDimension(text, BEHAVIORAL_KEYWORDS)
    val careerScore = scoreDimension(text, CAREER_KEYWORDS)

    val weakMatches = DealBreakerEvaluator.detectWeakTechFamilies(jobInfo.role, text)
    val adjustedTechnical = maxOf(0, technicalScore - weakMatches.size * WEAK_TECH_PENALTY_PER_MATCH)

    var overall = (
      adjustedTechnical * weights.dimensions.technical +
        experienceScore * weights.dimensions.experience +
        behavioralScore * weights.dimensions.behavioral +
        careerScore * weights.dimensions.career
      ).toInt()

    overall += (detectRoleLevelBonus(jobInfo.role, text) * weights.multipliers.roleLevel).toInt()
    overall += (detectSectorBonus(jobInfo.company, text) * weights.multipliers.sector).toInt()

    val locationEval = LocationScorer.evaluate(
      locationHeader = jobInfo.location.takeIf { it.isNotBlank() },
      fullText = text,
      weights = weights,
    )
    overall += locationEval.points
    overall = applyCalibration(overall, jobInfo.company, jobInfo.role)

    val dealBreakers = DealBreakerEvaluator.checkDealBreakers(text, jobInfo.role)
    overall = (overall + calculateDealBreakerPenalties(jobInfo.role, text)).coerceIn(0, MAX_SCORE_PERCENT)

    val (strengths, gaps) = collectStrengthsAndGaps(
      adjustedTechnical = adjustedTechnical,
      hasAndroidOrKotlin = DealBreakerEvaluator.isAndroidOrKotlinMentioned(jobInfo.role, text),
      experienceScore = experienceScore,
      behavioralScore = behavioralScore,
      careerScore = careerScore,
      weakMatches = weakMatches,
      locationEval = locationEval,
      jobInfo = jobInfo,
      dealBreakers = dealBreakers,
    )

    return RankResult(
      overall = overall,
      verdict = resolveVerdict(overall),
      technical = adjustedTechnical,
      experience = experienceScore,
      behavioral = behavioralScore,
      career = careerScore,
      dealBreakers = dealBreakers,
      strengths = strengths,
      gaps = gaps,
      company = jobInfo.company,
      role = jobInfo.role,
      locationVerdict = locationEval.status,
      location = locationEval,
    )
  }

  private fun computeTechnicalScore(text: String): Int {
    val strongTechnical = scoreDimension(text, STRONG_TECH_KEYWORDS)
    val moderateTechnical = scoreDimension(text, MODERATE_TECH_KEYWORDS)
    val coreAndroidBonus = if (
      KeywordMatcher.containsKeyword(text, "android") && KeywordMatcher.containsKeyword(text, "kotlin")
    ) {
      CORE_ANDROID_KOTLIN_BONUS
    } else {
      0
    }
    return (
      strongTechnical +
        (moderateTechnical * MODERATE_TECH_WEIGHT).toInt() +
        coreAndroidBonus
      ).coerceAtMost(MAX_SCORE_PERCENT)
  }

  private fun resolveVerdict(overall: Int): String = when {
    overall >= VERDICT_STRONG_FIT -> "Strong Fit"
    overall >= VERDICT_GOOD_FIT -> "Good Fit"
    overall >= VERDICT_MODERATE_FIT -> "Moderate Fit"
    overall >= VERDICT_WEAK_FIT -> "Weak Fit"
    else -> "Poor Fit"
  }

  private fun collectStrengthsAndGaps(
    adjustedTechnical: Int,
    hasAndroidOrKotlin: Boolean,
    experienceScore: Int,
    behavioralScore: Int,
    careerScore: Int,
    weakMatches: List<String>,
    locationEval: LocationEvaluationResult,
    jobInfo: JobInfo,
    dealBreakers: List<String>,
  ): Pair<List<String>, List<String>> {
    val strengths = mutableListOf<String>()
    val gaps = mutableListOf<String>()

    if (adjustedTechnical >= DIMENSION_STRENGTH_THRESHOLD) {
      strengths.add("Strong technical alignment with Android/Kotlin expertise")
    } else if (hasAndroidOrKotlin) {
      gaps.add("Android/Kotlin role, but limited broader architectural/tooling keyword depth")
    } else {
      gaps.add("Limited technical keyword match — may not be Android-focused")
    }

    if (experienceScore >= DIMENSION_STRENGTH_THRESHOLD) {
      strengths.add("Experience requirements align with enterprise/mobile background")
    } else {
      gaps.add("Experience requirements may not match enterprise/mobile focus")
    }

    if (behavioralScore >= DIMENSION_STRENGTH_THRESHOLD) {
      strengths.add("Cultural fit — aligns with process-driven, autonomous work style")
    } else {
      gaps.add("Behavioral fit unclear — may not emphasize autonomy or process improvement")
    }

    if (careerScore >= DIMENSION_STRENGTH_THRESHOLD) {
      strengths.add("Career alignment — matches target role level and sector")
    } else {
      gaps.add("Career alignment weak — role level or sector may not match targets")
    }

    if (weakMatches.isNotEmpty()) {
      gaps.add("Weak-match technologies detected: ${weakMatches.joinToString(", ")}")
    }

    if (locationEval.points < 0) {
      val locTarget = jobInfo.location.ifBlank {
        locationEval.matchedDestination ?: locationEval.matchedState
          ?: "unspecified"
      }
      gaps.add("${locationEval.reason} (overridable via --ignore-location): $locTarget")
    }

    for (db in dealBreakers) {
      when (db) {
        "consulting" -> gaps.add("DEAL-BREAKER: appears to be a consulting role")
        "hybrid_stack" -> gaps.add("DEAL-BREAKER: primary focus on hybrid mobile stack (React Native/Flutter)")
        "people_management" -> gaps.add("DEAL-BREAKER: appears to be a people management role")
      }
    }

    return strengths to gaps
  }

  // === Output Formatting ===

  /**
   * Format results as a markdown summary using active [weights] for dimension labels.
   */
  public fun formatMarkdown(
    result: RankResult,
    trackerRecord: Map<String, Any>?,
    weights: ScoringWeights = ScoringWeights.DEFAULT,
  ): String {
    val lines = mutableListOf<String>()
    lines.add("## Job Fit Evaluation")
    lines.add("")

    if (result.company.isNotBlank() && result.role.isNotBlank()) {
      lines.add("**${result.company} — ${result.role}**")
      lines.add("")
    }

    lines.add("**Overall Score:** ${result.overall}/100 — ${result.verdict}")
    lines.add("")

    val techPct = (weights.dimensions.technical * PERCENT_MULTIPLIER).roundToInt()
    val expPct = (weights.dimensions.experience * PERCENT_MULTIPLIER).roundToInt()
    val behavPct = (weights.dimensions.behavioral * PERCENT_MULTIPLIER).roundToInt()
    val careerPct = (weights.dimensions.career * PERCENT_MULTIPLIER).roundToInt()

    lines.add("### Dimension Scores")
    lines.add("")
    lines.add("- **Technical ($techPct%):** ${result.technical}")
    lines.add("- **Experience ($expPct%):** ${result.experience}")
    lines.add("- **Behavioral ($behavPct%):** ${result.behavioral}")
    lines.add("- **Career ($careerPct%):** ${result.career}")
    lines.add("")

    if (result.strengths.isNotEmpty()) {
      lines.add("### Strengths")
      lines.add("")
      for (s in result.strengths) {
        lines.add("- $s")
      }
      lines.add("")
    }

    if (result.gaps.isNotEmpty()) {
      lines.add("### Gaps & Concerns")
      lines.add("")
      for (g in result.gaps) {
        lines.add("- $g")
      }
      lines.add("")
    }

    if (trackerRecord != null) {
      lines.add("### Tracker Status")
      lines.add("")
      val appId = trackerRecord["id"]?.toString() ?: "unknown"
      val appStatus = trackerRecord["status"]?.toString() ?: "unknown"
      lines.add("This job already exists in the tracker: `$appId` (Status: $appStatus)")
      lines.add("")
    }

    return lines.joinToString("\n")
  }

  /**
   * Format results as JSON.
   */
  public fun formatJson(result: RankResult, trackerRecord: Map<String, Any>?): String {
    val json = Json {
      prettyPrint = true
      encodeDefaults = true
    }
    return json.encodeToString(result)
  }
}
