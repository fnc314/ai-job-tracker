package dev.fnc314.aijobtracker.records.parser

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Result of a keyword-based job ranking evaluation.
 *
 * Mirrors the Python `rank.py` output structure.
 *
 * @property overall The overall calculated match score (0-100).
 * @property verdict The qualitative fit assessment verdict (e.g. STRONG_FIT, GOOD_FIT, etc.).
 * @property technical The technical dimension match score (0-100).
 * @property experience The experience dimension match score (0-100).
 * @property behavioral The behavioral and leadership dimension match score (0-100).
 * @property career The career goals and domain alignment match score (0-100).
 * @property dealBreakers List of identified disqualifiers or target mismatches.
 * @property strengths List of identified candidate strengths relevant to the posting.
 * @property gaps List of identified candidate skill or experience gaps.
 * @property company The normalized company name.
 * @property role The target job role title.
 */
@Serializable
public data class RankResult(
  /** The overall calculated match score (0-100). */
  public val overall: Int,
  /** The qualitative fit assessment verdict (e.g. STRONG_FIT, GOOD_FIT, etc.). */
  public val verdict: String,
  /** The technical dimension match score (0-100). */
  public val technical: Int,
  /** The experience dimension match score (0-100). */
  public val experience: Int,
  /** The behavioral and leadership dimension match score (0-100). */
  public val behavioral: Int,
  /** The career goals and domain alignment match score (0-100). */
  public val career: Int,
  /** List of identified disqualifiers or target mismatches. */
  @SerialName("deal_breakers")
  public val dealBreakers: List<String>,
  /** List of identified candidate strengths relevant to the posting. */
  public val strengths: List<String>,
  /** List of identified candidate skill or experience gaps. */
  public val gaps: List<String>,
  /** The normalized company name. */
  public val company: String,
  /** The target job role title. */
  public val role: String,
)

/**
 * Simple container for extracted job info.
 *
 * @property company The normalized target company name.
 * @property role The target job title or role.
 */
public data class JobInfo(
  /** The normalized target company name. */
  public val company: String,
  /** The target job title or role. */
  public val role: String,
)

/**
 * Keyword-based job fit scorer mirroring Python `rank.py`.
 *
 * Uses keyword matching across four weighted dimensions: technical, experience,
 * behavioral, and career. The unified scorer in `backend/job-post-ranking`
 * extends this with role-level detection, sector alignment, location scoring,
 * calibration rules, and deal-breaker penalties.
 */
public object RankScorer {
  private const val MAX_SCORE_PERCENT = 100
  // === Scoring Weights & Constants ===

  private const val WEIGHT_TECHNICAL: Double = 0.30
  private const val WEIGHT_EXPERIENCE: Double = 0.25
  private const val WEIGHT_BEHAVIORAL: Double = 0.15
  private const val WEIGHT_CAREER: Double = 0.30
  private const val KEYWORD_SATURATION_RATIO: Double = 0.3
  private const val HEADER_SCAN_LINE_LIMIT: Int = 10
  private const val WEAK_TECH_PENALTY_PER_MATCH: Int = 10
  private const val VERDICT_STRONG_FIT: Int = 85
  private const val VERDICT_GOOD_FIT: Int = 70
  private const val VERDICT_MODERATE_FIT: Int = 55
  private const val VERDICT_WEAK_FIT: Int = 40
  private const val DIMENSION_STRENGTH_THRESHOLD: Int = 60

  private val WEIGHTS: Map<String, Double> =
    mapOf(
      "technical" to WEIGHT_TECHNICAL,
      "experience" to WEIGHT_EXPERIENCE,
      "behavioral" to WEIGHT_BEHAVIORAL,
      "career" to WEIGHT_CAREER,
    )

  // === Keyword Lists ===

