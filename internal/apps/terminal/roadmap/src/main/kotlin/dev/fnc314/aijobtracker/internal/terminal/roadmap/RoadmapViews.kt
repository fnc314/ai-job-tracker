package dev.fnc314.aijobtracker.internal.terminal.roadmap

import com.github.ajalt.mordant.rendering.TextColors.brightBlue
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.white
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.rendering.TextStyles.dim
import com.github.ajalt.mordant.table.table
import com.github.ajalt.mordant.terminal.Terminal
import com.github.ajalt.mordant.widgets.Panel
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class ListViewSelection(
    val nextView: String,
    val selectedItem: RoadmapItem?,
    val selectedIndex: Int,
)

internal object RoadmapListView {
    private const val CLEAR_COMMAND_REMAINING_CHARS = 4

    internal fun renderListView(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        roadmapFile: File,
        items: List<RoadmapItem>,
        initialIndex: Int,
    ): ListViewSelection {
        var selectedIndex = if (items.isEmpty()) 0 else initialIndex.coerceIn(0, items.size - 1)
        if (items.isEmpty()) {
            return handleEmptyListPrompt(t, session)
        }

        while (true) {
            renderItemsTable(t, items, selectedIndex)
            t.println()
            t.print(brightBlue("roadmap [↑/↓ navigate, Enter inspect, + add, id, clear, q] > "))

            val key = RoadmapTerminalInput.readKey(session)
            val outcome = handleListKey(t, session, roadmapFile, items, selectedIndex, key)
            if (outcome.nextView != "stay") {
                return outcome
            }
            selectedIndex = outcome.selectedIndex
        }
    }

    private fun handleEmptyListPrompt(t: Terminal, session: RoadmapTerminalInput.RawSession): ListViewSelection {
        renderItemsTable(t, emptyList(), 0)
        t.println()
        t.print(brightBlue("roadmap [+ add, q quit] > "))
        val line = RoadmapTerminalInput.readSingleLine(t, session)
        val next = when (line) {
            "exit", "q", "quit" -> "exit"
            "+", "add" -> "add"
            else -> "list"
        }
        return ListViewSelection(nextView = next, selectedItem = null, selectedIndex = 0)
    }

    private fun renderItemsTable(t: Terminal, items: List<RoadmapItem>, selectedIndex: Int) {
        t.println()
        t.println(
            t.render(
                Panel(
                    content = bold(brightBlue("Roadmap Manager")) + "\n" +
                        dim("↑/↓ navigate • Enter inspect • + add • clear freeze all • q quit"),
                    title = cyan("★ Roadmap ★"),
                ),
            ),
        )
        t.println()
        t.println(cyan("ACTIVE ITEMS") + white(" | ") + bold("${items.size} items"))
        t.println()

        if (items.isEmpty()) {
            t.println(gray("No active roadmap items. Press + to add one."))
            t.println()
            return
        }

        val tbl = table {
            header { row(cyan("ID"), cyan("Name"), cyan("Short Desc"), cyan("Criticality"), cyan("Age")) }
            body {
                items.forEachIndexed { idx, item ->
                    val age = RoadmapFormatting.calculateAge(item.creationDate)
                    val isSelected = idx == selectedIndex
                    val critColor = criticalityBadge(item.criticality)
                    val prefix = if (isSelected) bold(yellow("▸ ")) else "  "
                    row(
                        prefix + styleCell(item.id, isSelected),
                        styleCell(item.title, isSelected),
                        styleCell(item.shortDesc, isSelected),
                        styleCell(critColor, isSelected),
                        styleCell(age, isSelected),
                    )
                }
            }
        }
        t.println(t.render(tbl))
    }

    private fun criticalityBadge(criticality: String): String = when (criticality.uppercase()) {
        "PIVOTAL" -> bold(red(criticality))
        "HIGH" -> yellow(criticality)
        "LOW" -> gray(criticality)
        else -> criticality
    }

