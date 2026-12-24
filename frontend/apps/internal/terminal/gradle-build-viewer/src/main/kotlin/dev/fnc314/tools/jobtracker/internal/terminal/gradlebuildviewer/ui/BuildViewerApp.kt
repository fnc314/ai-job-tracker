package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.ui

import com.github.ajalt.mordant.rendering.TextColors.brightBlue
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.terminal.Terminal
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.BuildReportIndex
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.TreeRow

/**
 * Available analytical inspector tabs in the right-hand pane.
 *
 * @property label Short display label shown in the tab header.
 */
public enum class InspectorTab(public val label: String) {
  /** Project coordinates, version, directory, and properties. */
  OVERVIEW("1:Overview"),

  /** Outgoing (`->`) and incoming (`<-`) project & external dependencies. */
  DEPENDENCIES("2:Deps"),

  /** Applied Gradle plugins. */
  PLUGINS("3:Plugins"),

  /** Configured Gradle extensions. */
  EXTENSIONS("4:Extensions"),

  /** Registered Gradle tasks grouped by task group. */
  TASKS("5:Tasks"),

  /** ASCII dependency & reverse-impact tree. */
  GRAPH("6:Graph"),
}

private class ViewerState(
  var index: BuildReportIndex,
  var filter: String = "",
  var selectedIdx: Int = 0,
  var activeTab: InspectorTab = InspectorTab.OVERVIEW,
  val expandedIds: MutableSet<String> = mutableSetOf(),
  var running: Boolean = true,
)

/**
 * Interactive Vim-like terminal viewer for a [BuildReportIndex].
 *
 * Renders a full-screen Mordant split-pane layout (`Panel` + `table`) inside the
 * terminal alternate screen buffer with `↑/↓`/`j/k` navigation, `←/→`/`1`-`6` tabs,
 * `/` search filtering, `r` live HTTP reload, and `q`/`Esc` to quit.
 */
