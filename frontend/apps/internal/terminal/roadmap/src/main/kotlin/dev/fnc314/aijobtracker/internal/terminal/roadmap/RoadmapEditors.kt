package dev.fnc314.aijobtracker.internal.terminal.roadmap

import com.github.ajalt.mordant.rendering.TextColors.brightBlue
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.rendering.TextStyles.dim
import com.github.ajalt.mordant.terminal.Terminal
import com.github.ajalt.mordant.widgets.Panel
import java.io.File

/** Interactive single-field editors and quick status actions for roadmap items. */
internal object RoadmapEditors {
  private const val COMPLETION_MIN = 0
  private const val COMPLETION_MAX = 100
  private const val COMPLETION_STEP_TEN = 10
  private const val COMPLETION_STEP_FIVE = 5
  private const val MAX_COMPLEXITY = 5
  private const val COMPLEXITY_OPTION_COUNT = 6

  /** Prompts the user to update the criticality of [item] in [roadmapFile]. */
  internal fun updateCriticality(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
  ) {
    val options = listOf("PIVOTAL", "HIGH", "MEDIUM", "LOW", "NOT_SET")
    updateEnumField(
      t,
      session,
      roadmapFile,
      item,
      "criticality",
      "Criticality",
      options,
      item.criticality.uppercase(),
    )
  }

  /** Prompts the user to update the priority of [item] in [roadmapFile]. */
  internal fun updatePriority(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
  ) {
    val options = listOf("CRITICAL", "HIGH", "MEDIUM", "LOW", "NOT_SET")
    updateEnumField(t, session, roadmapFile, item, "priority", "Priority", options, item.priority.uppercase())
  }

  /** Prompts the user to update the status of [item] in [roadmapFile]. */
  internal fun updateStatus(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
  ) {
    val options = listOf("OPEN", "IN_PROGRESS", "DONE", "CANCELLED")
    val labels = listOf("1=OPEN", "2=IN_PROGRESS", "3=DONE", "4=CANCELLED")
    updateEnumFieldWithAlias(t, session, roadmapFile, item, "Status", "Status", options, item.status, labels)
  }

  private fun updateEnumField(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
    fieldKey: String,
    fieldName: String,
    options: List<String>,
    currentValue: String,
  ) {
    t.println()
    t.println("Current $fieldName: ${bold(currentValue)}")
    t.println("Options: ${options.joinToString(", ")}")
    t.println(yellow("Press Tab to cycle through options"))

    var currentIndex = options.indexOf(currentValue)
    while (true) {
      t.print(brightBlue("New $fieldName (Tab to cycle): "))
      val input = RoadmapTerminalInput.readInputLineWithTab(t, session, options, currentIndex) { selectedIdx ->
        currentIndex = selectedIdx
        options[selectedIdx]
      }
      when {
        input == "exit" -> {
          return
        }

        input == "escape" || input.isEmpty() -> {
          t.println(
            yellow(
              if (input.isEmpty()) {
                "Empty value. Cancelled."
              } else {
                "Cancelled."
              },
            ),
          )
          return
        }

        input.uppercase() in options -> {
          RoadmapWriter.updateField(roadmapFile, item.id, fieldKey, input.uppercase())
          t.println(green("✔ Updated $fieldName to ${input.uppercase()}"))
          return
        }

        else -> {
          t.println(red("Invalid $fieldName. Options: ${options.joinToString(", ")}"))
        }
      }
    }
  }