    private fun styleCell(text: String, selected: Boolean): String = if (selected) bold(yellow(text)) else text

    private fun handleListKey(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        roadmapFile: File,
        items: List<RoadmapItem>,
        selectedIndex: Int,
        key: String,
    ): ListViewSelection = when (key) {
        "up" -> ListViewSelection("stay", null, if (selectedIndex > 0) selectedIndex - 1 else 0)
        "down" -> ListViewSelection("stay", null, if (selectedIndex < items.size - 1) selectedIndex + 1 else selectedIndex)
        "enter" -> ListViewSelection("detail", items[selectedIndex], selectedIndex)
        "q", "Q", "ctrl_c" -> ListViewSelection("exit", null, selectedIndex)
        "+" -> ListViewSelection("add", null, selectedIndex)
        "c" -> handleClearPrefix(t, session, roadmapFile, items, selectedIndex)
        else -> handleTypedListInput(t, session, roadmapFile, items, selectedIndex, key)
    }

    private fun handleClearPrefix(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        roadmapFile: File,
        items: List<RoadmapItem>,
        selectedIndex: Int,
    ): ListViewSelection {
        val rest = buildString {
            append("c")
            var remaining = CLEAR_COMMAND_REMAINING_CHARS
            while (remaining > 0) {
                val c = RoadmapTerminalInput.readKey(session)
                if (c.length == 1) {
                    append(c)
                    remaining--
                } else {
                    remaining = 0
                }
            }
        }
        if (rest == "clear") {
            RoadmapFormViews.handleClearRoadmap(t, session, roadmapFile, items)
        }
        return ListViewSelection("stay", null, selectedIndex)
    }

    private fun handleTypedListInput(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        roadmapFile: File,
        items: List<RoadmapItem>,
        selectedIndex: Int,
        firstKey: String,
    ): ListViewSelection {
        val line = readTypedListLine(t, session, items, firstKey)
        if (line.isEmpty()) return ListViewSelection("list", null, selectedIndex)
        return when {
            line == "q" || line == "quit" -> ListViewSelection("exit", null, selectedIndex)
            line == "+" || line == "add" -> ListViewSelection("add", null, selectedIndex)
            line == "clear" -> {
                RoadmapFormViews.handleClearRoadmap(t, session, roadmapFile, items)
                ListViewSelection("list", null, selectedIndex)
            }
            else -> resolveItemSelection(t, items, selectedIndex, line)
        }
    }

    private fun readTypedListLine(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        items: List<RoadmapItem>,
        firstKey: String,
    ): String {
        val buffer = StringBuilder(firstKey)
        var reading = true
        while (reading) {
            val k = RoadmapTerminalInput.readKey(session)
            when {
                k == "tab" -> applyTabAutocomplete(t, buffer, items)
                k == "enter" || k.length != 1 -> reading = false
                else -> buffer.append(k)
            }
        }
        return buffer.toString().trim()
    }

    private fun applyTabAutocomplete(t: Terminal, buffer: StringBuilder, items: List<RoadmapItem>) {
        val partial = buffer.toString().lowercase()
        val match = items.find { it.id.lowercase().startsWith(partial) && it.id.lowercase() != partial } ?: return
        buffer.clear()
        buffer.append(match.id)
        t.println()
        t.print(brightBlue("roadmap [↑/↓ navigate, Enter inspect, + add, id, clear, q] > ") + match.id)
    }

    private fun resolveItemSelection(
        t: Terminal,
        items: List<RoadmapItem>,
        selectedIndex: Int,
        line: String,
    ): ListViewSelection {
        val matched = items.find { it.id.equals(line, ignoreCase = true) }
        return if (matched != null) {
            ListViewSelection("detail", matched, items.indexOf(matched))
        } else {
            t.println(red("Unknown item: $line"))
            ListViewSelection("list", null, selectedIndex)
        }
    }
}