public class BuildViewerApp(
  private val terminal: Terminal = Terminal(),
  private val reloader: () -> BuildReportIndex,
) {
  /**
   * Prints a concise non-interactive summary of [index] to [terminal].
   *
   * @param index Indexed workspace build report.
   */
  public fun printSummary(index: BuildReportIndex) {
    terminal.println(bold(brightBlue("Gradle Workspace: ${index.report.workspaceName}")))
    terminal.println("Included builds: ${index.projectsByBuild.size} | Projects: ${index.allProjects.size}")
    for ((buildName, projects) in index.projectsByBuild) {
      val taskCount = projects.sumOf { it.tasks.size }
      val depCount = projects.sumOf { it.dependencies.size }
      terminal.println("  ${cyan(buildName)} — ${projects.size} projects, $depCount deps, $taskCount tasks")
    }
  }

  /**
   * Launches the interactive Vim-like terminal loop in the alternate screen buffer.
   *
   * @param initialIndex Initial [BuildReportIndex].
   * @param initialFilter Optional initial project filter.
   */
  public fun runInteractive(initialIndex: BuildReportIndex, initialFilter: String = "") {
    val state = ViewerState(index = initialIndex, filter = initialFilter)
    val sttySaved = runStty("-g")
    runStty("-icanon -echo min 1 time 0")
    writeRaw("\u001B[?1049h\u001B[?25l")
    try {
      while (state.running) {
        val rows = state.index.buildVisibleTree(state.filter, state.expandedIds)
        state.selectedIdx = if (rows.isNotEmpty()) state.selectedIdx.coerceIn(0, rows.lastIndex) else 0
        renderFrame(state.index, rows, state.selectedIdx, state.activeTab, state.filter)
        val key = readKey() ?: break
        handleKey(key, state, rows, sttySaved)
      }
    } finally {
      writeRaw("\u001B[?25h\u001B[?1049l\u001B[0m")
      runStty(sttySaved ?: "sane")
    }
  }

  private fun renderFrame(
    index: BuildReportIndex,
    rows: List<TreeRow>,
    selectedIdx: Int,
    activeTab: InspectorTab,
    filter: String,
  ) {
    val width = terminal.size.width.coerceAtLeast(DEFAULT_WIDTH)
    val height = terminal.size.height.coerceAtLeast(DEFAULT_HEIGHT)
    val widget = BuildViewerRenderer.buildLayout(index, rows, selectedIdx, activeTab, filter, width, height)
    val rendered = terminal.render(widget)
    writeRaw("\u001B[H$rendered\u001B[J")
  }

  private fun readKey(): Char? {
    val first = System.`in`.read()
    if (first == -1) return null
    if (first == ESC_CHAR) {
      val second = System.`in`.read()
      if (second == '['.code) {
        return when (System.`in`.read().toChar()) {
          'A' -> 'k'
          'B' -> 'j'
          'C' -> 'l'
          'D' -> 'h'
          'Z' -> BACKTAB_CHAR
          else -> '\u0000'
        }
      }
      return 'q'
    }
    return first.toChar()
  }

  private fun handleKey(
    key: Char,
    state: ViewerState,
    rows: List<TreeRow>,
    sttySaved: String?,
  ) {
    val tabByDigit =
      mapOf(
        '1' to InspectorTab.OVERVIEW,
        '2' to InspectorTab.DEPENDENCIES,
        '3' to InspectorTab.PLUGINS,
        '4' to InspectorTab.EXTENSIONS,
        '5' to InspectorTab.TASKS,
        '6' to InspectorTab.GRAPH,
      )
    tabByDigit[key]?.let {
      state.activeTab = it
      return
    }
    val lastIndex = rows.lastIndex
    val currentRow = rows.getOrNull(state.selectedIdx)
    when (key) {
      'q', 'Q' -> {
        state.running = false
      }

      'j' -> {
        if (lastIndex >= 0) state.selectedIdx = (state.selectedIdx + 1).coerceAtMost(lastIndex)
      }

      'k' -> {
        if (lastIndex >= 0) state.selectedIdx = (state.selectedIdx - 1).coerceAtLeast(0)
      }

      'l', '\r', '\n' -> {
        expandNode(currentRow, state, lastIndex)
      }

      'h' -> {
        collapseNode(currentRow, rows, state)
      }

      'g' -> {
        state.selectedIdx = 0
      }

      'G' -> {
        if (lastIndex >= 0) state.selectedIdx = lastIndex
      }

      '\t' -> {
        state.activeTab = InspectorTab.entries[(state.activeTab.ordinal + 1) % InspectorTab.entries.size]
      }

      BACKTAB_CHAR -> {
        val count = InspectorTab.entries.size
        state.activeTab = InspectorTab.entries[(state.activeTab.ordinal - 1 + count) % count]
      }

      'r' -> {
        state.index = reloader()
      }

      '/' -> {
        promptFilter(state, sttySaved)
      }
    }
  }

  private fun promptFilter(state: ViewerState, sttySaved: String?) {
    writeRaw("\u001B[?25h")
    runStty(sttySaved ?: "sane")
    writeRaw("\nFilter projects (blank to clear): ")
    state.filter = readlnOrNull().orEmpty().trim()
    state.selectedIdx = 0
    runStty("-icanon -echo min 1 time 0")
    writeRaw("\u001B[?25l")
  }

  private fun expandNode(
    row: TreeRow?,
    state: ViewerState,
    lastIndex: Int,
  ) {
    if (row == null || !row.hasChildren) return
    if (!row.isExpanded) {
      state.expandedIds += row.id
    } else if (state.selectedIdx < lastIndex) {
      state.selectedIdx += 1
    }
  }

  private fun collapseNode(
    row: TreeRow?,
    rows: List<TreeRow>,
    state: ViewerState,
  ) {
    if (row == null) return
    if (row.hasChildren && row.isExpanded) {
      state.expandedIds -= row.id
    } else if (row.parentId != null) {
      val parentIdx = rows.indexOfFirst { it.id == row.parentId }
      if (parentIdx >= 0) state.selectedIdx = parentIdx
    }
  }

  private fun writeRaw(seq: String) {
    System.out.print(seq)
    System.out.flush()
  }

  private fun runStty(args: String): String? = runCatching {
    val proc =
      ProcessBuilder("sh", "-c", "stty $args < /dev/tty")
        .redirectErrorStream(true)
        .start()
    val out = proc.inputStream.bufferedReader().readText().trim()
    proc.waitFor()
    out.ifEmpty { null }
  }.getOrNull()

  private companion object {
    private const val ESC_CHAR: Int = 27
    private const val BACKTAB_CHAR: Char = '\u0019'
    private const val DEFAULT_WIDTH: Int = 100
    private const val DEFAULT_HEIGHT: Int = 28
  }
}
