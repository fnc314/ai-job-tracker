package dev.fnc314.aijobtracker.backend.routes

private const val DIV_OPEN_TOKEN_LENGTH: Int = 4
private const val DIV_CLOSE_TOKEN_LENGTH: Int = 6

/**
 * Low-level HTML fragment extraction and entity-decoding utilities for job posting parsing.
 */
internal object PostingHtmlText {
  internal fun extractDivContent(html: String, className: String): String? {
    val escaped = Regex.escape(className)
    val openRe = Regex("<div[^>]*class=[\"'][^\"']*$escaped[^\"']*[\"'][^>]*>", RegexOption.IGNORE_CASE)
    val open = openRe.find(html) ?: return null
    var i = open.range.last + 1
    var depth = 1
    while (depth > 0 && i < html.length) {
      val nextOpen = html.indexOf("<div", i, ignoreCase = true)
      val nextClose = html.indexOf("</div>", i, ignoreCase = true)
      if (nextClose == -1) return null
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

  internal fun extractTitleTag(html: String): String? =
    Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
      .find(html)?.groupValues?.getOrNull(1)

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

  internal fun cleanInlineHtml(fragment: String): String? =
    decodeHtmlEntities(fragment.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim())
      .takeIf { it.isNotBlank() }

  internal fun cleanBlockHtml(fragment: String): String = decodeHtmlEntities(
    fragment
      .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
      .replace(Regex("</(p|li|ul|ol|div|h\\d)>", RegexOption.IGNORE_CASE), "\n")
      .replace(Regex("<[^>]+>"), " ")
      .replace(Regex("[ \\t]+"), " ")
      .replace(Regex("\\n{3,}"), "\n\n")
      .trim(),
  )

  internal fun decodeHtmlEntities(input: String): String = input
    .replace("&amp;", "&")
    .replace("&#x27;", "'")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&quot;", "\"")
    .replace("&nbsp;", " ")
    .replace("&lt;", "<")
    .replace("&gt;", ">")

  internal fun stripHtml(html: String): String = html
    .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
    .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
    .replace(Regex("<[^>]+>"), " ")
    .replace(Regex("\\s+"), " ")
    .trim()
}
