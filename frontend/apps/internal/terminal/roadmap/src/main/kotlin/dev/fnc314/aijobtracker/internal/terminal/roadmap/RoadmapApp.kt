package dev.fnc314.aijobtracker.internal.terminal.roadmap

import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.rendering.TextStyles.dim
import com.github.ajalt.mordant.terminal.Terminal
import java.io.File

/** Interactive terminal application for viewing and editing `ROADMAP.md` items. */
internal object RoadmapApp {
  private const val STATUS_BAR_MAX_WIDTH = 80

  private val t: Terminal = Terminal()
  private val repoRoot: File by lazy { findRepoRoot() }
  private val roadmapFile: File by lazy { File(repoRoot, "ROADMAP.md") }
  private val plansReadme: File by lazy { File(repoRoot, ".agents/plans/README.md") }

  /** Mutable navigation state tracking loaded roadmap items, active view, and cursor selection. */
  private class NavigationState(
    /** Currently loaded active roadmap items. */
    internal var items: List<RoadmapItem>,
    /** Active screen identifier (`list`, `detail`, `add`, or `exit`). */
    internal var currentView: String,
    /** Currently inspected roadmap item, or `null` when none is selected. */
    internal var selectedItem: RoadmapItem?,
    /** Zero-based cursor index in the list view. */
    internal var selectedIndex: Int,
  )

  private fun findRepoRoot(): File {
    var cur: File? = File(".").canonicalFile
    while (cur != null) {
      if (File(cur, "mise.toml").exists() || File(cur, "settings.gradle.kts").exists()) {
        return cur
      }
      cur = cur.parentFile
    }
    return File(".").canonicalFile
  }

  /** Launches the interactive roadmap TUI using optional command-line [args]. */
  internal fun run(args: Array<String>) {
    if (!roadmapFile.exists()) {
      t.println(red("ROADMAP.md not found. Nothing to manage."))
      return
    }

    val initialItems = reloadItems()
    val initialNav = resolveInitialNavigation(args, initialItems) ?: return
    val termWidth = RoadmapTerminalInput.getTerminalWidth()

    print("\u001b[2J\u001b[H")
    print("\u001b[?25l")
    val session = RoadmapTerminalInput.enterRawSession(t)
    try {
      runNavigationLoop(session, initialNav, termWidth)
    } finally {
      print("\u001b[?25h")
      session.restore()
    }
  }

  private fun reloadItems(): List<RoadmapItem> = RoadmapParser.parse(roadmapFile, plansReadme.takeIf { it.exists() })

  private fun resolveInitialNavigation(args: Array<String>, items: List<RoadmapItem>): NavigationState? {
    if (args.size >= 2 && (args[0].equals("i", ignoreCase = true) || args[0].equals("e", ignoreCase = true))) {
      val found = items.find { it.id.equals(args[1], ignoreCase = true) }
      if (found == null) {
        t.println(red("Item not found: ${args[1]}"))
        return null
      }
      return NavigationState(
        items = items,
        currentView = "detail",
        selectedItem = found,
        selectedIndex = items.indexOf(found),
      )
    }
    return NavigationState(items = items, currentView = "list", selectedItem = null, selectedIndex = 0)
  }

  private fun runNavigationLoop(
    session: RoadmapTerminalInput.RawSession,
    nav: NavigationState,
    termWidth: Int,
  ) {
    var running = true
    while (running) {
      print("\u001b[2J\u001b[H")
      renderFullScreenHeader(nav.currentView, nav.items.size, termWidth)

      when (nav.currentView) {
        "list" -> running = stepListView(session, nav)
        "detail" -> running = stepDetailView(session, nav)
        "add" -> stepAddView(session, nav)
        "exit" -> running = false
      }

      if (running) {
        renderFullScreenStatusBar(nav.currentView, termWidth)
        System.out.flush()
      } else {
        print("\u001b[?25h")
        t.println()
        t.println(dim("Goodbye!"))
      }
    }
  }

  private fun stepListView(session: RoadmapTerminalInput.RawSession, nav: NavigationState): Boolean {
    val outcome = RoadmapListView.renderListView(t, session, roadmapFile, nav.items, nav.selectedIndex)
    nav.selectedIndex = outcome.selectedIndex
    nav.selectedItem = outcome.selectedItem
    if (outcome.nextView == "exit") {
      return false
    }
    nav.currentView = outcome.nextView
    return true
  }

  private fun stepDetailView(session: RoadmapTerminalInput.RawSession, nav: NavigationState): Boolean {
    val current = nav.selectedItem
    if (current == null) {
      nav.currentView = "list"
      return true
    }
    val next = RoadmapDetailView.renderDetailView(t, session, repoRoot, roadmapFile, current)
    if (next == "exit") {
      return false
    }
    if (next == "updated") {
      nav.items = reloadItems()
    }
    nav.currentView = if (next == "updated" || next == "back") {
      "list"
    } else {
      next
    }
    return true
  }

  private fun stepAddView(session: RoadmapTerminalInput.RawSession, nav: NavigationState) {
    val added = RoadmapFormViews.renderAddForm(t, session, roadmapFile, nav.items)
    if (added != null) {
      nav.items = reloadItems()
    }
    nav.currentView = "list"
  }

  private fun renderFullScreenHeader(
    currentView: String,
    itemCount: Int,
    width: Int,
  ) {
    val viewLabel = when (currentView) {
      "list" -> "List"
      "detail" -> "Detail"
      "add" -> "Add"
      else -> "Unknown"
    }
    val barContent = "${bold(cyan("★ Roadmap Manager ★"))} ${dim("Items: $itemCount | View: $viewLabel")}"
    t.println(barContent.padEnd(width, '─'))
    t.println()
  }

  private fun renderFullScreenStatusBar(currentView: String, width: Int) {
    t.println()
    val hints = when (currentView) {
      "list" -> {
        dim("↑/↓ navigate • Enter inspect • + add • clear freeze • q quit • Tab complete ID")
      }

      "detail" -> {
        dim(
          "e: show edit menu • s/c/p/k/m/t edit • o/g/a/n/l multiline • t: ↑/↓ ±1% Shift±10% Opt±5% • b back • q quit",
        )
      }

      "add" -> {
        dim("Fill fields • Esc cancel")
      }

      else -> {
        dim("")
      }
    }
    t.println("─".repeat(width.coerceAtMost(STATUS_BAR_MAX_WIDTH)))
    t.println(hints)
  }
}
