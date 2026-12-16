package dev.fnc314.aijobtracker.gradletools.docs.site

/**
 * Renders `CHANGELOG.md` into an expandable, URL-anchorable HTML page.
 */
internal object ChangelogRenderer {
  private val FIRST_RELEASE_REGEX = Regex("^## ([^\\r\\n]+)$", RegexOption.MULTILINE)
  private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
  private val CODE_SPLIT_REGEX = Regex("(`[^`]+`)")
  private val BOLD_REGEX = Regex("\\*\\*([^*]+)\\*\\*")
  private val ITALIC_REGEX = Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)")

  /**
   * Release entry parsed from `CHANGELOG.md`.
   */
  private data class ReleaseEntry(
    internal val heading: String,
    internal val slug: String,
    internal val bullets: List<String>,
  )

  /**
   * Fails when the latest tagged [version] is not the first release in [changelogMd].
   */
  internal fun validateChangelogRelease(
    changelogMd: String,
    version: String,
  ) {
    val firstRelease = FIRST_RELEASE_REGEX.find(changelogMd)
    val heading = firstRelease?.groupValues?.get(1)
    require(heading != null && heading.startsWith("$version (")) {
      "CHANGELOG.md must start with the latest release $version."
    }
  }

  /**
   * Formats inline code, bold, and italics safely after escaping raw HTML characters.
   */
  internal fun formatSafeChangelogInline(text: String): String {
    val parts = CODE_SPLIT_REGEX.split(text)
    val matches = CODE_SPLIT_REGEX.findAll(text).map { it.value }.toList()
    val rendered = StringBuilder()
    for (index in parts.indices) {
      val escaped =
        SiteMarkdownRenderer
          .escapeHtml(parts[index])
          .replace(BOLD_REGEX, "<strong>$1</strong>")
          .replace(ITALIC_REGEX, "<em>$1</em>")
      rendered.append(escaped)
      if (index < matches.size) {
        val code = matches[index]
        rendered.append("<code>${SiteMarkdownRenderer.escapeHtml(code.substring(1, code.length - 1))}</code>")
      }
    }
    return rendered.toString()
  }

  /**
   * Renders [changelogMd] into expandable `<details id="version-...">` sections with fragment auto-open JS.
   */
  internal fun renderChangelogHtml(changelogMd: String): String {
    val introLines = mutableListOf<String>()
    val releases = mutableListOf<ReleaseEntry>()
    var currentHeading: String? = null
    var currentBullets = mutableListOf<String>()

    for (rawLine in changelogMd.lines()) {
      val stripped = rawLine.trim()
      if (stripped.startsWith("# ") && currentHeading == null && introLines.isEmpty() && releases.isEmpty()) {
        continue
      }
      if (stripped.startsWith("## ")) {
        if (currentHeading != null) {
          releases.add(ReleaseEntry(currentHeading, toSlug(currentHeading), currentBullets))
        }
        currentHeading = stripped.substring(3).trim()
        currentBullets = mutableListOf()
      } else if (currentHeading == null) {
        if (stripped.isNotEmpty()) {
          introLines.add(stripped)
        }
      } else if (stripped.startsWith("- ") || stripped.startsWith("* ")) {
        currentBullets.add(stripped.substring(2).trim())
      }
    }

    if (currentHeading != null) {
      releases.add(ReleaseEntry(currentHeading, toSlug(currentHeading), currentBullets))
    }

    val htmlParts = mutableListOf("<h1>Release Changelog</h1>")
    if (introLines.isNotEmpty()) {
      htmlParts.add("<p>${formatSafeChangelogInline(introLines.joinToString(" "))}</p>")
    }

    if (releases.isNotEmpty()) {
      val tocLinks =
        releases.joinToString("") { release ->
          val label = release.heading.substringBefore(" ")
          "<a class=\"badge changelog-pill\" href=\"#${SiteMarkdownRenderer.escapeHtml(release.slug)}\">" +
            "${SiteMarkdownRenderer.escapeHtml(label)}</a>"
        }
      htmlParts.add("<nav class=\"changelog-toc\" aria-label=\"Release versions\">$tocLinks</nav>")
    }

    releases.forEachIndexed { idx, release ->
      val openAttr = if (idx == 0) " open" else ""
      val escapedSlug = SiteMarkdownRenderer.escapeHtml(release.slug)
      htmlParts.add("<details id=\"$escapedSlug\" class=\"changelog-release\"$openAttr>")
      htmlParts.add(
        "<summary class=\"changelog-summary\">" +
          "<span class=\"changelog-heading\">${formatSafeChangelogInline(release.heading)}</span>" +
          "<a class=\"changelog-anchor\" href=\"#$escapedSlug\" aria-label=\"Anchor link to $escapedSlug\">#</a>" +
          "</summary>",
      )
      if (release.bullets.isNotEmpty()) {
        htmlParts.add("<ul>")
        for (bullet in release.bullets) {
          htmlParts.add("<li>${formatSafeChangelogInline(bullet)}</li>")
        }
        htmlParts.add("</ul>")
      }
      htmlParts.add("</details>")
    }

    htmlParts.add(
      """
      <script>
        (function() {
          function openTargetRelease() {
            var hash = window.location.hash;
            if (!hash || hash.length < 2) return;
            var id = decodeURIComponent(hash.substring(1));
            var el = document.getElementById(id);
            if (el && el.tagName === 'DETAILS') {
              el.open = true;
              el.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
          }
          window.addEventListener('DOMContentLoaded', openTargetRelease);
          window.addEventListener('hashchange', openTargetRelease);
        })();
      </script>
      """.trimIndent(),
    )

    return htmlParts.joinToString("\n")
  }

  private fun toSlug(heading: String): String =
    heading.lowercase().replace(NON_ALNUM_REGEX, "-").trim('-')
}