  /**
   * Primary technical keywords with highest scoring affinity for mobile architecture and Kotlin roles.
   */
  public val STRONG_TECH_KEYWORDS: List<String> =
    listOf(
      "kotlin",
      "android",
      "jetpack compose",
      "kmp",
      "kotlin multiplatform",
      "gradle",
      "mobile architecture",
      "mobile architect",
      "devex",
      "technical leadership",
      "staff",
      "principal",
      "tech lead",
      "mobile payments",
      "fido",
      "mfa",
      "samsung knox",
      "ci/cd",
      "jenkins",
      "github actions",
      "fastlane",
      "clean architecture",
      "mvi",
      "coroutines",
      "flow",
    )

  /**
   * Secondary technical keywords providing moderate positive scoring weight.
   */
  public val MODERATE_TECH_KEYWORDS: List<String> =
    listOf(
      "react native",
      "firebase",
      "gcp",
      "google cloud",
      "javascript",
      "typescript",
      "web development",
      "security",
      "authentication",
    )

  /**
   * Peripheral technical keywords with lower positive scoring weight.
   */
  public val WEAK_TECH_KEYWORDS: List<String> =
    listOf(
      "swift",
      "objective-c",
      "ios",
      "embedded",
      "data engineering",
      "flutter",
      "dart",
    )

  /**
   * Experience and enterprise leadership keywords representing senior and staff-level scale.
   */
  public val EXPERIENCE_KEYWORDS: List<String> =
    listOf(
      "enterprise",
      "financial services",
      "fintech",
      "finserv",
      "banking",
      "payments",
      "mobile banking",
      "large scale",
      "scale",
      "3m+",
      "10m+",
      "millions",
      "modular",
      "multi-module",
      "build optimization",
      "technical debt",
      "refactor",
      "migration",
      "mentoring",
      "mentorship",
      "team lead",
      "architect",
      "cross-functional",
      "stakeholder",
    )

  /**
   * Behavioral and culture traits representing ownership, best-practice default, and engineering discipline.
   */
  public val BEHAVIORAL_KEYWORDS: List<String> =
    listOf(
      "best practice",
      "standard",
      "process",
      "governance",
      "documentation",
      "knowledge sharing",
      "autonomous",
      "independent",
      "ownership",
      "modernization",
      "transformation",
      "redesign",
      "developer experience",
      "devex",
      "tooling",
    )

  /**
   * Career aspirations and domain targeting keywords matching the candidate profile.
   */
  public val CAREER_KEYWORDS: List<String> =
    listOf(
      "staff",
      "principal",
      "lead architect",
      "mobile architect",
      "technical strategy",
      "technical direction",
      "fintech",
      "finserv",
      "financial services",
      "banking",
      "remote",
      "pittsburgh",
      "modernization",
      "platform",
    )

  // === Deal Breakers ===

  private val DEAL_BREAKERS: Map<String, List<String>> =
    mapOf(
      "consulting" to
        listOf(
          "consulting",
          "consultant",
          "consultancy",
          "management consulting",
          "staffing agency",
          "staff augmentation",
        ),
      "hybrid_stack" to
        listOf(
          "react native",
          "flutter",
          "hybrid mobile",
          "cross-platform framework",
        ),
      "people_management" to
        listOf(
          "people manager",
          "people management",
          "direct reports",
          "vp of engineering",
          "engineering manager",
          "director of engineering",
          "head of engineering",
          "cto",
          "cfo",
        ),
    )

  // === Core Scoring Functions ===

  /**
   * Score a dimension based on keyword matches in the job text.
   * Normalizes to 0-100, capped at keyword_count * 0.3 threshold.
   */
  public fun scoreDimension(text: String, keywords: List<String>): Int {
    if (keywords.isEmpty() || text.isBlank()) {
      return 0
    }
    val textLower = text.lowercase()
    val matches = keywords.count { kw -> kw.lowercase() in textLower }
    val score = (matches / maxOf(keywords.size * KEYWORD_SATURATION_RATIO, 1.0)).coerceAtMost(1.0)
    return (score * MAX_SCORE_PERCENT).toInt()
  }

