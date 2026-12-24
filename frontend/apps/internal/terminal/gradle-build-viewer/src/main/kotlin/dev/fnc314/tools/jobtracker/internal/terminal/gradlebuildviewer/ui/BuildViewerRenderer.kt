package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.ui

import com.github.ajalt.mordant.rendering.BorderType
import com.github.ajalt.mordant.rendering.OverflowWrap
import com.github.ajalt.mordant.rendering.TextColors.brightBlue
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.magenta
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.rendering.Widget
import com.github.ajalt.mordant.table.Borders
import com.github.ajalt.mordant.table.ColumnWidth
import com.github.ajalt.mordant.table.table
import com.github.ajalt.mordant.table.verticalLayout
import com.github.ajalt.mordant.widgets.Panel
import com.github.ajalt.mordant.widgets.Text
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.BuildReportIndex
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.ProjectBuildReport
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.TreeRow

/**
 * Builds the full-screen Mordant [Widget] tree for the split-pane Gradle Build Viewer TUI.
 */
internal object BuildViewerRenderer {
  /**
   * Constructs the complete split-pane TUI [Widget] sized to [width] x [height].
   *
   * @param index Indexed workspace build report.
   * @param visible Filtered list of projects.
   * @param selectedIdx Currently selected index in [visible].
   * @param activeTab Active right-pane [InspectorTab].
   * @param filter Active search filter text.
   * @param width Terminal column width.
   * @param height Terminal row height.
   * @return Composite Mordant [Widget] ready for single-frame rendering.
   */
  internal fun buildLayout(
    index: BuildReportIndex,
    rows: List<TreeRow>,
    selectedIdx: Int,
    activeTab: InspectorTab,
    filter: String,
    width: Int,
    height: Int,
  ): Widget {
    val bodyRows = (height - CHROME_ROWS).coerceAtLeast(MIN_BODY_ROWS)
    val leftWidth = (width * LEFT_PANE_PERCENT / PERCENT_DIVISOR).coerceIn(MIN_LEFT_WIDTH, MAX_LEFT_WIDTH)
    val rightWidth = (width - leftWidth - BORDER_PADDING).coerceAtLeast(MIN_RIGHT_WIDTH)
    val selectedRow = rows.getOrNull(selectedIdx)
    val selectedProject = selectedRow?.project

    return verticalLayout {
      cell(buildHeader(index, rows.size, activeTab, filter))
      cell(
        table {
          borderType = BorderType.ROUNDED
          borderStyle = gray
          tableBorders = Borders.ALL
          column(0) { this.width = ColumnWidth.Fixed(leftWidth) }
          column(1) { this.width = ColumnWidth.Fixed(rightWidth) }
          header {
            val rightTitle =
              selectedProject?.let { "${it.qualifiedId} — ${activeTab.label}" }
                ?: selectedRow?.let { "${it.id} (${it.descendantProjectCount} projects)" }
                ?: activeTab.label
            row(
              bold(cyan("Explorer (${selectedIdx + 1}/${rows.size})")),
              bold(magenta(rightTitle)),
            )
          }
          body {
            row(
              buildTreeList(rows, selectedIdx, bodyRows, leftWidth - CELL_PADDING),
              buildInspectorPane(index, selectedRow, activeTab, bodyRows, rightWidth - CELL_PADDING),
            )
          }
        },
      )
      cell(
        Text(
          gray(" ↑/↓ j/k: move   →/l: expand   ←/h: collapse   1-6/Tab: tabs   /: filter   r: reload   q/Esc: quit"),
          overflowWrap = OverflowWrap.ELLIPSES,
        ),
      )
    }
  }

