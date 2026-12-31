package dev.fnc314.aijobtracker.backend.routes

private const val DIV_OPEN_TOKEN_LENGTH: Int = 4
private const val DIV_CLOSE_TOKEN_LENGTH: Int = 6

/**
 * Low-level HTML fragment extraction and entity-decoding utilities for job posting parsing.
 */
internal object PostingHtmlText {
  /** Extracts the inner HTML of the first `<div>` matching [className] while balancing nested `<div>` tags. */
  internal fun extractDivContent(html: String, className: String): String? {
    val escaped = Regex.escape(className)
    val openRe = Regex("<div[^>]*class=[\"'][^\"']*$escaped[^\"']*[\"'][^>]*>", RegexOption.IGNORE_CASE)
    val open = openRe.find(html) ?: return null
    var i = open.range.last + 1
    var depth = 1
    while (depth > 0 && i < html.length) {
      val nextOpen = html.indexOf("<div", i, ignoreCase = true)
      val nextClose = html.indexOf("</div>", i, ignoreCase = true)
      if (nextClose == -1) {
        return null
      }
      if (nextOpen != -1 && nextOpen < nextClose) {
        depth++
        i = nextOpen + DIV_OPEN_TOKEN_LENGTH
      } else {
        depth--
        i = nextClose + DIV_CLOSE_TOKEN_LENGTH
      }
    }
    return html.substring(open.range.last + 1, i - DIV_CLOSE_TOKEN_LENGTH)
  }

  /** Returns the raw contents of the HTML `<title>` element in [html], if present. */
  internal fun extractTitleTag(html: String): String? =
    Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
      .find(html)?.groupValues?.getOrNull(1)

  /** Extracts the `content` attribute of a `<meta>` tag matching [attrName] and [attrValue] in [html]. */
  internal fun extractMetaContent(
    html: String,
    attrName: String,
    attrValue: String,
  ): String? {
    val escaped = Regex.escape(attrValue)
    val forward = Regex(
      "<meta[^>]+$attrName=[\"']$escaped[\"'][^>]+content=[\"']([^\"']*)[\"'][^>]*>",
      RegexOption.IGNORE_CASE,
    )
    val reverse = Regex(
      "<meta[^>]+content=[\"']([^\"']*)[\"'][^>]+$attrName=[\"']$escaped[\"'][^>]*>",
      RegexOption.IGNORE_CASE,
    )
    return forward.find(html)?.groupValues?.getOrNull(1) ?: reverse.find(html)?.groupValues?.getOrNull(1)
  }

  /** Strips inline HTML tags, collapses whitespace, and decodes entities in [fragment]. */
  internal fun cleanInlineHtml(fragment: String): String? =
    decodeHtmlEntities(fragment.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim())
      .takeIf { it.isNotBlank() }

  /** Converts block-level HTML tags in [fragment] to line breaks, removes remaining tags, and decodes entities. */
  internal fun cleanBlockHtml(fragment: String): String = decodeHtmlEntities(
    fragment
      .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
      .replace(Regex("</(p|li|ul|ol|div|h\\d)>", RegexOption.IGNORE_CASE), "\n")
      .replace(Regex("<[^>]+>"), " ")
      .replace(Regex("[ \\t]+"), " ")
      .replace(Regex("\\n{3,}"), "\n\n")
      .trim(),
  )

  /** Decodes common named and numeric HTML entities in [input] into plain characters. */
  internal fun decodeHtmlEntities(input: String): String = input
    .replace("&amp;", "&")
    .replace("&#x27;", "'")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&quot;", "\"")
    .replace("&nbsp;", " ")
    .replace("&lt;", "<")
    .replace("&gt;", ">")

  /** Removes `<script>`, `<style>`, and all remaining markup from [html], returning collapsed plain text. */
  internal fun stripHtml(html: String): String = html
    .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
    .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
    .replace(Regex("<[^>]+>"), " ")
    .replace(Regex("\\s+"), " ")
    .trim()
}
