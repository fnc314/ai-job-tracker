package dev.fnc314.aijobtracker.backend.skills.search.core

import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.UrlSanitizer

/**
 * Shared HTML cleanup, entity decoding, URL normalization, and round-robin interleaving utilities
 * used across portal search adapters.
 */
public object HtmlTextUtils {
  private const val DECIMAL_RADIX: Int = 10
  private const val HEX_RADIX: Int = 16

  private val namedEntities: Map<String, String> =
    mapOf(
      "amp" to "&",
      "lt" to "<",
      "gt" to ">",
      "quot" to "\"",
      "apos" to "'",
      "nbsp" to " ",
      "ndash" to "-",
      "mdash" to "-",
      "rsquo" to "'",
      "lsquo" to "'",
      "rdquo" to "\"",
      "ldquo" to "\"",
      "bull" to "*",
    )

  private val entityRegex = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
  private val blockBreakRegex = Regex("(?i)<\\s*(br|/?p|/?div|/?li|/?tr|/?h[1-6])\\b[^>]*>")
  private val tagRegex = Regex("<[^>]+>")
  private val multiSpaceRegex = Regex("[ \\t]+")
  private val multiNewlineRegex = Regex("\\n{3,}")

  /**
   * Decodes common named (`&amp;`, `&nbsp;`, etc.), decimal (`&#39;`), and hexadecimal
   * (`&#x27;`) HTML character entities into plain Unicode text.
   *
   * @param input Raw text potentially containing HTML entities.
   * @return Text with recognized entities decoded.
   */
  public fun decodeHtmlEntities(input: String): String {
    if (input.isEmpty()) {
      return ""
    }
    return entityRegex.replace(input) { match ->
      val token = match.groupValues[1]
      when {
        token.startsWith("#x", ignoreCase = true) -> {
          token.substring(2).toIntOrNull(HEX_RADIX)?.let { code -> String(Character.toChars(code)) } ?: match.value
        }

        token.startsWith("#") -> {
          token.substring(1).toIntOrNull(DECIMAL_RADIX)?.let { code -> String(Character.toChars(code)) } ?: match.value
        }

        else -> {
          namedEntities[token.lowercase()] ?: match.value
        }
      }
    }
  }

  /**
   * Converts HTML fragments into readable plain text by turning block tags into newlines,
   * stripping remaining markup tags, decoding entities, and collapsing excess whitespace.
   *
   * @param input Raw HTML string.
   * @return Clean plain-text description string.
   */
  public fun stripHtmlTags(input: String): String {
    if (input.isBlank()) {
      return ""
    }
    val withBreaks = blockBreakRegex.replace(input, "\n")
    val withoutTags = tagRegex.replace(withBreaks, " ")
    val decoded = decodeHtmlEntities(withoutTags)
    val collapsedLines = decoded
      .lineSequence()
      .map { line -> multiSpaceRegex.replace(line, " ").trim() }
      .joinToString(separator = "\n")
    return multiNewlineRegex.replace(collapsedLines, "\n\n").trim()
  }

  /**
   * Normalizes a portal URL using [UrlSanitizer.cleanUrl] while safeguarding null/blank values.
   *
   * @param rawUrl Source posting URL.
   * @return Query-cleaned URL string, or empty string when blank.
   */
  public fun normalizeUrl(rawUrl: String): String = UrlSanitizer.cleanUrl(rawUrl).orEmpty()

  /**
   * Interleaves result lists across multiple targets in fair round-robin order while deduplicating
   * on normalized URL / source URL / posting ID and capping at [limit].
   *
   * @param groups Per-target ordered lists of [ScrapedPostingRecord].
   * @param limit Maximum number of merged results to return.
   * @return Interleaved, deduplicated list capped at [limit].
   */
  public fun interleaveResults(groups: List<List<ScrapedPostingRecord>>, limit: Int): List<ScrapedPostingRecord> {
    if (limit <= 0 || groups.isEmpty()) {
      return emptyList()
    }
    val maxDepth = groups.maxOfOrNull { it.size } ?: 0
    if (maxDepth == 0) {
      return emptyList()
    }

    val merged = ArrayList<ScrapedPostingRecord>(minOf(limit, groups.sumOf { it.size }))
    val seenKeys = LinkedHashSet<String>()

    for (index in 0 until maxDepth) {
      for (group in groups) {
        if (index >= group.size) {
          continue
        }
        val candidate = group[index]
        val dedupKey = resolveResultKey(candidate)
        if (seenKeys.add(dedupKey)) {
          merged.add(candidate)
          if (merged.size >= limit) {
            return merged
          }
        }
      }
    }
    return merged
  }

  private fun resolveResultKey(posting: ScrapedPostingRecord): String = posting.links.normalized.ifBlank {
    posting.links.canonicalApply.ifBlank {
      posting.links.source.ifBlank { "${posting.source.portal}:${posting.id}" }
    }
  }
}
