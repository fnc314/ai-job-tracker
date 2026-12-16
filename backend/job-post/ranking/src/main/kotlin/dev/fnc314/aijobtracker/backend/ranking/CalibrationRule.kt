package dev.fnc314.aijobtracker.backend.ranking

/**
 * Company-specific calibration rule for fit score adjustments.
 *
 * Source of truth: `.agents/skills/job-application-assistant/04-job-evaluation.md`
 *
 * @property maxScore Maximum score cap (e.g., Reddit capped at 75).
 * @property overrideScore Fixed score override (e.g., Capital One Mobile Engineer 4 → 95).
 *   Takes precedence over [maxScore] if both are set.
 * @property rolePattern Optional lowercase role substring that must match for this rule to apply.
 *   When `null`, the rule applies to all roles at the company.
 */
public data class CalibrationRule(
  /** Maximum score cap (e.g., Reddit capped at 75). */
  public val maxScore: Int? = null,
  /**
   * Fixed score override (e.g., Capital One Mobile Engineer 4 → 95).
   * Takes precedence over [maxScore] if both are set.
   */
  public val overrideScore: Int? = null,
  /** Optional lowercase role substring required for this calibration rule to match. */
  public val rolePattern: String? = null,
)

/**
 * Pre-configured calibration rules mapped by company slug.
 *
 * Update this map when new calibration data arrives from `04-job-evaluation.md`.
 */
public val CALIBRATION_RULES: Map<String, CalibrationRule> = mapOf(
  // Reddit: historically low conversion rate
  "reddit" to CalibrationRule(maxScore = 75),
  // Known low-conversion companies
  "playlist" to CalibrationRule(maxScore = 75),
  "instacart" to CalibrationRule(maxScore = 75),
  "sentilink" to CalibrationRule(maxScore = 75),
  "ulta-beauty" to CalibrationRule(maxScore = 75),
  "thomson-reuters" to CalibrationRule(maxScore = 75),
  "eight-sleep" to CalibrationRule(maxScore = 75),
  // Capital One Mobile Engineer 4: explicit high-match override scoped to Mobile Engineer 4
  "capital-one" to CalibrationRule(overrideScore = 95, rolePattern = "mobile engineer 4"),
)
