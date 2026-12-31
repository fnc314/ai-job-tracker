package dev.fnc314.aijobtracker.internal.terminal.roadmap

import com.github.ajalt.mordant.rendering.TextColors.yellow
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/** Parsed representation of a single active roadmap item from `ROADMAP.md`. */
internal data class RoadmapItem(
  /** Unique roadmap identifier (e.g., `RM-001`). */
  internal val id: String,
  /** Human-readable title of the roadmap item. */
  internal val title: String,
  /** One-line summary displayed in the list view. */
  internal val shortDesc: String,
  /** Criticality level (e.g., `PIVOTAL`, `HIGH`, `MEDIUM`, `LOW`, `NOT_SET`). */
  internal val criticality: String,
  /** Priority level (e.g., `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`, `NOT_SET`). */
  internal val priority: String,
  /** Numeric complexity rating from `0` (Unknown) to `5` (Critical). */
  internal val complexity: Int,
  /** Lifecycle status (e.g., `OPEN`, `IN_PROGRESS`, `DONE`, `CANCELLED`, `FROZEN`). */
  internal val status: String,
  /** Estimated completion percentage in the range `0..100`. */
  internal val completionPercent: Int,
  /** Creation date formatted as `yyyy-MM-dd`. */
  internal val creationDate: String,
  /** Detailed objective text for the roadmap item. */
  internal val objective: String,
  /** Optional scope section describing included and excluded work. */
  internal val scope: String,
  /** Dependency notes or `None` when unblocked. */
  internal val dependencies: String,
  /** Optional acceptance criteria checklist or description. */
  internal val acceptanceCriteria: String,
  /** Optional free-form notes associated with the item. */
  internal val notes: String,
  /** Plan paths or references linked to this roadmap item. */
  internal val linkedPlans: List<String>,
  /** Chronological changelog entries recorded for this item. */
  internal val changelog: List<RoadmapChangelogEntry>,
)

/** Single row in a roadmap item's Markdown changelog table. */
internal data class RoadmapChangelogEntry(
  /** Entry date formatted as `yyyy-MM-dd`. */
  internal val date: String,
  /** Short summary of the change type. */
  internal val change: String,
  /** Additional details describing the change. */
  internal val details: String,
)

/** Formatting helpers for complexity labels, item age, and auto-generated descriptions. */
internal object RoadmapFormatting {
  private const val CORE_SUBJECT_WORD_LIMIT = 3
  private const val COMPLEXITY_TRIVIAL = 1
  private const val COMPLEXITY_SIMPLE = 2
  private const val COMPLEXITY_MODERATE = 3
  private const val COMPLEXITY_COMPLEX = 4
  private const val COMPLEXITY_CRITICAL = 5
  private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

  /** Maps a numeric complexity [level] (1-5) to its human-readable label. */
  internal fun complexityLabel(level: Int): String = when (level) {
    COMPLEXITY_TRIVIAL -> "Trivial"
    COMPLEXITY_SIMPLE -> "Simple"
    COMPLEXITY_MODERATE -> "Moderate"
    COMPLEXITY_COMPLEX -> "Complex"
    COMPLEXITY_CRITICAL -> "Critical"
    else -> "Unknown"
  }

  /** Calculates the elapsed age in days since [creationDate], or `"Unknown"` if invalid. */
  internal fun calculateAge(creationDate: String): String {
    if (creationDate.isBlank()) {
      return "Unknown"
    }
    return try {
      val created = LocalDate.parse(creationDate, DATE_FORMAT)
      val days = ChronoUnit.DAYS.between(created, LocalDate.now())
      "$days d"
    } catch (e: DateTimeParseException) {
      System.err.println("Warning: invalid creationDate '$creationDate': ${e.message}")
      "Unknown"
    }
  }

  /** Generates a concise default short description from item [name] and [criticality]. */
  internal fun generateShortDescription(name: String, criticality: String): String {
    val action = when {
      name.contains("migrate", ignoreCase = true) -> "Migrate"
      name.contains("implement", ignoreCase = true) -> "Implement"
      name.contains("add", ignoreCase = true) -> "Add"
      name.contains("fix", ignoreCase = true) -> "Fix"
      name.contains("update", ignoreCase = true) -> "Update"
      name.contains("investigate", ignoreCase = true) -> "Investigate"
      name.contains("enrich", ignoreCase = true) -> "Enrich"
      name.contains("plugin", ignoreCase = true) -> "Enable"
      name.contains("backend", ignoreCase = true) -> "Expose"
      else -> "Address"
    }
    val coreSubject = name.split(" ").take(CORE_SUBJECT_WORD_LIMIT).joinToString(" ")
    return "$action $coreSubject to address $criticality concern"
  }
}