internal object RoadmapDetailView {
    internal fun renderDetailView(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        repoRoot: File,
        roadmapFile: File,
        item: RoadmapItem,
    ): String {
        renderItemPanel(t, item)
        renderLinkedPlansPanel(t, item)
        renderChangelogTable(t, item)

        if (item.status.uppercase() == "FROZEN") {
            return handleFrozenItemPrompt(t, session, item)
        }

        printEditMenu(t, item)
        val line = RoadmapTerminalInput.readSingleLine(t, session)
        return dispatchDetailCommand(t, session, repoRoot, roadmapFile, item, line)
    }

    private fun renderItemPanel(t: Terminal, item: RoadmapItem) {
        t.println()
        val isFrozen = item.status.uppercase() == "FROZEN"
        if (isFrozen) {
            t.println(
                t.render(
                    Panel(
                        content = red(bold("⚠ FROZEN ITEM — No edits allowed. Press 'b' to go back.")),
                        title = red("⛔ Read Only"),
                    ),
                ),
            )
        }

        val statusColor = statusBadge(item.status)
        val ro = gray(" [read-only]")
        val content = buildString {
            appendLine("ID:            ${bold(item.id)}$ro")
            appendLine("Title:         ${bold(item.title)}$ro")
            appendLine("Short Desc:    ${item.shortDesc}")
            appendLine("Criticality:   ${item.criticality}")
            appendLine("Priority:      ${item.priority}")
            appendLine("Complexity:    ${item.complexity} — ${RoadmapFormatting.complexityLabel(item.complexity)}")
            appendLine("Status:        $statusColor")
            appendLine("Completion:    ${item.completionPercent}%")
            appendLine("Created:       ${item.creationDate}$ro")
            appendLine("Age:           ${RoadmapFormatting.calculateAge(item.creationDate)}$ro")
            appendLine()
            appendLine(bold("Objective:"))
            appendLine(item.objective)
            appendOptionalSection("Scope:", item.scope)
            if (item.dependencies != "None") appendOptionalSection("Dependencies:", item.dependencies)
            appendOptionalSection("Acceptance Criteria:", item.acceptanceCriteria)
            appendOptionalSection("Notes:", item.notes)
        }
        t.println(t.render(Panel(content = content, title = cyan("Item: ${item.id}"))))
    }

    private fun StringBuilder.appendOptionalSection(heading: String, value: String) {
        if (value.isBlank()) return
        appendLine()
        appendLine(bold(heading))
        appendLine(value)
    }

    private fun statusBadge(status: String): String = when (status.uppercase()) {
        "DONE" -> green(status)
        "IN_PROGRESS" -> yellow(status)
        "OPEN" -> cyan(status)
        "CANCELLED" -> gray(status)
        "FROZEN" -> dim(status)
        else -> status
    }

    private fun renderLinkedPlansPanel(t: Terminal, item: RoadmapItem) {
        val panel = if (item.linkedPlans.isNotEmpty()) {
            val plansContent = item.linkedPlans.joinToString("\n") { "  • ${green(it)}" }
            Panel(content = plansContent, title = green("Linked Plans (${item.linkedPlans.size})"))
        } else {
            Panel(content = gray("No linked plans"), title = gray("Linked Plans"))
        }
        t.println(t.render(panel))
    }

    private fun renderChangelogTable(t: Terminal, item: RoadmapItem) {
        if (item.changelog.isEmpty()) return
        t.println()
        t.println(cyan("=== Changelog (${item.changelog.size} entries) ==="))
        val clTbl = table {
            header { row(cyan("Date"), cyan("Change"), cyan("Details")) }
            body {
                item.changelog.forEach { entry ->
                    row(entry.date, entry.change, entry.details)
                }
            }
        }
        t.println(t.render(clTbl))
    }