  private fun updateEnumFieldWithAlias(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
    fieldKey: String,
    fieldName: String,
    options: List<String>,
    currentValue: String,
    labels: List<String>,
  ) {
    t.println()
    t.println("Current $fieldName: ${bold(currentValue)}")
    t.println("Options: ${labels.joinToString(", ")}")
    t.println(yellow("Press Tab to cycle through options"))

    var currentIndex = options.indexOf(currentValue.uppercase())
    while (true) {
      t.print(brightBlue("New $fieldName (Tab to cycle): "))
      val input = RoadmapTerminalInput.readInputLineWithTab(t, session, options, currentIndex) { selectedIdx ->
        currentIndex = selectedIdx
        options[selectedIdx]
      }
      when {
        input == "exit" -> {
          return
        }

        input == "escape" || input.isEmpty() -> {
          t.println(
            yellow(
              if (input.isEmpty()) {
                "Empty value. Cancelled."
              } else {
                "Cancelled."
              },
            ),
          )
          return
        }

        input.uppercase() in options -> {
          val status = input.uppercase()
          RoadmapWriter.updateField(roadmapFile, item.id, fieldKey, status)
          RoadmapWriter.appendChangelog(
            roadmapFile,
            item.id,
            "$fieldName changed",
            "$fieldName: $currentValue → $status",
          )
          t.println(green("✔ Updated $fieldName to $status"))
          return
        }

        else -> {
          t.println(red("Invalid $fieldName. Options: ${labels.joinToString(", ")}"))
        }
      }
    }
  }

  /** Prompts the user to adjust the completion percentage of [item] in [roadmapFile]. */
  internal fun updateCompletion(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
  ) {
    printCompletionInstructions(t, item)
    var value = item.completionPercent
    var editing = true
    while (editing) {
      t.print(brightBlue("Completion %: ") + cyan(bold(String.format("%3d%%", value))) + " > ")
      val key = RoadmapTerminalInput.readKey(session)
      val stepDelta = completionDeltaForKey(key)
      when {
        stepDelta != null -> {
          value = (value + stepDelta).coerceIn(COMPLETION_MIN, COMPLETION_MAX)
          printCompletionStep(t, value, stepDelta)
        }

        key == "enter" -> {
          saveCompletion(t, roadmapFile, item, value, item.completionPercent)
          editing = false
        }

        key == "escape" || key == "ctrl_c" -> {
          if (key == "escape") {
            t.println(yellow("Cancelled."))
          }
          editing = false
        }

        key.length == 1 && key.toIntOrNull() != null -> {
          val parsed = readDirectCompletionPercent(t, session, key) ?: return
          value = parsed
        }

        key.length == 1 -> {
          t.println()
          t.println(red("Invalid input: '$key' — only digits, arrow keys, or Enter accepted."))
        }
      }
    }
  }

  private fun printCompletionInstructions(t: Terminal, item: RoadmapItem) {
    t.println()
    t.println("Current completion: ${bold(cyan("${item.completionPercent}%"))}")
    t.println("Note: Setting 100% will auto-mark status as DONE")
    t.println()
    t.println("  ↑/↓ : ±1%  |  Shift+↑/↓ : ±10%  |  Opt+↑/↓ : ±5%")
    t.println("  Type number and press Enter for exact value")
    t.println("  Esc to cancel")
    t.println()
  }

  private fun completionDeltaForKey(key: String): Int? = when (key) {
    "up" -> 1
    "down" -> -1
    "shift_up" -> COMPLETION_STEP_TEN
    "shift_down" -> -COMPLETION_STEP_TEN
    "opt_up" -> COMPLETION_STEP_FIVE
    "opt_down" -> -COMPLETION_STEP_FIVE
    else -> null
  }

