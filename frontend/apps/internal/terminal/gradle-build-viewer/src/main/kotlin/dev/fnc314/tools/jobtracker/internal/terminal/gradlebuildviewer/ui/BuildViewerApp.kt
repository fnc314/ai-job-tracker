package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.ui

import com.github.ajalt.mordant.rendering.TextColors.brightBlue
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.magenta
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.terminal.Terminal
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.BuildReportIndex
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.ProjectBuildReport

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
  var running: Boolean = true,
)

/**
 * Interactive Vim-like terminal viewer for a [BuildReportIndex].
 *
 * Supports `j`/`k` navigation, `1`-`6` tab switching, `/` search filtering,
 * `r` live HTTP reload, and `q` to quit.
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
   * Launches the interactive Vim-like terminal loop.
   *
   * @param initialIndex Initial [BuildReportIndex].
   * @param initialFilter Optional initial project filter.
   */
  public fun runInteractive(initialIndex: BuildReportIndex, initialFilter: String = "") {
    val state = ViewerState(index = initialIndex, filter = initialFilter)
    val sttySaved = runStty("-g")
    runStty("raw -echo")
    try {
      while (state.running) {
        val visible = state.index.filterProjects(state.filter)
        state.selectedIdx = if (visible.isNotEmpty()) state.selectedIdx.coerceIn(0, visible.lastIndex) else 0
        renderScreen(state.index, visible, state.selectedIdx, state.activeTab, state.filter)
        val ch = System.`in`.read()
        if (ch == -1) break
        handleKey(ch.toChar(), state, visible.lastIndex, sttySaved)
      }
    } finally {
      runStty(sttySaved ?: "sane")
      terminal.print("\u001B[0m\n")
    }
  }

  private fun handleKey(
    key: Char,
    state: ViewerState,
    lastIndex: Int,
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

      'g' -> {
        state.selectedIdx = 0
      }

      'G' -> {
        if (lastIndex >= 0) state.selectedIdx = lastIndex
      }

      '\t' -> {
        state.activeTab = InspectorTab.entries[(state.activeTab.ordinal + 1) % InspectorTab.entries.size]
      }

      'r' -> {
        state.index = reloader()
      }

      '/' -> {
        runStty(sttySaved ?: "sane")
        terminal.print("\nFilter projects (blank to clear): ")
        state.filter = readlnOrNull().orEmpty().trim()
        state.selectedIdx = 0
        runStty("raw -echo")
      }
    }
  }

  private fun renderScreen(
    index: BuildReportIndex,
    visible: List<ProjectBuildReport>,
    selectedIdx: Int,
    activeTab: InspectorTab,
    filter: String,
  ) {
    terminal.print("\u001B[2J\u001B[H")
    val header =
      bold(brightBlue("Gradle Build Viewer — ${index.report.workspaceName}")) +
        gray("  (${index.projectsByBuild.size} builds, ${visible.size}/${index.allProjects.size} projects)")
    terminal.println(header)
    val tabsLine =
      InspectorTab.entries.joinToString("  ") { tab ->
        if (tab == activeTab) bold(cyan("[${tab.label}]")) else gray(tab.label)
      }
    terminal.println(tabsLine)
    if (filter.isNotEmpty()) {
      terminal.println(yellow("Filter: /$filter"))
    }
    terminal.println(gray("-".repeat(HEADER_RULE_WIDTH)))

    val selected = visible.getOrNull(selectedIdx)
    val windowStart = (selectedIdx - TREE_WINDOW_HALF).coerceAtLeast(0)
    val windowEnd = (windowStart + TREE_WINDOW_SIZE).coerceAtMost(visible.size)
    terminal.println(bold("Projects (j/k navigate, / filter, 1-6 tabs, r reload, q quit):"))
    for (i in windowStart until windowEnd) {
      val p = visible[i]
      val prefix = if (i == selectedIdx) bold(green("▶ ")) else "  "
      val line = "${p.buildName}${p.path} (${p.version})"
      terminal.println(prefix + if (i == selectedIdx) bold(line) else line)
    }

    terminal.println(gray("-".repeat(HEADER_RULE_WIDTH)))
    if (selected != null) {
      renderInspector(index, selected, activeTab)
    } else {
      terminal.println(yellow("No projects match filter '$filter'."))
    }
  }

  private fun renderInspector(
    index: BuildReportIndex,
    project: ProjectBuildReport,
    tab: InspectorTab,
  ) {
    terminal.println(bold(magenta("${project.qualifiedId} — ${tab.label}")))
    when (tab) {
      InspectorTab.OVERVIEW -> {
        renderOverview(project)
      }

      InspectorTab.DEPENDENCIES -> {
        renderDependencies(index, project)
      }

      InspectorTab.PLUGINS -> {
        project.plugins.take(MAX_PREVIEW_ROWS).forEach { terminal.println("  • $it") }
      }

      InspectorTab.EXTENSIONS -> {
        project.extensions.take(MAX_PREVIEW_ROWS).forEach { ext ->
          terminal.println("  • ${cyan(ext.name)}: ${ext.type}")
        }
      }

      InspectorTab.TASKS -> {
        renderTasks(project)
      }

      InspectorTab.GRAPH -> {
        renderGraph(index, project)
      }
    }
  }

  private fun renderOverview(project: ProjectBuildReport) {
    terminal.println("  Group: ${project.group}  |  Version: ${project.version}  |  Dir: ${project.projectDir}")
    val counts =
      "  Counts: ${project.plugins.size} plugins, ${project.extensions.size} extensions, " +
        "${project.dependencies.size} deps, ${project.tasks.size} tasks"
    terminal.println(counts)
    project.properties.entries.take(MAX_PREVIEW_ROWS).forEach { (k, v) ->
      terminal.println("  ${cyan(k)} = $v")
    }
  }

  private fun renderDependencies(index: BuildReportIndex, project: ProjectBuildReport) {
    val incoming = index.incomingDependenciesOf(project)
    terminal.println(bold("  Incoming (← ${incoming.size}):"))
    incoming.take(MAX_INCOMING_ROWS).forEach { edge ->
      terminal.println("    ← ${green(edge.fromQualifiedId)} [${edge.configuration}]")
    }
    terminal.println(bold("  Outgoing (→ ${project.dependencies.size}):"))
    project.dependencies.take(MAX_PREVIEW_ROWS).forEach { dep ->
      val ver = if (dep.version.isNotEmpty()) ":${dep.version}" else ""
      terminal.println("    → [${dep.configuration}] (${dep.kind}) ${dep.target}$ver")
    }
  }

  private fun renderTasks(project: ProjectBuildReport) {
    project.tasks.take(MAX_PREVIEW_ROWS).forEach { task ->
      val grp = if (task.group.isNotEmpty()) "[${task.group}] " else ""
      terminal.println("  • $grp${green(task.name)} — ${task.description.ifEmpty { task.type }}")
    }
  }

  private fun renderGraph(index: BuildReportIndex, project: ProjectBuildReport) {
    val projectDeps = project.dependencies.filter { it.kind == "project" }
    val incoming = index.incomingDependenciesOf(project)
    terminal.println("  ${bold(project.qualifiedId)}")
    projectDeps.take(MAX_GRAPH_ROWS).forEach { dep ->
      terminal.println("    ├─→ ${cyan(dep.target)} (${dep.configuration})")
    }
    incoming.take(MAX_GRAPH_ROWS).forEach { edge ->
      terminal.println("    └─← ${green(edge.fromQualifiedId)} (${edge.configuration})")
    }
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
    private const val HEADER_RULE_WIDTH: Int = 88
    private const val TREE_WINDOW_SIZE: Int = 10
    private const val TREE_WINDOW_HALF: Int = 4
    private const val MAX_PREVIEW_ROWS: Int = 18
    private const val MAX_INCOMING_ROWS: Int = 8
    private const val MAX_GRAPH_ROWS: Int = 10
  }
}