    private fun handleFrozenItemPrompt(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        item: RoadmapItem,
    ): String {
        t.println()
        t.print(brightBlue("${item.id} [b:back] > "))
        return when (RoadmapTerminalInput.readSingleLine(t, session)) {
            "exit" -> "exit"
            "b", "back" -> "back"
            else -> {
                t.println(red("Frozen items cannot be modified. Press 'b' to go back."))
                "detail"
            }
        }
    }

    private fun printEditMenu(t: Terminal, item: RoadmapItem) {
        t.println()
        t.println(yellow("Edit commands (press 'e' to re-show this list):"))
        t.println("  s  - Short Description")
        t.println("  c  - Criticality")
        t.println("  p  - Priority")
        t.println("  k  - Complexity (0-5)")
        t.println("  m  - Status (menu: OPEN, IN_PROGRESS, DONE, CANCELLED)")
        t.println("  t  - Completion % (↑/↓ ±1, Shift ±10, Opt ±5, type number)")
        t.println("  o  - Objective (@file to import)")
        t.println("  g  - Scope (@file to import)")
        t.println("  a  - Acceptance Criteria (@file to import)")
        t.println("  n  - Notes (@file to import)")
        t.println("  l  - Dependencies (@file to import)")
        t.println(gray("  (ID, Title, Created, Age are read-only)"))
        t.println("  b  - Back to list")
        t.println("  q  - Quit")
        t.print(brightBlue("${item.id} > "))
    }

    private fun dispatchDetailCommand(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        repoRoot: File,
        roadmapFile: File,
        item: RoadmapItem,
        line: String,
    ): String = when (line) {
        "exit", "q", "quit" -> "exit"
        "b", "back" -> "back"
        "e", "edit" -> "detail"
        "c", "criticality" -> runFieldUpdate { RoadmapEditors.updateCriticality(t, session, roadmapFile, item) }
        "p", "priority" -> runFieldUpdate { RoadmapEditors.updatePriority(t, session, roadmapFile, item) }
        "k", "complexity" -> runFieldUpdate { RoadmapEditors.updateComplexity(t, session, roadmapFile, item) }
        "s", "shortdesc" -> runFieldUpdate { RoadmapEditors.updateShortDesc(t, session, roadmapFile, item) }
        "m", "status" -> runFieldUpdate { RoadmapEditors.updateStatus(t, session, roadmapFile, item) }
        "t", "completion" -> runFieldUpdate { RoadmapEditors.updateCompletion(t, session, roadmapFile, item) }
        "d", "done" -> runFieldUpdate { RoadmapEditors.markComplete(t, roadmapFile, item) }
        "x", "cancel" -> runFieldUpdate { RoadmapEditors.markCancelled(t, roadmapFile, item) }
        "o", "objective" -> runFieldUpdate {
            RoadmapMultiLineEditor.updateMultiLineField(t, session, repoRoot, roadmapFile, item, "Objective", "objective")
        }
        "g", "scope" -> runFieldUpdate {
            RoadmapMultiLineEditor.updateMultiLineField(t, session, repoRoot, roadmapFile, item, "Scope", "scope")
        }
        "a", "acceptance" -> runFieldUpdate {
            RoadmapMultiLineEditor.updateMultiLineField(
                t, session, repoRoot, roadmapFile, item, "Acceptance Criteria", "acceptanceCriteria",
            )
        }
        "n", "notes" -> runFieldUpdate {
            RoadmapMultiLineEditor.updateMultiLineField(t, session, repoRoot, roadmapFile, item, "Notes", "notes")
        }
        "l", "dependencies" -> runFieldUpdate {
            RoadmapMultiLineEditor.updateMultiLineField(t, session, repoRoot, roadmapFile, item, "Dependencies", "dependencies")
        }
        else -> {
            t.println(red("Unknown command. See edit commands above."))
            "detail"
        }
    }

    private inline fun runFieldUpdate(block: () -> Unit): String {
        block()
        return "updated"
    }
}

