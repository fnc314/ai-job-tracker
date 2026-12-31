package dev.fnc314.aijobtracker.backend.skills.runtime

import dev.fnc314.aijobtracker.records.parser.SkillToolErrorRecord
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json

/**
 * Deterministic output formatting helpers shared across all skill CLI tools.
 */
public object SkillOutputRenderer {
  private const val COLUMN_GAP: Int = 2

  private val prettyJson: Json =
    Json(SkillToolJson) {
      prettyPrint = true
    }

  /**
   * Encodes [value] using canonical [SkillToolJson], optionally pretty-printed.
   *
   * @param value Payload instance to serialize.
   * @param serializer Serialization strategy for [T].
   * @param pretty When `true`, indents multi-line JSON for human inspection.
   * @return Canonical JSON string.
   */
  public fun <T> renderJson(
    value: T,
    serializer: SerializationStrategy<T>,
    pretty: Boolean = false,
  ): String {
    val codec = if (pretty) {
      prettyJson
    } else {
      SkillToolJson
    }
    return codec.encodeToString(serializer, value)
  }

  /**
   * Renders tabular data as an aligned plain-text ASCII table.
   *
   * @param headers Column header labels.
   * @param rows Data rows matching [headers].
   * @return Formatted multi-line table string.
   */
  public fun renderTable(headers: List<String>, rows: List<List<String>>): String {
    if (headers.isEmpty()) {
      return ""
    }
    val widths = headers.indices.map { idx ->
      val maxCell = rows.maxOfOrNull { row -> row.getOrElse(idx) { "" }.length } ?: 0
      maxOf(headers[idx].length, maxCell)
    }
    val lines = buildList {
      add(formatRow(headers, widths))
      add(widths.joinToString(separator = " ".repeat(COLUMN_GAP)) { "-".repeat(it) })
      for (row in rows) {
        add(formatRow(row, widths))
      }
    }
    return lines.joinToString(separator = "\n")
  }

  /**
   * Renders key-value blocks for human-readable `plain` CLI output.
   *
   * @param rows Ordered list of field-label/value pairs per entry.
   * @return Multi-line plain text report.
   */
  public fun renderPlain(rows: List<List<Pair<String, String>>>): String {
    if (rows.isEmpty()) {
      return "(no results)"
    }
    return rows.joinToString(separator = "\n\n") { entry ->
      entry.joinToString(separator = "\n") { (label, value) -> "$label: $value" }
    }
  }

  /**
   * Encodes a standardized [SkillToolErrorRecord] JSON payload for `stderr` emission.
   *
   * @param error Structured skill error payload.
   * @param pretty When `true`, formats with indentation.
   * @return JSON string suitable for writing to `stderr`.
   */
  public fun renderError(error: SkillToolErrorRecord, pretty: Boolean = false): String =
    renderJson(error, SkillToolErrorRecord.serializer(), pretty = pretty)

  private fun formatRow(cells: List<String>, widths: List<Int>): String =
    widths.indices.joinToString(separator = " ".repeat(COLUMN_GAP)) { idx ->
      cells.getOrElse(idx) { "" }.padEnd(widths[idx])
    }
}