  private fun printCompletionStep(
    t: Terminal,
    value: Int,
    delta: Int,
  ) {
    val formatted = String.format("%3d%%", value)
    when (kotlin.math.abs(delta)) {
      COMPLETION_STEP_TEN -> {
        t.println(
          yellow(
            bold(
              "$formatted (${if (delta > 0) {
                "+10"
              } else {
                "-10"
              } })",
            ),
          ),
        )
      }

      COMPLETION_STEP_FIVE -> {
        t.println(
          green(
            bold(
              "$formatted (${if (delta > 0) {
                "+5"
              } else {
                "-5"
              } })",
            ),
          ),
        )
      }

      else -> {
        t.println(cyan(bold(formatted)))
      }
    }
  }

  private fun readDirectCompletionPercent(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    firstDigit: String,
  ): Int? {
    val rest = RoadmapTerminalInput.readNumericLine(t, session)
    if (rest == "exit") {
      return null
    }
    val num = (firstDigit + rest).toIntOrNull()
    if (num != null && num in COMPLETION_MIN..COMPLETION_MAX) {
      t.println(cyan(bold(String.format("%3d%%", num))))
      return num
    }
    t.println(red("Invalid percentage. Must be 0-100."))
    return null
  }

  private fun saveCompletion(
    t: Terminal,
    roadmapFile: File,
    item: RoadmapItem,
    newValue: Int,
    oldValue: Int,
  ) {
    RoadmapWriter.updateField(roadmapFile, item.id, "Completion %", "$newValue")
    if (newValue == COMPLETION_MAX) {
      RoadmapWriter.updateField(roadmapFile, item.id, "Status", "DONE")
      RoadmapWriter.appendChangelog(
        roadmapFile,
        item.id,
        "Completed",
        "Completion reached 100%, status auto-set to DONE",
      )
      t.println(green("✔ Completion set to 100%, status auto-marked as DONE"))
    } else {
      RoadmapWriter.appendChangelog(
        roadmapFile,
        item.id,
        "Completion updated",
        "Completion: $oldValue% → $newValue%",
      )
      t.println(green("✔ Updated completion to $newValue%"))
    }
  }

  /** Prompts the user to update the complexity score (0-5) of [item] in [roadmapFile]. */
  internal fun updateComplexity(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
  ) {
    val options = listOf("0 — Unknown", "1 — Trivial", "2 — Simple", "3 — Moderate", "4 — Complex", "5 — Critical")
    t.println()
    t.println("Current complexity: ${item.complexity} — ${RoadmapFormatting.complexityLabel(item.complexity)}")
    t.println("Options: ${options.joinToString(", ")}")
    t.println(yellow("Press Tab to cycle through options"))

    var currentIndex = if (item.complexity in 0..MAX_COMPLEXITY) {
      item.complexity
    } else {
      0
    }
    while (true) {
      t.print(brightBlue("New Complexity (0-5, Tab to cycle): "))
      val key = RoadmapTerminalInput.readKey(session)
      when {
        key == "tab" -> {
          currentIndex = (currentIndex + 1) % COMPLEXITY_OPTION_COUNT
          val label = RoadmapFormatting.complexityLabel(currentIndex)
          t.println()
          t.print(brightBlue("New Complexity (0-5, Tab to cycle): " + cyan(bold("$currentIndex — $label"))))
        }

        key == "enter" -> {
          val label = RoadmapFormatting.complexityLabel(currentIndex)
          RoadmapWriter.updateField(roadmapFile, item.id, "Complexity", "$currentIndex — $label")
          t.println()
          t.println(green("✔ Updated complexity to $currentIndex — $label"))
          return
        }

        key == "escape" || key == "ctrl_c" -> {
          if (key == "escape") {
            t.println(yellow("Cancelled."))
          }
          return
        }

        key.length == 1 && applyComplexityDigit(t, roadmapFile, item, key) -> {
          return
        }
      }
    }
  }

  private fun applyComplexityDigit(
    t: Terminal,
    roadmapFile: File,
    item: RoadmapItem,
    key: String,
  ): Boolean {
    val num = key.toIntOrNull()
    return when {
      num != null && num in 0..MAX_COMPLEXITY -> {
        val label = RoadmapFormatting.complexityLabel(num)
        RoadmapWriter.updateField(roadmapFile, item.id, "Complexity", "$num — $label")
        t.println()
        t.println(green("✔ Updated complexity to $num — $label"))
        true
      }

      key.matches(Regex("[a-zA-Z]")) -> {
        t.println(red("Invalid: letters not allowed. Must be a digit 0-5."))
        false
      }

      else -> {
        t.println(red("Invalid complexity. Must be 0-5."))
        false
      }
    }
  }

  /** Prompts the user to replace the short description of [item] in [roadmapFile]. */
  internal fun updateShortDesc(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
  ) {
    t.println()
    t.println("Current: ${item.shortDesc}")
    while (true) {
      t.print(brightBlue("New Short Description (Esc to cancel): "))
      val value = RoadmapTerminalInput.readSingleLine(t, session)
      when {
        value == "exit" -> {
          return
        }

        value == "escape" -> {
          t.println(yellow("Cancelled."))
          return
        }

        value.isBlank() -> {
          t.println(red("Short description cannot be empty."))
        }

        else -> {
          RoadmapWriter.updateField(roadmapFile, item.id, "Short Desc", value)
          t.println(green("✔ Updated Short Desc"))
          return
        }
      }
    }
  }

  /** Marks [item] as `DONE` with 100% completion and records a changelog entry in [roadmapFile]. */
  internal fun markComplete(
    t: Terminal,
    roadmapFile: File,
    item: RoadmapItem,
  ) {
    RoadmapWriter.updateField(roadmapFile, item.id, "status", "DONE")
    RoadmapWriter.updateField(roadmapFile, item.id, "completion", "100")
    RoadmapWriter.appendChangelog(
      roadmapFile,
      item.id,
      "Marked complete",
      "Status changed to DONE, completion 100%",
    )
    t.println(green("✔ Marked ${item.id} as complete"))
  }

  /** Marks [item] as `CANCELLED` and records a changelog entry in [roadmapFile]. */
  internal fun markCancelled(
    t: Terminal,
    roadmapFile: File,
    item: RoadmapItem,
  ) {
    RoadmapWriter.updateField(roadmapFile, item.id, "status", "CANCELLED")
    RoadmapWriter.appendChangelog(roadmapFile, item.id, "Marked cancelled", "Status changed to CANCELLED")
    t.println(yellow("✔ Marked ${item.id} as cancelled"))
  }
}

