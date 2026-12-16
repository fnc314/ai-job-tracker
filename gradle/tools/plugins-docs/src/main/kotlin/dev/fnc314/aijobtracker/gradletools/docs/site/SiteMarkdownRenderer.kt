package dev.fnc314.aijobtracker.gradletools.docs.site

import java.net.URI

/**
 * Lightweight Markdown-to-HTML renderer and HTML escaping utilities for the documentation site.
 */
internal object SiteMarkdownRenderer {
  private val TAG_REGEX = Regex("<[^>]*>")
  private val EMPHASIS_MARKERS_REGEX = Regex("[`*_~]")
  private val LEADING_NUMBER_REGEX = Regex("^\\s*\\d+[.)]\\s*")
  private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
  private val DELIMITER_CELL_REGEX = Regex("^:?-+:?$")
  private val HR_REGEX = Regex("^(?:---|\\*\\*\\*|___)\\s*$")
  private val CODE_SPAN_REGEX = Regex("`([^`]+)`")
  private val LINKED_IMG_REGEX = Regex("\\[!\\[([^\\]]*)\\]\\(([^)]+)\\)\\]\\(([^)]+)\\)")
  private val IMG_REGEX = Regex("!\\[([^\\]]*)\\]\\(([^)]+)\\)")
  private val LINK_REGEX = Regex("\\[([^\\]]+)\\]\\(([^)]+)\\)")
  private val BOLD_REGEX = Regex("\\*\\*([^*]+)\\*\\*")
  private val ITALIC_ASTERISK_REGEX = Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)")
  private val ITALIC_UNDERSCORE_REGEX = Regex("(?<!\\w)_([^_]+)_(?!\\w)")

  /**
   * Escapes special HTML characters in [text].
   */
  internal fun escapeHtml(text: String): String =
    buildString(text.length) {
      for (ch in text) {
        when (ch) {
          '&' -> append("&amp;")
          '<' -> append("&lt;")
          '>' -> append("&gt;")
          '"' -> append("&quot;")
          '\'' -> append("&#39;")
          else -> append(ch)
        }
      }
    }

  /**
   * Creates a stable fragment identifier for a rendered Markdown [heading].
   */
  internal fun markdownHeadingSlug(heading: String): String {
    val plainText =
      heading
        .replace(TAG_REGEX, "")
        .replace(EMPHASIS_MARKERS_REGEX, "")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace(LEADING_NUMBER_REGEX, "")
    return plainText.lowercase().replace(NON_ALNUM_REGEX, "-").trim('-')
  }

  /**
   * Keeps site assets local and routes other relative links to their repository source.
   */
  internal fun resolveMarkdownLink(
    target: String,
    repoBaseUrl: String?,
  ): String {
    val trimmed = target.trim()
    if (repoBaseUrl == null || trimmed.isEmpty()) return target
    val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return target
    if (parsed.scheme != null || parsed.authority != null || parsed.path.isNullOrEmpty()) {
      return target
    }

    val relativePath = parsed.path.removePrefix("./").trimStart('/')
    if (relativePath.startsWith("assets/")) {
      val queryPart = if (parsed.query != null) "?${parsed.query}" else ""
      val fragmentPart = if (parsed.fragment != null) "#${parsed.fragment}" else ""
      return "../$relativePath$queryPart$fragmentPart"
    }

    val repoUri = runCatching { URI(repoBaseUrl) }.getOrNull() ?: return target
    val basePath = repoUri.path.trimEnd('/')
    val queryPart = if (parsed.query != null) "?${parsed.query}" else ""
    val fragmentPart = if (parsed.fragment != null) "#${parsed.fragment}" else ""
    return "${repoUri.scheme}://${repoUri.authority}$basePath/blob/main/$relativePath$queryPart$fragmentPart"
  }

  /**
   * Converts Markdown (headings, code blocks, lists, links, tables, hr, paragraphs) into HTML.
   */
  internal fun convertMarkdownToSimpleHtml(
    markdownText: String,
    repoBaseUrl: String? = null,
  ): String {
    val htmlLines = mutableListOf<String>()
    var inCodeBlock = false
    var codeLang = ""
    var inList = false
    var inTable = false

    for (line in markdownText.lines()) {
      if (line.startsWith("```")) {
        if (inTable) {
          htmlLines.add("</tbody></table></div>")
          inTable = false
        }
        if (inCodeBlock) {
          htmlLines.add(if (codeLang == "mermaid") "</pre>" else "</code></pre>")
          inCodeBlock = false
        } else {
          if (inList) {
            htmlLines.add("</ul>")
            inList = false
          }
          codeLang = line.substring(3).trim().lowercase()
          if (codeLang == "mermaid") {
            htmlLines.add("<pre class=\"mermaid\">")
          } else {
            htmlLines.add("<pre><code class=\"language-${escapeHtml(codeLang)}\">")
          }
          inCodeBlock = true
        }
        continue
      }

      if (inCodeBlock) {
        htmlLines.add(escapeHtml(line))
        continue
      }

      val stripped = line.trim()

      if (stripped.startsWith("|") && stripped.endsWith("|") && stripped.length >= 2) {
        if (inList) {
          htmlLines.add("</ul>")
          inList = false
        }
        val cells = stripped.substring(1, stripped.length - 1).split("|").map { it.trim() }
        val isDelimiter = cells.filter { it.isNotEmpty() }.all { DELIMITER_CELL_REGEX.matches(it) }
        if (isDelimiter) continue

        if (!inTable) {
          htmlLines.add("<div class=\"table-container\"><table>")
          htmlLines.add("<thead><tr>")
          for (cell in cells) {
            htmlLines.add("<th>${formatInlineMarkdown(cell, repoBaseUrl)}</th>")
          }
          htmlLines.add("</tr></thead><tbody>")
          inTable = true
        } else {
          htmlLines.add("<tr>")
          for (cell in cells) {
            htmlLines.add("<td>${formatInlineMarkdown(cell, repoBaseUrl)}</td>")
          }
          htmlLines.add("</tr>")
        }
        continue
      } else if (inTable) {
        htmlLines.add("</tbody></table></div>")
        inTable = false
      }

      if (stripped.startsWith("- ") || stripped.startsWith("* ")) {
        if (!inList) {
          htmlLines.add("<ul>")
          inList = true
        }
        val itemText = stripped.substring(2)
        htmlLines.add("<li>${formatInlineMarkdown(itemText, repoBaseUrl)}</li>")
        continue
      } else if (inList && stripped.isEmpty()) {
        htmlLines.add("</ul>")
        inList = false
      }

      if (HR_REGEX.matches(stripped)) {
        if (inList) {
          htmlLines.add("</ul>")
          inList = false
        }
        htmlLines.add("<hr/>")
        continue
      }

      when {
        line.startsWith("# ") -> {
          val heading = line.substring(2)
          val slug = markdownHeadingSlug(heading)
          htmlLines.add("<h1 id=\"$slug\">${formatInlineMarkdown(heading, repoBaseUrl)}</h1>")
        }
        line.startsWith("## ") -> {
          val heading = line.substring(3)
          val slug = markdownHeadingSlug(heading)
          htmlLines.add("<h2 id=\"$slug\">${formatInlineMarkdown(heading, repoBaseUrl)}</h2>")
        }
        line.startsWith("### ") -> {
          val heading = line.substring(4)
          val slug = markdownHeadingSlug(heading)
          htmlLines.add("<h3 id=\"$slug\">${formatInlineMarkdown(heading, repoBaseUrl)}</h3>")
        }
        line.startsWith("#### ") -> {
          val heading = line.substring(5)
          val slug = markdownHeadingSlug(heading)
          htmlLines.add("<h4 id=\"$slug\">${formatInlineMarkdown(heading, repoBaseUrl)}</h4>")
        }
        stripped.isEmpty() -> htmlLines.add("<br/>")
        stripped.startsWith("<p align=") ||
          stripped == "</p>" ||
          stripped.startsWith("<img ") ||
          stripped.startsWith("<div ") ||
          stripped == "</div>" -> htmlLines.add(stripped)
        else -> htmlLines.add("<p>${formatInlineMarkdown(line, repoBaseUrl)}</p>")
      }
    }

    if (inCodeBlock) {
      htmlLines.add(if (codeLang == "mermaid") "</pre>" else "</code></pre>")
    }
    if (inList) {
      htmlLines.add("</ul>")
    }
    if (inTable) {
      htmlLines.add("</tbody></table></div>")
    }

    return htmlLines.joinToString("\n")
  }

  /**
   * Formats bold, italics, inline code, images, and links in a line of text.
   */
  internal fun formatInlineMarkdown(
    text: String,
    repoBaseUrl: String? = null,
  ): String {
    val codeSpans = mutableListOf<String>()
    var result =
      CODE_SPAN_REGEX.replace(text) { match ->
        codeSpans.add("<code>${escapeHtml(match.groupValues[1])}</code>")
        "__CODE_SPAN_${codeSpans.size - 1}__"
      }

    result =
      LINKED_IMG_REGEX.replace(result) { match ->
        val alt = escapeHtml(match.groupValues[1])
        val imgSrc = escapeHtml(resolveMarkdownLink(match.groupValues[2], repoBaseUrl))
        val targetUrl = escapeHtml(resolveMarkdownLink(match.groupValues[3], repoBaseUrl))
        "<a href=\"$targetUrl\"><img src=\"$imgSrc\" alt=\"$alt\" " +
          "style=\"vertical-align: middle; max-width: 100%;\" /></a>"
      }

    result =
      IMG_REGEX.replace(result) { match ->
        val alt = escapeHtml(match.groupValues[1])
        val imgSrc = escapeHtml(resolveMarkdownLink(match.groupValues[2], repoBaseUrl))
        "<img src=\"$imgSrc\" alt=\"$alt\" style=\"vertical-align: middle; max-width: 100%;\" />"
      }

    result =
      LINK_REGEX.replace(result) { match ->
        val targetUrl = escapeHtml(resolveMarkdownLink(match.groupValues[2], repoBaseUrl))
        "<a href=\"$targetUrl\">${match.groupValues[1]}</a>"
      }

    result = BOLD_REGEX.replace(result) { "<strong>${it.groupValues[1]}</strong>" }
    result = ITALIC_ASTERISK_REGEX.replace(result) { "<em>${it.groupValues[1]}</em>" }
    result = ITALIC_UNDERSCORE_REGEX.replace(result) { "<em>${it.groupValues[1]}</em>" }

    for (i in codeSpans.indices) {
      result = result.replace("__CODE_SPAN_${i}__", codeSpans[i])
    }
    return result
  }
}