  private fun buildHeader(
    index: BuildReportIndex,
    visibleCount: Int,
    activeTab: InspectorTab,
    filter: String,
  ): Widget {
    val title = bold(brightBlue("Gradle Build Viewer — ${index.report.workspaceName}"))
    val counts = gray(" (${index.projectsByBuild.size} builds · $visibleCount/${index.allProjects.size} projects)")
    val filterBadge = if (filter.isNotEmpty()) "  " + yellow("[/$filter]") else ""
    val tabs =
      InspectorTab.entries.joinToString("  ") { tab ->
        if (tab == activeTab) bold(cyan("[${tab.label}]")) else gray(tab.label)
      }
    val headerBody =
      verticalLayout {
        cell(Text(title + counts + filterBadge, overflowWrap = OverflowWrap.ELLIPSES))
        cell(Text(tabs, overflowWrap = OverflowWrap.ELLIPSES))
      }
    return Panel(
      content = headerBody,
      borderType = BorderType.ROUNDED,
      borderStyle = brightBlue,
      expand = true,
    )
  }

  private fun buildTreeList(
    rows: List<TreeRow>,
    selectedIdx: Int,
    maxRows: Int,
    maxChars: Int,
  ): Widget {
    if (rows.isEmpty()) {
      return Text(yellow("No matching projects."))
    }
    val start = (selectedIdx - maxRows / 2).coerceAtLeast(0)
    val end = (start + maxRows).coerceAtMost(rows.size)
    val lines =
      (start until end).map { i ->
        val row = rows[i]
        val indent = "  ".repeat(row.depth)
        val glyph =
          when {
            row.hasChildren && row.isExpanded -> "▾ "
            row.hasChildren -> "▸ "
            else -> "• "
          }
        val suffix = if (row.hasChildren) " (${row.descendantProjectCount})" else ""
        val trimmed = truncate("$indent$glyph${row.label}$suffix", maxChars - 2)
        if (i == selectedIdx) bold(green("▶ $trimmed")) else "  $trimmed"
      }
    return Text(lines.joinToString("\n"), overflowWrap = OverflowWrap.ELLIPSES)
  }

  private fun buildInspectorPane(
    index: BuildReportIndex,
    row: TreeRow?,
    tab: InspectorTab,
    maxRows: Int,
    maxChars: Int,
  ): Widget {
    if (row == null) return Text(yellow("Select a project."))
    val project = row.project
    if (project == null) {
      val summary =
        listOf(
          bold("Folder: ") + row.id,
          bold("Projects inside: ") + "${row.descendantProjectCount}",
          "",
          gray("Press → or l to expand, ← or h to collapse."),
        )
      return Text(summary.joinToString("\n"), overflowWrap = OverflowWrap.ELLIPSES)
    }
    val lines =
      when (tab) {
        InspectorTab.OVERVIEW -> {
          overviewLines(index, project, maxRows, maxChars)
        }

        InspectorTab.DEPENDENCIES -> {
          dependencyLines(index, project, maxRows, maxChars)
        }

        InspectorTab.PLUGINS -> {
          project.plugins.take(maxRows).map { "• ${truncate(it, maxChars - 2)}" }
        }

        InspectorTab.EXTENSIONS -> {
          project.extensions.take(maxRows).map { ext ->
            val maxType = (maxChars - ext.name.length - EXT_PAD).coerceAtLeast(MIN_PROP_VALUE)
            "• ${cyan(ext.name)}: ${truncate(ext.type, maxType)}"
          }
        }

        InspectorTab.TASKS -> {
          taskLines(project, maxRows, maxChars)
        }

        InspectorTab.GRAPH -> {
          graphLines(index, project, maxRows, maxChars)
        }
      }
    return Text(lines.joinToString("\n").ifEmpty { gray("(none)") }, overflowWrap = OverflowWrap.ELLIPSES)
  }