/** Interactive full-screen multi-line editor and file importer for roadmap text sections. */
internal object RoadmapMultiLineEditor {
  private const val HEADER_FOOTER_RESERVED_LINES = 6
  private const val CURSOR_CONTEXT_OFFSET = 3
  private const val LINE_NUMBER_PAD_WIDTH = 4

  /** Prompts the user to edit or import a multi-line section ([fieldKey]) of [item]. */
  internal fun updateMultiLineField(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    repoRoot: File,
    roadmapFile: File,
    item: RoadmapItem,
    fieldKey: String,
    fieldName: String,
  ) {
    printCurrentMultiLineHeader(t, item, fieldKey, fieldName)
    t.print(brightBlue("> "))
    val firstKey = RoadmapTerminalInput.readKey(session)

    when {
      firstKey == "escape" -> {
        t.println(yellow("Cancelled."))
      }

      firstKey == "ctrl_d" -> {
        t.println(yellow("Empty content. Cancelled."))
      }

      firstKey == "@" -> {
        importMultiLineFromFile(t, session, repoRoot, roadmapFile, item, fieldKey)
      }

      firstKey.length == 1 -> {
        val firstLine = firstKey + RoadmapTerminalInput.readSingleLine(t, session)
        if (firstLine.trim().uppercase() == "END") {
          t.println(yellow("Empty content. Cancelled."))
        } else {
          saveEditedLines(t, session, roadmapFile, item, fieldKey, mutableListOf(firstLine))
        }
      }

      else -> {
        saveEditedLines(t, session, roadmapFile, item, fieldKey, mutableListOf(""))
      }
    }
  }

  private fun printCurrentMultiLineHeader(
    t: Terminal,
    item: RoadmapItem,
    fieldKey: String,
    fieldName: String,
  ) {
    t.println()
    t.println("Current $fieldKey:")
    val currentValue = when (fieldName) {
      "objective" -> item.objective
      "scope" -> item.scope
      "acceptanceCriteria" -> item.acceptanceCriteria
      "notes" -> item.notes
      "dependencies" -> item.dependencies
      else -> ""
    }
    if (currentValue.isNotBlank() && currentValue != "None") {
      t.println(dim("---"))
      t.println(currentValue)
      t.println(dim("---"))
    }
    t.println()
    t.println(yellow("Options:"))
    t.println("  Type content directly (↑/↓ navigate lines, ←/→ cursor, Esc cancel, Ctrl+D finish)")
    t.println("  Or start with @<path> to import from a file")
    t.println("  Or type END on first line to clear")
    t.println()
  }