internal object RoadmapFormViews {
    private const val MIN_CLEAR_REASON_LENGTH = 50
    private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val CRITICALITY_OPTIONS = listOf("PIVOTAL", "HIGH", "MEDIUM", "LOW", "NOT_SET")
    private val PRIORITY_OPTIONS = listOf("CRITICAL", "HIGH", "MEDIUM", "LOW", "NOT_SET")

    private data class NewItemFormData(
        val name: String,
        val description: String,
        val criticality: String,
        val priority: String,
        val shortDescription: String,
    )

    internal fun renderAddForm(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        roadmapFile: File,
        items: List<RoadmapItem>,
    ): RoadmapItem? {
        t.println()
        t.println(
            t.render(
                Panel(
                    content = bold(brightBlue("Add New Roadmap Item")) + "\n" +
                        dim("Fill in the fields below. ID and date will be auto-generated."),
                    title = cyan("★ New Item ★"),
                ),
            ),
        )

        val nextNum = (items.mapNotNull { it.id.substringAfter("RM-").toIntOrNull() }.maxOrNull() ?: 0) + 1
        val newId = String.format("RM-%03d", nextNum)
        val today = LocalDate.now().format(DATE_FORMAT)

        t.println()
        val details = promptNewItemDetails(t, session) ?: return null
        return confirmAndPersistNewItem(
            t,
            session,
            roadmapFile,
            newId,
            details.name,
            details.description,
            details.shortDescription,
            details.criticality,
            details.priority,
            today,
        )
    }

    private fun promptNewItemDetails(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
    ): NewItemFormData? {
        val textFields = promptNameAndDescription(t, session) ?: return null
        val criticality = promptValidatedEnum(t, session, "Criticality", CRITICALITY_OPTIONS) ?: return null
        val priority = promptValidatedEnum(t, session, "Priority", PRIORITY_OPTIONS) ?: return null
        val shortDescription = promptShortDescription(t, session, textFields.first, criticality) ?: return null
        return NewItemFormData(
            name = textFields.first,
            description = textFields.second,
            criticality = criticality,
            priority = priority,
            shortDescription = shortDescription,
        )
    }

    private fun promptNameAndDescription(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
    ): Pair<String, String>? {
        val name = promptRequiredText(t, session, "Name: ", "Name is required. Cancelled.") ?: return null
        val description = promptRequiredText(t, session, "Description (long): ", "Description is required. Cancelled.") ?: return null
        return name to description
    }

    private fun promptRequiredText(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        prompt: String,
        emptyMsg: String,
    ): String? {
        t.print(brightBlue(prompt))
        val value = RoadmapTerminalInput.readSingleLine(t, session)
        if (value == "exit" || value == "escape" || value.isBlank()) {
            t.println(yellow(emptyMsg))
            return null
        }
        return value
    }

    private fun promptValidatedEnum(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        label: String,
        options: List<String>,
    ): String? {
        t.println()
        t.println("$label options: ${options.joinToString(", ")}")
        t.print(brightBlue("$label: "))
        val raw = RoadmapTerminalInput.readSingleLine(t, session)
        if (raw == "exit" || raw == "escape") return null
        val upper = raw.trim().uppercase()
        if (upper in options) return upper
        t.println(yellow("Invalid ${label.lowercase()}. Defaulting to NOT_SET."))
        return "NOT_SET"
    }

    private fun promptShortDescription(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        name: String,
        criticality: String,
    ): String? {
        t.println()
        t.println(yellow("Generating short description..."))
        val generated = RoadmapFormatting.generateShortDescription(name, criticality)
        t.println()
        t.println(green("Generated: ") + generated)
        t.println()
        t.print(brightBlue("[a]ccept, [e]dit, [r]eplace: "))
        val choice = RoadmapTerminalInput.readSingleLine(t, session)
        if (choice == "exit" || choice == "escape") return null

        return when (choice.lowercase()) {
            "a", "accept" -> generated
            "e", "edit" -> promptOptionalOverride(t, session, "Edit short description: ", generated, showNotice = false)
            "r", "replace" -> promptOptionalOverride(t, session, "Enter new short description: ", generated, showNotice = true)
            else -> {
                t.println(yellow("Invalid choice. Using generated version."))
                generated
            }
        }
    }

