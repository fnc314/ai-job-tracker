package dev.fnc314.aijobtracker.gradletools.docs.site

import java.io.File

/**
 * Parses `gradle/libs.versions.toml` and scans build scripts to generate a used-only dependency report.
 */
internal object VersionCatalogDependencyReport {
  private val SECTION_REGEX = Regex("^\\[([a-zA-Z0-9_-]+)]\\s*$")
  private val SIMPLE_KV_REGEX = Regex("^([a-zA-Z0-9_.-]+)\\s*=\\s*\"([^\"]+)\"\\s*$")
  private val INLINE_TABLE_REGEX = Regex("^([a-zA-Z0-9_.-]+)\\s*=\\s*\\{(.+)}\\s*$")
  private val TABLE_FIELD_REGEX = Regex("([a-zA-Z0-9_.-]+)\\s*=\\s*\"([^\"]+)\"")
  private val BUNDLE_ARRAY_REGEX = Regex("^([a-zA-Z0-9_.-]+)\\s*=\\s*\\[([^]]*)]\\s*$")
  private val LIBS_USAGE_REGEX = Regex("\\blibs\\.([a-zA-Z0-9_.]+)")
  private val CATALOG_TYPES_REGEX = Regex("\\bCatalogTypes\\.Libs(?:Plugins)?\\.([A-Za-z0-9_]+)")

  /**
   * Parsed library entry from `[libraries]`.
   */
  private data class LibraryEntry(
    internal val alias: String,
    internal val coordinates: String,
    internal val version: String,
  )

  /**
   * Parsed plugin entry from `[plugins]`.
   */
  private data class PluginEntry(
    internal val alias: String,
    internal val pluginId: String,
    internal val version: String,
  )

  /**
   * Reads `[versions]` entries from [tomlFile].
   */
  internal fun readVersions(tomlFile: File): Map<String, String> {
    if (!tomlFile.exists()) return emptyMap()
    val versions = linkedMapOf<String, String>()
    var section = ""
    for (rawLine in tomlFile.readLines()) {
      val line = rawLine.substringBefore('#').trim()
      if (line.isEmpty()) continue
      val sectionMatch = SECTION_REGEX.matchEntire(line)
      if (sectionMatch != null) {
        section = sectionMatch.groupValues[1]
        continue
      }
      if (section == "versions") {
        SIMPLE_KV_REGEX.matchEntire(line)?.let { match ->
          versions[match.groupValues[1]] = match.groupValues[2]
        }
      }
    }
    return versions
  }