  private fun importMultiLineFromFile(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    repoRoot: File,
    roadmapFile: File,
    item: RoadmapItem,
    fieldKey: String,
  ) {
    val filePath = RoadmapTerminalInput.readSingleLine(t, session).trim()
    val file = if (filePath.startsWith("/")) {
      File(filePath)
    } else {
      File(repoRoot, filePath)
    }
    if (!file.exists()) {
      t.println(red("File not found: $filePath"))
      return
    }
    val content = file.readText()
    t.println()
    t.println(green("Found file: $filePath (${content.lines().size} lines, ${content.length} chars)"))
    t.print(brightBlue("Import? [y/N]: "))
    val confirmKey = RoadmapTerminalInput.readKey(session)
    t.println()
    if (confirmKey.lowercase() == "y") {
      RoadmapWriter.updateField(roadmapFile, item.id, fieldKey, content)
      t.println(green("✔ Imported $fieldKey from $filePath"))
    } else {
      t.println(yellow("Cancelled."))
    }
  }

  private fun saveEditedLines(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    roadmapFile: File,
    item: RoadmapItem,
    fieldKey: String,
    initialLines: MutableList<String>,
  ) {
    val result = readMultiLineEditor(t, session, initialLines)
    when {
      result == null -> {
        t.println(yellow("Cancelled."))
      }

      result.isBlank() -> {
        t.println(yellow("Empty content. Cancelled."))
      }

      else -> {
        RoadmapWriter.updateField(roadmapFile, item.id, fieldKey, result)
        t.println(green("✔ Updated $fieldKey (${result.lines().size} lines)"))
      }
    }
  }

  private fun readMultiLineEditor(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    initialLines: MutableList<String>,
  ): String? {
    val state = EditorState(
      lines = initialLines.toMutableList(),
      cursorLine = 0,
      cursorCol = 0.coerceAtMost(initialLines[0].length),
    )
    val termHeight = RoadmapTerminalInput.getTerminalHeight()
    print("\u001b[2J\u001b[H")
    print("\u001b[?25l")
    return try {
      runEditorLoop(t, session, state, termHeight)
    } finally {
      print("\u001b[?25h")
    }
  }

  /** Mutable line buffer and cursor coordinates for the interactive multi-line terminal editor. */
  private class EditorState(
    /** Mutable buffer of text lines being edited. */
    internal val lines: MutableList<String>,
    /** Zero-based index of the active line containing the cursor. */
    internal var cursorLine: Int,
    /** Zero-based column offset of the cursor within the active line. */
    internal var cursorCol: Int,
  )

  private fun runEditorLoop(
    t: Terminal,
    session: RoadmapTerminalInput.RawSession,
    state: EditorState,
    termHeight: Int,
  ): String? {
    while (true) {
      renderMultiLineEditor(t, state.lines, state.cursorLine, state.cursorCol, termHeight)
      val key = RoadmapTerminalInput.readKey(session)
      if (key == "ctrl_d") {
        return state.lines.joinToString("\n")
      }
      if (key == "escape") {
        return null
      }
      applyEditorKey(state, key)
      clampCursor(state)
    }
  }

  private fun applyEditorKey(state: EditorState, key: String) {
    when {
      key == "enter" -> {
        insertNewLine(state)
      }

      key == "backspace" -> {
        deleteBackward(state)
      }

      key == "delete" -> {
        deleteForward(state)
      }

      key == "up" && state.cursorLine > 0 -> {
        state.cursorLine--
        state.cursorCol = state.cursorCol.coerceAtMost(state.lines[state.cursorLine].length)
      }

      key == "down" && state.cursorLine < state.lines.size - 1 -> {
        state.cursorLine++
        state.cursorCol = state.cursorCol.coerceAtMost(state.lines[state.cursorLine].length)
      }

      key == "left" && state.cursorCol > 0 -> {
        state.cursorCol--
      }

      key == "right" && state.cursorCol < state.lines[state.cursorLine].length -> {
        state.cursorCol++
      }

      key.length == 1 -> {
        val line = state.lines[state.cursorLine]
        state.lines[state.cursorLine] = line.substring(
          0,
          state.cursorCol,
        ) + key + line.substring(state.cursorCol)
        state.cursorCol++
      }
    }
  }