    private fun promptOptionalOverride(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        prompt: String,
        fallback: String,
        showNotice: Boolean,
    ): String? {
        t.print(brightBlue(prompt))
        val input = RoadmapTerminalInput.readSingleLine(t, session)
        if (input == "exit" || input == "escape") return null
        if (input.isNotBlank()) return input
        if (showNotice) t.println(yellow("Empty replacement. Using generated version."))
        return fallback
    }

    private fun confirmAndPersistNewItem(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        roadmapFile: File,
        newId: String,
        name: String,
        description: String,
        shortDesc: String,
        criticality: String,
        priority: String,
        today: String,
    ): RoadmapItem? {
        t.println()
        t.println(bold("Summary:"))
        t.println("  ID:          $newId")
        t.println("  Name:        $name")
        t.println("  Short Desc:  $shortDesc")
        t.println("  Criticality: $criticality")
        t.println("  Priority:    $priority")
        t.println("  Created:     $today")
        t.println()
        t.print(brightBlue("[c]reate or [c]ancel: "))
        val confirm = RoadmapTerminalInput.readSingleLine(t, session)

        if (confirm != "c" && confirm != "create") {
            t.println(yellow("Cancelled."))
            return null
        }

        val newItem = RoadmapItem(
            id = newId,
            title = name,
            shortDesc = shortDesc,
            criticality = criticality,
            priority = priority,
            complexity = 0,
            status = "OPEN",
            completionPercent = 0,
            creationDate = today,
            objective = description,
            scope = "",
            dependencies = "None",
            acceptanceCriteria = "",
            notes = "",
            linkedPlans = emptyList(),
            changelog = listOf(RoadmapChangelogEntry(today, "Item created", "Initial entry")),
        )
        RoadmapWriter.addItem(roadmapFile, newItem)
        t.println(green("✔ Created $newId: $name"))
        return newItem
    }

    internal fun handleClearRoadmap(
        t: Terminal,
        session: RoadmapTerminalInput.RawSession,
        roadmapFile: File,
        items: List<RoadmapItem>,
    ) {
        if (items.isEmpty()) {
            t.println(yellow("No active items to freeze."))
            return
        }

        t.println()
        t.println(red(bold("⚠ NUCLEAR OPTION: Clear Roadmap")))
        t.println(red("This will freeze all ${items.size} active roadmap items."))
        t.println(red("They will be archived and hidden from the active list."))
        t.println()

        val confirmations = listOf(
            "Type 'CLEAR' to continue: " to "CLEAR",
            "Type 'CLEAR ROADMAP' to continue: " to "CLEAR ROADMAP",
            "Type 'CLEAR ALL' to confirm: " to "CLEAR ALL",
        )
        for ((prompt, expected) in confirmations) {
            t.print(brightBlue(prompt))
            if (RoadmapTerminalInput.readSingleLine(t, session).trim() != expected) {
                t.println(yellow("Cancelled."))
                return
            }
        }

        t.println()
        t.print(brightBlue("Provide a reason (minimum $MIN_CLEAR_REASON_LENGTH characters): "))
        var reason = RoadmapTerminalInput.readSingleLine(t, session).trim()
        while (reason.length < MIN_CLEAR_REASON_LENGTH) {
            t.println(yellow("Reason must be at least $MIN_CLEAR_REASON_LENGTH characters (currently ${reason.length})."))
            t.print(brightBlue("Reason: "))
            reason = RoadmapTerminalInput.readSingleLine(t, session).trim()
        }

        RoadmapWriter.freezeAllItems(roadmapFile, reason)
        t.println()
        t.println(green(bold("✔ Roadmap frozen! All ${items.size} items have been archived.")))
        t.println(dim("Reason: $reason"))
    }
}