  /**
   * Check for deal-breaker patterns in the job text.
   * Returns a list of deal-breaker category names found.
   */
  public fun checkDealBreakers(text: String): List<String> {
    val textLower = text.lowercase()
    val found = mutableListOf<String>()
    for ((category, patterns) in DEAL_BREAKERS) {
      for (pattern in patterns) {
        if (pattern.lowercase() in textLower) {
          found.add(category)
          break
        }
      }
    }
    return found
  }

  /**
   * Try to extract company and role from job text.
   * Looks for "Role at Company" or "Company - Role" patterns in the first 10 lines.
   */
  public fun extractJobInfo(text: String): JobInfo {
    val lines =
      text.trim().split("\n")
        .take(HEADER_SCAN_LINE_LIMIT)
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    for (stripped in lines) {
      if (" at " in stripped) {
        val parts = stripped.split(" at ", limit = 2)
        return JobInfo(company = parts[1].trim(), role = parts[0].trim())
      }
      if (" - " in stripped) {
        val parts = stripped.split(" - ", limit = 2)
        return JobInfo(company = parts[0].trim(), role = parts[1].trim())
      }
    }
    return JobInfo("", "")
  }

  // === Full Evaluation ===

  /**
   * Evaluate a job description and return scoring results.
   *
   * @param text The full job description text.
   * @return A [RankResult] with overall score, verdict, dimension scores, and analysis.
   */
  public fun evaluate(text: String): RankResult {
    val technicalScore = scoreDimension(text, STRONG_TECH_KEYWORDS)
    val experienceScore = scoreDimension(text, EXPERIENCE_KEYWORDS)
    val behavioralScore = scoreDimension(text, BEHAVIORAL_KEYWORDS)
    val careerScore = scoreDimension(text, CAREER_KEYWORDS)

    val weakMatches = WEAK_TECH_KEYWORDS.filter { kw -> kw.lowercase() in text.lowercase() }
    val adjustedTechnical = maxOf(0, technicalScore - weakMatches.size * WEAK_TECH_PENALTY_PER_MATCH)

    val overall =
      (
        adjustedTechnical * WEIGHTS["technical"]!! +
          experienceScore * WEIGHTS["experience"]!! +
          behavioralScore * WEIGHTS["behavioral"]!! +
          careerScore * WEIGHTS["career"]!!
        ).toInt()

    val dealBreakers = checkDealBreakers(text)
    val jobInfo = extractJobInfo(text)
    val (strengths, gaps) =
      collectStrengthsAndGaps(
        adjustedTechnical = adjustedTechnical,
        experienceScore = experienceScore,
        behavioralScore = behavioralScore,
        careerScore = careerScore,
        weakMatches = weakMatches,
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
    )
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
    experienceScore: Int,
    behavioralScore: Int,
    careerScore: Int,
    weakMatches: List<String>,
    dealBreakers: List<String>,
  ): Pair<List<String>, List<String>> {
    val strengths = mutableListOf<String>()
    val gaps = mutableListOf<String>()

    if (adjustedTechnical >= DIMENSION_STRENGTH_THRESHOLD) {
      strengths.add("Strong technical alignment with Android/Kotlin expertise")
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
   * Format results as a markdown summary.
   */
  public fun formatMarkdown(result: RankResult, trackerRecord: Map<String, Any>?): String {
    val lines = mutableListOf<String>()
    lines.add("## Job Fit Evaluation")
    lines.add("")

    if (result.company.isNotBlank() && result.role.isNotBlank()) {
      lines.add("**${result.company} — ${result.role}**")
      lines.add("")
    }

    lines.add("**Overall Score:** ${result.overall}/100 — ${result.verdict}")
    lines.add("")

    lines.add("### Dimension Scores")
    lines.add("")
    lines.add("- **Technical (30%):** ${result.technical}")
    lines.add("- **Experience (25%):** ${result.experience}")
    lines.add("- **Behavioral (15%):** ${result.behavioral}")
    lines.add("- **Career (30%):** ${result.career}")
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
    val json =
      Json {
        prettyPrint = true
        encodeDefaults = true
      }
    return json.encodeToString(result)
  }
}