/** Markdown parser for reading active [RoadmapItem] entries from `ROADMAP.md`. */
internal object RoadmapParser {
  private const val BYTES_PER_KB = 1024.0
  private const val MAX_RECOMMENDED_SIZE_KB = 50
  private const val CHANGELOG_DETAILS_GROUP_INDEX = 3

  private val idPattern = Regex("### \\[(RM-\\d+)\\]\\s+(.+)")
  private val fieldPattern = Regex("^\\*\\*(.+?):\\*\\*\\s+(.+)$")
  private val frozenSection = Regex("^## Frozen Items", RegexOption.MULTILINE)
  private val itemSplitRegex = Regex("(?=### \\[RM-\\d+\\])")
  private val changelogRowPattern = Regex(
    "^\\|\\s*(\\d{4}-\\d{2}-\\d{2})\\s*\\|\\s*(.+?)\\s*\\|\\s*(.+?)\\s*\\|\\s*$",
  )
  private val linkPattern = Regex("\\[`([^`]+)`\\]\\(\\.?/([^)]+)\\)")

  /** Parses all active roadmap items from [roadmapFile], ignoring the frozen archive section. */
  internal fun parse(roadmapFile: File, plansReadme: File? = null): List<RoadmapItem> {
    if (!roadmapFile.exists()) {
      return emptyList()
    }
    val content = roadmapFile.readText()
    val sizeKb = content.length / BYTES_PER_KB
    if (sizeKb > MAX_RECOMMENDED_SIZE_KB) {
      System.err.println(
        yellow(
          "⚠ ROADMAP.md is ${sizeKb.toInt()}KB (limit ~${MAX_RECOMMENDED_SIZE_KB}KB). Consider freezing old items.",
        ),
      )
    }

    val frozenMatch = frozenSection.find(content)
    val activeContent = if (frozenMatch != null) {
      content.substring(0, frozenMatch.range.first)
    } else {
      content
    }
    val itemBlocks = activeContent.split(itemSplitRegex).filter { it.contains("### [RM-") }
    return itemBlocks.mapNotNull { block -> parseItemBlock(block, plansReadme) }
  }

  private fun parseItemBlock(block: String, plansReadme: File? = null): RoadmapItem? {
    val idMatch = idPattern.find(block) ?: return null
    val id = idMatch.groupValues[1]
    val title = idMatch.groupValues[2].trim()
    val fields = extractBlockFields(block)
    val complexity = fields["Complexity"]?.split("—")?.firstOrNull()?.trim()?.toIntOrNull()
      ?: fields["Complexity"]?.toIntOrNull()
      ?: 0

    return RoadmapItem(
      id = id,
      title = title,
      shortDesc = fields["Short Desc"].orEmpty(),
      criticality = fields["Criticality"] ?: "NOT_SET",
      priority = fields["Priority"] ?: "NOT_SET",
      complexity = complexity,
      status = fields["Status"] ?: "OPEN",
      completionPercent = fields["Completion %"]?.toIntOrNull() ?: 0,
      creationDate = fields["Creation Date"].orEmpty(),
      objective = fields["Objective"].orEmpty(),
      scope = fields["Scope"].orEmpty(),
      dependencies = fields["Dependencies"] ?: "None",
      acceptanceCriteria = fields["Acceptance Criteria"].orEmpty(),
      notes = fields["Notes"].orEmpty(),
      linkedPlans = parseLinkedPlans(fields["LinkedPlans"], plansReadme),
      changelog = parseChangelog(fields["Changelog"]),
    )
  }

