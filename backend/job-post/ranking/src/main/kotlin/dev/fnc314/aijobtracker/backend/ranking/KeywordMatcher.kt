package dev.fnc314.aijobtracker.backend.ranking

import java.util.concurrent.ConcurrentHashMap

/**
 * Word-boundary-safe keyword matcher used by [RankScorer] to avoid substring false positives
 * such as `"cto"` matching `"detector"`/`"factors"` or `"ios"` matching `"scenarios"`.
 */
internal object KeywordMatcher {
  private const val PLURAL_ELIGIBLE_MIN_LENGTH: Int = 6
  private val compiledPatterns = ConcurrentHashMap<String, Regex>()
  private val compiledDimensionPatterns = ConcurrentHashMap<String, Regex>()

  /**
   * Returns `true` when [keyword] appears in [text] bounded by non-alphanumeric characters
   * on every alphanumeric edge (case-insensitive).
   */
  internal fun containsKeyword(text: String, keyword: String): Boolean {
    if (text.isBlank() || keyword.isBlank()) {
      return false
    }
    val normalized = keyword.trim().lowercase()
    if (normalized.isEmpty()) {
      return false
    }
    val regex = compiledPatterns.computeIfAbsent(normalized, ::buildBoundaryRegex)
    return regex.containsMatchIn(text)
  }

  /**
   * Returns `true` when any keyword in [keywords] matches [text] with word boundaries.
   */
  internal fun containsAny(text: String, keywords: Collection<String>): Boolean =
    keywords.any { containsKeyword(text, it) }

  /**
   * Counts how many distinct entries in [keywords] match [text] with word boundaries.
   * For multi-character dimension keywords (`>= 6` chars ending in a letter other than `s`),
   * also accepts the simple plural `-s` form (e.g., `"platform"` matches `"platforms"`).
   */
  internal fun countDimensionMatches(text: String, keywords: Collection<String>): Int {
    if (text.isBlank() || keywords.isEmpty()) {
      return 0
    }
    return keywords.count { keyword ->
      val normalized = keyword.trim().lowercase()
      normalized.isNotEmpty() &&
        compiledDimensionPatterns
          .computeIfAbsent(normalized, ::buildDimensionBoundaryRegex)
          .containsMatchIn(text)
    }
  }

  private fun buildBoundaryRegex(normalizedKeyword: String): Regex {
    val escaped = Regex.escape(normalizedKeyword)
    val prefix = if (normalizedKeyword.first().isLetterOrDigit()) {
      "(?<![A-Za-z0-9])"
    } else {
      ""
    }
    val suffix = if (normalizedKeyword.last().isLetterOrDigit()) {
      "(?![A-Za-z0-9])"
    } else {
      ""
    }
    return Regex("$prefix$escaped$suffix", RegexOption.IGNORE_CASE)
  }

  private fun buildDimensionBoundaryRegex(normalizedKeyword: String): Regex {
    val escaped = Regex.escape(normalizedKeyword)
    val prefix = if (normalizedKeyword.first().isLetterOrDigit()) {
      "(?<![A-Za-z0-9])"
    } else {
      ""
    }
    val allowPlural = normalizedKeyword.length >= PLURAL_ELIGIBLE_MIN_LENGTH &&
      normalizedKeyword.last().isLetter() &&
      normalizedKeyword.last() != 's'
    val plural = if (allowPlural) {
      "s?"
    } else {
      ""
    }
    val suffix = if (normalizedKeyword.last().isLetterOrDigit()) {
      "(?![A-Za-z0-9])"
    } else {
      ""
    }
    return Regex("$prefix$escaped$plural$suffix", RegexOption.IGNORE_CASE)
  }
}