  /**
   * Renders `/dependencies/index.html` body content for dependencies actually used in [repoRoot].
   */
  internal fun renderDependenciesHtml(repoRoot: File): String {
    val tomlFile = File(repoRoot, "gradle/libs.versions.toml")
    if (!tomlFile.exists()) {
      return "<h1>Used Dependencies</h1><p>No <code>gradle/libs.versions.toml</code> found.</p>"
    }

    val versions = linkedMapOf<String, String>()
    val libraries = linkedMapOf<String, LibraryEntry>()
    val bundles = linkedMapOf<String, List<String>>()
    val plugins = linkedMapOf<String, PluginEntry>()

    var section = ""
    for (rawLine in tomlFile.readLines()) {
      val line = rawLine.substringBefore('#').trim()
      if (line.isEmpty()) continue
      val sectionMatch = SECTION_REGEX.matchEntire(line)
      if (sectionMatch != null) {
        section = sectionMatch.groupValues[1]
        continue
      }
      when (section) {
        "versions" -> {
          SIMPLE_KV_REGEX.matchEntire(line)?.let { m ->
            versions[m.groupValues[1]] = m.groupValues[2]
          }
        }
        "libraries" -> {
          parseLibraryLine(line, versions)?.let { entry ->
            libraries[entry.alias] = entry
          }
        }
        "bundles" -> {
          BUNDLE_ARRAY_REGEX.matchEntire(line)?.let { m ->
            val alias = m.groupValues[1]
            val items =
              m.groupValues[2]
                .split(',')
                .map { it.trim().trim('"') }
                .filter { it.isNotEmpty() }
            bundles[alias] = items
          }
        }
        "plugins" -> {
          parsePluginLine(line, versions)?.let { entry ->
            plugins[entry.alias] = entry
          }
        }
      }
    }

    val libUsage = linkedMapOf<String, MutableSet<String>>()
    val pluginUsage = linkedMapOf<String, MutableSet<String>>()
    val scanFiles = collectBuildFiles(repoRoot)

    val libAliasLookup = libraries.keys.associateBy { toNormalizedKey(it) }
    val bundleAliasLookup = bundles.keys.associateBy { toNormalizedKey(it) }
    val pluginAliasLookup = plugins.keys.associateBy { toNormalizedKey(it) }

    for (file in scanFiles) {
      val moduleLabel = toModuleLabel(repoRoot, file)
      val content = file.readText()

      for (match in LIBS_USAGE_REGEX.findAll(content)) {
        val rawRef = match.groupValues[1]
        when {
          rawRef.startsWith("plugins.") -> {
            val key = toNormalizedKey(rawRef.removePrefix("plugins."))
            pluginAliasLookup[key]?.let { alias ->
              pluginUsage.getOrPut(alias) { sortedSetOf() }.add(moduleLabel)
            }
          }
          rawRef.startsWith("bundles.") -> {
            val key = toNormalizedKey(rawRef.removePrefix("bundles."))
            bundleAliasLookup[key]?.let { bundleAlias ->
              bundles[bundleAlias].orEmpty().forEach { memberAlias ->
                libUsage.getOrPut(memberAlias) { sortedSetOf() }.add(moduleLabel)
              }
            }
          }
          else -> {
            val key = toNormalizedKey(rawRef)
            libAliasLookup[key]?.let { alias ->
              libUsage.getOrPut(alias) { sortedSetOf() }.add(moduleLabel)
            }
          }
        }
      }

      for (match in CATALOG_TYPES_REGEX.findAll(content)) {
        val key = toNormalizedKey(match.groupValues[1])
        libAliasLookup[key]?.let { alias ->
          libUsage.getOrPut(alias) { sortedSetOf() }.add(moduleLabel)
        }
        pluginAliasLookup[key]?.let { alias ->
          pluginUsage.getOrPut(alias) { sortedSetOf() }.add(moduleLabel)
        }
      }
    }

    val usedLibraries = libraries.values.filter { libUsage.containsKey(it.alias) }.sortedBy { it.alias }
    val usedPlugins = plugins.values.filter { pluginUsage.containsKey(it.alias) }.sortedBy { it.alias }

    val sb = StringBuilder()
    sb.appendLine("<h1>Used Dependencies</h1>")
    sb.appendLine(
      "<p>Active libraries and Gradle plugins declared in <code>gradle/libs.versions.toml</code> " +
        "that are referenced by build scripts and convention plugins.</p>",
    )
    sb.appendLine("<div class=\"navgraph-meta\">")
    sb.appendLine("  <span class=\"badge\">${usedLibraries.size} Used Libraries</span>")
    sb.appendLine("  <span class=\"badge\">${usedPlugins.size} Used Plugins</span>")
    sb.appendLine("</div>")

    sb.appendLine("<h2>Libraries (${usedLibraries.size})</h2>")
    sb.appendLine("<div class=\"table-container\"><table>")
    sb.appendLine(
      "<thead><tr><th>Alias</th><th>Coordinates</th><th>Version</th><th>Used By</th></tr></thead><tbody>",
    )
    for (lib in usedLibraries) {
      val modules = libUsage[lib.alias].orEmpty().joinToString(", ") { "<code>${SiteMarkdownRenderer.escapeHtml(it)}</code>" }
      sb.appendLine(
        "<tr>" +
          "<td><code>${SiteMarkdownRenderer.escapeHtml(lib.alias)}</code></td>" +
          "<td><code>${SiteMarkdownRenderer.escapeHtml(lib.coordinates)}</code></td>" +
          "<td><code>${SiteMarkdownRenderer.escapeHtml(lib.version)}</code></td>" +
          "<td>$modules</td>" +
          "</tr>",
      )
    }
    sb.appendLine("</tbody></table></div>")

    sb.appendLine("<h2>Gradle Plugins (${usedPlugins.size})</h2>")
    sb.appendLine("<div class=\"table-container\"><table>")
    sb.appendLine(
      "<thead><tr><th>Alias</th><th>Plugin ID</th><th>Version</th><th>Used By</th></tr></thead><tbody>",
    )
    for (plugin in usedPlugins) {
      val modules =
        pluginUsage[plugin.alias].orEmpty().joinToString(", ") { "<code>${SiteMarkdownRenderer.escapeHtml(it)}</code>" }
      sb.appendLine(
        "<tr>" +
          "<td><code>${SiteMarkdownRenderer.escapeHtml(plugin.alias)}</code></td>" +
          "<td><code>${SiteMarkdownRenderer.escapeHtml(plugin.pluginId)}</code></td>" +
          "<td><code>${SiteMarkdownRenderer.escapeHtml(plugin.version)}</code></td>" +
          "<td>$modules</td>" +
          "</tr>",
      )
    }
    sb.appendLine("</tbody></table></div>")

    return sb.toString()
  }