  private fun extractBlockFields(block: String): Map<String, String> {
    val fields = mutableMapOf<String, String>()
    var currentSection: String? = null
    val sectionBuilder = StringBuilder()

    for (line in block.lines().drop(1)) {
      val fieldMatch = fieldPattern.matchEntire(line)
      when {
        fieldMatch != null -> {
          flushSection(currentSection, sectionBuilder, fields)
          fields[fieldMatch.groupValues[1]] = fieldMatch.groupValues[2].trim()
          currentSection = null
        }

        line.startsWith("**Linked Plans**") -> {
          flushSection(currentSection, sectionBuilder, fields)
          currentSection = "LinkedPlans"
        }

        line.startsWith("**Changelog**") -> {
          flushSection(currentSection, sectionBuilder, fields)
          currentSection = "Changelog"
        }

        currentSection != null -> {
          sectionBuilder.appendLine(line)
        }
      }
    }
    flushSection(currentSection, sectionBuilder, fields)
    return fields
  }

  private fun flushSection(
    currentSection: String?,
    sectionBuilder: StringBuilder,
    fields: MutableMap<String, String>,
  ) {
    if (currentSection != null) {
      fields[currentSection] = sectionBuilder.toString().trim()
      sectionBuilder.clear()
    }
  }

  private fun parseLinkedPlans(raw: String?, plansReadme: File?): List<String> {
    if (raw.isNullOrBlank()) {
      return emptyList()
    }
    return raw.lines().mapNotNull { line ->
      val trimmed = line.trim().removePrefix("- ")
      if (trimmed.isNotEmpty() && trimmed != "None") {
        trimmed
      } else {
        null
      }
    }
  }

  private fun parseChangelog(raw: String?): List<RoadmapChangelogEntry> {
    if (raw.isNullOrBlank()) {
      return emptyList()
    }
    return raw.lines().mapNotNull { line ->
      changelogRowPattern.matchEntire(line)?.let { match ->
        RoadmapChangelogEntry(
          date = match.groupValues[1],
          change = match.groupValues[2].trim(),
          details = match.groupValues[CHANGELOG_DETAILS_GROUP_INDEX].trim(),
        )
      }
    }
  }

  /** Finds plan file links referencing [itemId] inside [plansReadme]. */
  internal fun findLinkedPlansForItem(itemId: String, plansReadme: File): List<String> {
    if (!plansReadme.exists()) {
      return emptyList()
    }
    return plansReadme.readText().lines()
      .filter { it.contains(itemId, ignoreCase = true) }
      .mapNotNull { line -> linkPattern.find(line)?.groupValues?.get(2) }
  }
}

/** Markdown writer for mutating items, changelogs, and frozen archives in `ROADMAP.md`. */
internal object RoadmapWriter {
  private const val CHANGELOG_PREVIEW_MAX_CHARS = 80
  private const val FROZEN_HEADER_SEARCH_OFFSET = 500
  private const val FROZEN_TOC_SEARCH_OFFSET = 100
  private const val TOC_SEPARATOR_LENGTH = 3

  private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
  private val multiLineFields = setOf("Objective", "Scope", "Acceptance Criteria", "Notes", "Dependencies")
  private val fieldKeyAliases = mapOf(
    "criticality" to "Criticality",
    "priority" to "Priority",
    "status" to "Status",
    "completion" to "Completion %",
    "shortdesc" to "Short Desc",
    "complexity" to "Complexity",
    "dependencies" to "Dependencies",
  )

  /** Inserts a new [item] block into [roadmapFile] ahead of the frozen items section. */
  internal fun addItem(roadmapFile: File, item: RoadmapItem): Boolean {
    val content = if (roadmapFile.exists()) {
      roadmapFile.readText()
    } else {
      ""
    }
    val frozenMatch = Regex("^## Frozen Items", RegexOption.MULTILINE).find(content)
    val insertPoint = frozenMatch?.range?.first ?: content.length
    val itemBlock = formatNewItemBlock(item)
    val updated = content.substring(0, insertPoint) + itemBlock + content.substring(insertPoint)
    roadmapFile.writeText(updated)
    return true
  }