  private fun insertNewLine(state: EditorState) {
    val before = state.lines[state.cursorLine].substring(0, state.cursorCol)
    val after = state.lines[state.cursorLine].substring(state.cursorCol)
    state.lines[state.cursorLine] = before
    state.lines.add(state.cursorLine + 1, after)
    state.cursorLine++
    state.cursorCol = 0
  }

  private fun deleteBackward(state: EditorState) {
    if (state.cursorCol > 0) {
      val line = state.lines[state.cursorLine]
      state.lines[state.cursorLine] = line.substring(0, state.cursorCol - 1) + line.substring(state.cursorCol)
      state.cursorCol--
    } else if (state.cursorLine > 0) {
      val currentLine = state.lines.removeAt(state.cursorLine)
      state.cursorLine--
      state.cursorCol = state.lines[state.cursorLine].length
      state.lines[state.cursorLine] += currentLine
    }
  }

  private fun deleteForward(state: EditorState) {
    val line = state.lines[state.cursorLine]
    if (state.cursorCol < line.length) {
      state.lines[state.cursorLine] = line.substring(0, state.cursorCol) + line.substring(state.cursorCol + 1)
    } else if (state.cursorLine < state.lines.size - 1) {
      state.lines[state.cursorLine] = line + state.lines.removeAt(state.cursorLine + 1)
    }
  }

  private fun clampCursor(state: EditorState) {
    state.cursorLine = state.cursorLine.coerceIn(0, state.lines.size - 1)
    state.cursorCol = state.cursorCol.coerceIn(0, state.lines[state.cursorLine].length)
  }

  private fun renderMultiLineEditor(
    t: Terminal,
    lines: List<String>,
    cursorLine: Int,
    cursorCol: Int,
    termHeight: Int,
  ) {
    print("\u001b[2J\u001b[H")
    val header = Panel(
      content = bold(brightBlue("Multi-line Editor")) + "\n" +
        dim("↑/↓ move between lines • ←/→ cursor • Backspace/Delete edit"),
      title = cyan("★ Edit ★"),
    )
    t.println(t.render(header).trim())
    t.println()

    val availableHeight = termHeight - HEADER_FOOTER_RESERVED_LINES
    val viewStart = maxOf(0, cursorLine - CURSOR_CONTEXT_OFFSET)
    val viewEnd = minOf(lines.size - 1, viewStart + availableHeight - 2)

    for (i in viewStart..viewEnd) {
      renderEditorLine(t, i, lines[i], i == cursorLine, cursorCol)
    }

    t.println()
    t.println(
      dim("Lines: ${lines.size} | Cursor: ${cursorLine + 1}:${cursorCol + 1}") +
        " | " + yellow("Ctrl+D: Save") + " | " + yellow("Esc: Cancel"),
    )
    System.out.flush()
  }

  private fun renderEditorLine(
    t: Terminal,
    lineIndex: Int,
    lineContent: String,
    isCursorLine: Boolean,
    cursorCol: Int,
  ) {
    val numStr = "${lineIndex + 1}:".padStart(LINE_NUMBER_PAD_WIDTH)
    val numColor = if (isCursorLine) {
      cyan(bold(numStr))
    } else {
      gray(numStr)
    }
    if (!isCursorLine) {
      t.println("$numColor $lineContent")
      return
    }
    val clampedCol = cursorCol.coerceAtMost(lineContent.length)
    val beforeCursor = lineContent.substring(0, clampedCol)
    val atCursor = if (clampedCol < lineContent.length) {
      bold(yellow(lineContent[clampedCol].toString()))
    } else {
      bold(yellow("▌"))
    }
    val afterCursor = lineContent.substring(clampedCol)
    t.println("$numColor $beforeCursor$atCursor$afterCursor")
  }
}