  private fun parseLibraryLine(
    line: String,
    versions: Map<String, String>,
  ): LibraryEntry? {
    SIMPLE_KV_REGEX.matchEntire(line)?.let { m ->
      val alias = m.groupValues[1]
      val raw = m.groupValues[2]
      val parts = raw.split(':')
      val coords = if (parts.size >= 2) "${parts[0]}:${parts[1]}" else raw
      val version = if (parts.size >= 3) parts[2] else "managed"
      return LibraryEntry(alias, coords, version)
    }
    INLINE_TABLE_REGEX.matchEntire(line)?.let { m ->
      val alias = m.groupValues[1]
      val fields =
        TABLE_FIELD_REGEX
          .findAll(m.groupValues[2])
          .associate { it.groupValues[1] to it.groupValues[2] }
      val module =
        fields["module"]
          ?: if (fields["group"] != null && fields["name"] != null) "${fields["group"]}:${fields["name"]}" else null
      if (module == null) return null
      val version =
        fields["version.ref"]?.let { versions[it] ?: it }
          ?: fields["version"]
          ?: "managed"
      return LibraryEntry(alias, module, version)
    }
    return null
  }

  private fun parsePluginLine(
    line: String,
    versions: Map<String, String>,
  ): PluginEntry? {
    INLINE_TABLE_REGEX.matchEntire(line)?.let { m ->
      val alias = m.groupValues[1]
      val fields =
        TABLE_FIELD_REGEX
          .findAll(m.groupValues[2])
          .associate { it.groupValues[1] to it.groupValues[2] }
      val id = fields["id"] ?: return null
      val version =
        fields["version.ref"]?.let { versions[it] ?: it }
          ?: fields["version"]
          ?: "bundled"
      return PluginEntry(alias, id, version)
    }
    return null
  }

  private fun collectBuildFiles(repoRoot: File): List<File> {
    val result = mutableListOf<File>()
    repoRoot.walkTopDown().onEnter { dir ->
      dir.name != ".git" && dir.name != "build" && dir.name != ".gradle" && dir.name != "dokka"
    }.forEach { file ->
      if (file.isFile && (file.name.endsWith(".gradle.kts") || isConventionPluginSource(repoRoot, file))) {
        result.add(file)
      }
    }
    return result
  }

  private fun isConventionPluginSource(
    repoRoot: File,
    file: File,
  ): Boolean {
    if (!file.name.endsWith(".kt")) return false
    val rel = file.relativeTo(repoRoot).invariantSeparatorsPath
    return rel.startsWith("gradle/tools/plugins-projects/")
  }

  private fun toModuleLabel(
    repoRoot: File,
    file: File,
  ): String {
    val rel = file.relativeTo(repoRoot).invariantSeparatorsPath
    if (rel == "build.gradle.kts" || rel == "settings.gradle.kts") return ":root"
    if (rel.endsWith("/build.gradle.kts")) {
      return ":" + rel.removeSuffix("/build.gradle.kts").replace('/', ':')
    }
    return rel
  }

  private fun toNormalizedKey(raw: String): String =
    raw.replace(".", "").replace("-", "").replace("_", "").lowercase()
}