  private fun overviewLines(
    index: BuildReportIndex,
    project: ProjectBuildReport,
    maxRows: Int,
    maxChars: Int,
  ): List<String> {
    val summary =
      "${project.plugins.size} plugins · ${project.extensions.size} ext · " +
        "${project.dependencies.size} deps · ${project.tasks.size} tasks"
    val includedDir = index.includedBuildOf(project)?.dir
    val buildDesc = if (includedDir != null) "${project.buildName} ($includedDir)" else project.buildName
    val header =
      listOf(
        bold("Group: ") + project.group + bold("   Version: ") + project.version,
        bold("Path: ") + project.qualifiedId + bold("   Local: ") + project.localPath,
        bold("Build: ") + buildDesc + bold("   Dir: ") + index.relativeDirOf(project),
        bold("Counts: ") + summary,
        "",
      )
    val props =
      project.properties.entries
        .sortedBy { it.key.lowercase() }
        .take((maxRows - header.size).coerceAtLeast(1))
        .map { (k, v) ->
          val maxVal = (maxChars - k.length - PROP_PAD).coerceAtLeast(MIN_PROP_VALUE)
          "${cyan(k)} = ${truncate(v, maxVal)}"
        }
    return header + props
  }

  private fun dependencyLines(
    index: BuildReportIndex,
    project: ProjectBuildReport,
    maxRows: Int,
    maxChars: Int,
  ): List<String> {
    val incoming = index.incomingDependenciesOf(project)
    val out = mutableListOf<String>()
    out += bold("Incoming (← ${incoming.size}):")
    incoming.take(MAX_INCOMING_ROWS).forEach { edge ->
      out += "  ← ${green(truncate(edge.fromQualifiedId, maxChars - INCOMING_PAD))} [${edge.configuration}]"
    }
    out += bold("Outgoing (→ ${project.dependencies.size}):")
    val remaining = (maxRows - out.size).coerceAtLeast(1)
    project.dependencies.take(remaining).forEach { dep ->
      val ver = if (dep.version.isNotEmpty()) ":${dep.version}" else ""
      out += "  → " + truncate("[${dep.configuration}] (${dep.kind}) ${dep.target}$ver", maxChars - EXT_PAD)
    }
    return out
  }

  private fun taskLines(
    project: ProjectBuildReport,
    maxRows: Int,
    maxChars: Int,
  ): List<String> = project.tasks.take(maxRows).map { task ->
    val grp = if (task.group.isNotEmpty()) "[${task.group}] " else ""
    val desc = task.description.ifEmpty { task.type }
    "• " + truncate("$grp${task.name} — $desc", maxChars - 2)
  }

  private fun graphLines(
    index: BuildReportIndex,
    project: ProjectBuildReport,
    maxRows: Int,
    maxChars: Int,
  ): List<String> {
    val out = mutableListOf(bold(project.qualifiedId))
    val half = ((maxRows - 1) / 2).coerceAtLeast(1)
    project.dependencies.filter { it.kind == "project" }.take(half).forEach { dep ->
      out += "  ├─→ ${cyan(truncate("${dep.target} (${dep.configuration})", maxChars - GRAPH_PAD))}"
    }
    index.incomingDependenciesOf(project).take(half).forEach { edge ->
      out += "  └─← ${green(truncate("${edge.fromQualifiedId} (${edge.configuration})", maxChars - GRAPH_PAD))}"
    }
    return out
  }

  private fun truncate(text: String, maxLen: Int): String {
    if (maxLen <= 1) return ""
    return if (text.length <= maxLen) text else text.take(maxLen - 1) + "…"
  }

  private const val CHROME_ROWS: Int = 9
  private const val MIN_BODY_ROWS: Int = 8
  private const val LEFT_PANE_PERCENT: Int = 38
  private const val PERCENT_DIVISOR: Int = 100
  private const val MIN_LEFT_WIDTH: Int = 28
  private const val MAX_LEFT_WIDTH: Int = 52
  private const val MIN_RIGHT_WIDTH: Int = 40
  private const val BORDER_PADDING: Int = 4
  private const val CELL_PADDING: Int = 4
  private const val MAX_INCOMING_ROWS: Int = 5
  private const val EXT_PAD: Int = 4
  private const val PROP_PAD: Int = 3
  private const val MIN_PROP_VALUE: Int = 10
  private const val INCOMING_PAD: Int = 16
  private const val GRAPH_PAD: Int = 6
}