  private fun formatNewItemBlock(item: RoadmapItem): String = buildString {
    appendLine()
    appendLine("---")
    appendLine()
    appendLine("### [${item.id}] ${item.title}")
    appendLine()
    appendLine("**Short Desc:** ${item.shortDesc}")
    appendLine("**Criticality:** ${item.criticality}")
    appendLine("**Priority:** ${item.priority}")
    appendLine("**Complexity:** ${item.complexity} — ${RoadmapFormatting.complexityLabel(item.complexity)}")
    appendLine("**Status:** ${item.status}")
    appendLine("**Completion %:** ${item.completionPercent}")
    appendLine("**Creation Date:** ${item.creationDate}")
    appendLine("**Objective:** ${item.objective}")
    appendLine()
    if (item.scope.isNotBlank()) {
      appendLine(item.scope)
      appendLine()
    }
    if (item.dependencies.isNotBlank()) {
      appendLine("**Dependencies:** ${item.dependencies}")
      appendLine()
    }
    if (item.acceptanceCriteria.isNotBlank()) {
      appendLine("**Acceptance Criteria:**")
      appendLine(item.acceptanceCriteria)
      appendLine()
    }
    if (item.notes.isNotBlank()) {
      appendLine("**Notes:**")
      appendLine(item.notes)
      appendLine()
    }
    appendLine("**Linked Plans:**")
    if (item.linkedPlans.isEmpty()) {
      appendLine("- None")
    } else {
      item.linkedPlans.forEach { appendLine("- $it") }
    }
    appendLine()
    appendLine("**Changelog:**")
    appendLine("| Date       | Change            | Details                              |")
    appendLine("|------------|-------------------|--------------------------------------|")
    item.changelog.forEach {
      appendLine("| ${it.date} | ${it.change}      | ${it.details}                        |")
    }
  }

  /** Updates [field] to [value] for [itemId] in [roadmapFile] and appends a changelog entry. */
  internal fun updateField(
    roadmapFile: File,
    itemId: String,
    field: String,
    value: String,
  ): Boolean {
    val content = roadmapFile.readText()
    val bounds = findItemBounds(content, itemId) ?: return false
    val itemBlock = content.substring(bounds.first, bounds.second)
    val fieldKey = fieldKeyAliases[field.lowercase()] ?: field

    val updatedBlock = if (fieldKey in multiLineFields) {
      replaceMultiLineFieldBlock(itemBlock, itemId, fieldKey, value) ?: return false
    } else {
      val fieldPattern = Regex("(^\\*\\*$fieldKey:\\*\\*\\s+).*$", RegexOption.MULTILINE)
      itemBlock.replace(fieldPattern, "$1$value")
    }

    if (updatedBlock == itemBlock) {
      System.err.println(yellow("⚠ Could not find field '$fieldKey' in $itemId"))
      return false
    }

    val updated = content.substring(0, bounds.first) + updatedBlock + content.substring(bounds.second)
    roadmapFile.writeText(updated)
    val truncated = value.take(CHANGELOG_PREVIEW_MAX_CHARS) +
      if (value.length > CHANGELOG_PREVIEW_MAX_CHARS) {
        "..."
      } else {
        ""
      }
    appendChangelog(roadmapFile, itemId, field, truncated)
    return true
  }

  private fun replaceMultiLineFieldBlock(
    itemBlock: String,
    itemId: String,
    fieldKey: String,
    value: String,
  ): String? {
    val fieldMarker = "**$fieldKey:**"
    val markerPos = itemBlock.indexOf(fieldMarker)
    if (markerPos == -1) {
      val linkedPlansPos = itemBlock.indexOf("**Linked Plans:**")
      if (linkedPlansPos == -1) {
        System.err.println(yellow("⚠ Could not find field '$fieldKey' or insertion point in $itemId"))
        return null
      }
      val before = itemBlock.substring(0, linkedPlansPos)
      val after = itemBlock.substring(linkedPlansPos)
      return "${before.trimEnd()}\n$fieldMarker ${value.trim()}\n\n$after"
    }

    val contentStart = markerPos + fieldMarker.length
    val lines = itemBlock.substring(contentStart).lines()
    val consumedLines = countMultiLineFieldLines(lines)
    var afterContentStart = contentStart
    for (j in 0 until consumedLines) {
      afterContentStart += lines[j].length + 1
    }
    val before = itemBlock.substring(0, contentStart)
    val after = itemBlock.substring(afterContentStart)
    return "${before.trimEnd()} ${value.trim()}\n$after"
  }

