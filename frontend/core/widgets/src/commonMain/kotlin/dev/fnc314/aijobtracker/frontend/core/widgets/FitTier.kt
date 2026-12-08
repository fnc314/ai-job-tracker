package dev.fnc314.aijobtracker.frontend.core.widgets

private const val MINIMUM_FIT_SCORE = 0
private const val MAXIMUM_FIT_SCORE = 100
private const val PRIMARY_FIT_THRESHOLD = 85
private const val SECONDARY_FIT_THRESHOLD = 70
private const val TERTIARY_FIT_THRESHOLD = 55

/**
 * Semantic fit-score tier shared by scrape cards, result screens, and inline history summaries.
 */
public enum class FitTier {
  /** Strong match for scores from 85 through 100. */
  Primary,

  /** Good match for scores from 70 through 84. */
  Secondary,

  /** Potential match for scores from 55 through 69. */
  Tertiary,

  /** Low match for scores from 0 through 54. */
  Error,

  ;

  /** Converts a numeric fit score to its semantic display tier. */
  public companion object {
    /**
     * Resolves the tier for a score, clamping values outside the expected 0–100 range.
     *
     * @param score Candidate-to-role fit score.
     * @return The matching semantic fit tier.
     */
    public fun fromScore(score: Int): FitTier {
      val normalizedScore = score.coerceIn(MINIMUM_FIT_SCORE, MAXIMUM_FIT_SCORE)
      return when {
        normalizedScore >= PRIMARY_FIT_THRESHOLD -> Primary
        normalizedScore >= SECONDARY_FIT_THRESHOLD -> Secondary
        normalizedScore >= TERTIARY_FIT_THRESHOLD -> Tertiary
        else -> Error
      }
    }
  }
}