  private fun countMultiLineFieldLines(lines: List<String>): Int {
    var contentEnd = 0
    var blankCount = 0
    for (i in lines.indices) {
      val line = lines[i]
      val reachedMarker = line.startsWith("**")
      blankCount = if (line.isBlank()) {
        blankCount + 1
      } else {
        0
      }
      if (reachedMarker || blankCount >= 2) {
        return contentEnd
      }
      contentEnd = i + 1
    }
    return contentEnd
  }

  /** Appends a dated row with [change] and [details] to [itemId]'s changelog table in [roadmapFile]. */
  internal fun appendChangelog(
    roadmapFile: File,
    itemId: String,
    change: String,
    details: String,
  ) {
    val content = roadmapFile.readText()
    val bounds = findItemBounds(content, itemId) ?: return
    val itemBlock = content.substring(bounds.first, bounds.second)
    val changelogStart = itemBlock.indexOf("**Changelog:**")
    if (changelogStart == -1) {
      return
    }

    val hasTableLine = itemBlock.substring(changelogStart).lines().any { it.startsWith("|") }
    if (!hasTableLine) {
      return
    }

    val today = LocalDate.now().format(dateFormat)
    val changelogLine = "| $today | $change      | $details                        |"
    val changelogPattern = Regex("(\\|\\s*\\d{4}-\\d{2}-\\d{2}.*\\|\\n)(?=\\n)")
    val updatedBlock = changelogPattern.replace(itemBlock, "$1$changelogLine\n")
    roadmapFile.writeText(content.substring(0, bounds.first) + updatedBlock + content.substring(bounds.second))
  }

  /** Archives all active items in [roadmapFile] under the frozen section with the given [reason]. */
  internal fun freezeAllItems(roadmapFile: File, reason: String): Boolean {
    val content = roadmapFile.readText()
    val frozenMatch = Regex("^## Frozen Items", RegexOption.MULTILINE).find(content) ?: return false
    val activeContent = content.substring(0, frozenMatch.range.first).trim()
    if (activeContent.isBlank()) {
      return true
    }

    val frozenBlock = buildFrozenSectionBlock(activeContent, reason)
    val headerEnd = content.indexOf("---", frozenMatch.range.first - FROZEN_HEADER_SEARCH_OFFSET)
    if (headerEnd > 0) {
      val tocEnd = content.indexOf("---", frozenMatch.range.first - FROZEN_TOC_SEARCH_OFFSET)
      if (tocEnd > 0) {
        val header = content.substring(0, tocEnd + TOC_SEPARATOR_LENGTH)
        roadmapFile.writeText("$header\n\n$frozenBlock")
      }
    }
    return true
  }

  private fun buildFrozenSectionBlock(activeContent: String, reason: String): String {
    val today = LocalDate.now().format(dateFormat)
    return buildString {
      appendLine("## Frozen Items")
      appendLine()
      appendLine(
        "Items in this section have been frozen via the nuclear clear roadmap option. They are archived and should not be considered active work items.",
      )
      appendLine()
      appendLine("**Frozen on:** $today")
      appendLine("**Reason:** $reason")
      appendLine()
      appendLine("---")
      appendLine()

      val itemBlocks = activeContent.split(Regex("(?=### \\[RM-\\d+\\])")).filter { it.contains("### [RM-") }
      for (block in itemBlocks) {
        val frozenItem = block
          .replace(Regex("(^\\*\\*Status:\\*\\*\\s+).*$", RegexOption.MULTILINE), "$1FROZEN")
          .replace(Regex("(^\\*\\*Completion %:\\*\\*\\s+).*$", RegexOption.MULTILINE), "$10")
        appendLine(frozenItem)
        appendLine()
        appendLine("---")
        appendLine()
      }
    }
  }

  private fun findItemBounds(content: String, itemId: String): Pair<Int, Int>? {
    val itemStart = content.indexOf("### [$itemId]")
    if (itemStart == -1) {
      return null
    }
    val nextItem = Regex("### \\[RM-\\d+\\]").find(content, itemStart + 1)
    val frozenSection = Regex("## Frozen Items").find(content, itemStart + 1)
    val endBound = minOf(
      nextItem?.range?.first ?: Int.MAX_VALUE,
      frozenSection?.range?.first ?: Int.MAX_VALUE,
      content.length,
    )
    return itemStart to endBound
  }
}
