package dev.fnc314.aijobtracker.frontend.terminal.tracker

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
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.util.Scanner
import java.util.concurrent.ExecutionException

internal object ProposalsReviewRunner {
    private const val CREATED_AT_PREVIEW_CHARS = 19
    private const val SENDER_PREVIEW_CHARS = 20

    internal fun runProposalsMode(
        t: Terminal,
        firestore: Firestore?,
        isOffline: Boolean,
        repoRoot: File,
        autoYes: Boolean,
        onOfflineFallback: () -> Unit,
    ) {
        val proposals = TrackerRepository.loadPendingProposals(firestore, isOffline, repoRoot, onOfflineFallback)
            .toMutableList()
        if (proposals.isEmpty()) {
            System.err.println("No pending proposals to review.")
            println("""{"ok": true, "remaining_pending": 0, "summary": "proposals review complete"}""")
            return
        }

        printProposalsBanner(t)
        renderProposalsList(t, proposals)

        val scanner = Scanner(System.`in`)
        var running = true
        while (running) {
            System.err.println()
            System.err.print(t.render(brightBlue("proposals > ")))
            if (!scanner.hasNextLine()) {
                running = false
            } else {
                val line = scanner.nextLine().trim()
                if (line.isNotEmpty()) {
                    running = dispatchProposalCommand(
                        line = line,
                        proposals = proposals,
                        t = t,
                        scanner = scanner,
                        autoYes = autoYes,
                        firestore = firestore,
                        isOffline = isOffline,
                        repoRoot = repoRoot,
                    )
                }
            }
        }

        println("""{"ok": true, "remaining_pending": ${proposals.size}, "summary": "proposals review complete"}""")
    }

    private fun printProposalsBanner(t: Terminal) {
        System.err.println()
        System.err.println(
            t.render(
                Panel(
                    content = bold(brightBlue("AI Job Search Tracker — Interactive Proposals Review")) +
                        "\n" + dim("Review staged inbox proposals • Actions:"),
                    title = cyan("★ Staged Proposals Review ★"),
                ),
            ),
        )
        System.err.println(t.render(dim("")))
        System.err.println(t.render(dim("  a  - Approve selected: apply status changes to applications")))
        System.err.println(t.render(dim("  r  - Reject selected: discard these proposals without changes")))
        System.err.println(t.render(dim("  t <id> - Toggle selection for a proposal")))
        System.err.println(t.render(dim("  all  - Select all proposals | none - Clear selection")))
        System.err.println(t.render(dim("  i <id> - Inspect proposal details (email content, changes)")))
        System.err.println(t.render(dim("  q  - Quit without changes")))
    }

    private fun renderProposalsList(t: Terminal, proposals: List<ProposalRecord>) {
        val enabledCount = proposals.count { it.enabled }
        System.err.println()
        System.err.println(
            cyan("PROPOSALS REVIEW") + white(" | ") +
                bold("${proposals.size} pending") + white(" | ") +
                green("$enabledCount enabled for batch action"),
        )
        System.err.println()

        val tbl = table {
            header {
                row(cyan("Sel"), cyan("Proposal ID"), cyan("Created Date"), cyan("Sender"), cyan("Changes"), cyan("Unmatched"))
            }
            body {
                proposals.forEach { p ->
                    val check = if (p.enabled) green("[x]") else dim("[ ]")
                    val dateFormatted = p.createdAt.take(CREATED_AT_PREVIEW_CHARS).replace("T", " ")
                    val sender = p.changes.firstOrNull()?.let { ch ->
                        (ch["sourceEmail"] as? Map<*, *>)?.get("sender") as? String
                    }?.take(SENDER_PREVIEW_CHARS) ?: "-"
                    val changesFormatted = if (p.changesCount > 0) green(p.changesCount.toString()) else dim("0")
                    val unmatchedFormatted = if (p.unmatchedCount > 0) yellow(p.unmatchedCount.toString()) else dim("0")
                    row(check, p.proposalId, dateFormatted, sender, changesFormatted, unmatchedFormatted)
                }
            }
        }
        System.err.println(t.render(tbl))
    }

    private fun dispatchProposalCommand(
        line: String,
        proposals: MutableList<ProposalRecord>,
        t: Terminal,
        scanner: Scanner,
        autoYes: Boolean,
        firestore: Firestore?,
        isOffline: Boolean,
        repoRoot: File,
    ): Boolean {
        val parts = line.split("\\s+".toRegex())
        return when (val cmd = parts[0].lowercase()) {
            "q", "quit", "exit" -> false
            "all" -> {
                setAllSelections(t, proposals, selected = true)
                true
            }
            "none", "clear" -> {
                setAllSelections(t, proposals, selected = false)
                true
            }
            "t", "toggle" -> {
                handleToggleCommand(t, parts, proposals)
                true
            }
            "i", "inspect" -> {
                if (parts.size > 1) {
                    inspectProposal(t, firestore, isOffline, repoRoot, parts[1], proposals)
                } else {
                    System.err.println(yellow("Usage: i <id-prefix> to inspect details"))
                }
                true
            }
            "a", "approve" -> executeBatchAction(
                action = "approve",
                parts = parts,
                proposals = proposals,
                t = t,
                scanner = scanner,
                autoYes = autoYes,
                repoRoot = repoRoot,
            )
            "r", "reject" -> executeBatchAction(
                action = "reject",
                parts = parts,
                proposals = proposals,
                t = t,
                scanner = scanner,
                autoYes = autoYes,
                repoRoot = repoRoot,
            )
            else -> {
                System.err.println(red("Unknown command '$cmd'. Actions: a (approve), r (reject), t <id> (toggle), all, none, i <id> (inspect), q (quit)."))
                true
            }
        }
    }

    private fun setAllSelections(t: Terminal, proposals: MutableList<ProposalRecord>, selected: Boolean) {
        proposals.forEach { it.enabled = selected }
        if (selected) {
            System.err.println(green("Selected all ${proposals.size} proposals."))
        } else {
            System.err.println(yellow("Cleared all proposal selections."))
        }
        renderProposalsList(t, proposals)
    }

    private fun handleToggleCommand(
        t: Terminal,
        parts: List<String>,
        proposals: MutableList<ProposalRecord>,
    ) {
        if (parts.size <= 1) {
            System.err.println(yellow("Usage: t <id-prefix> to toggle selection (or 't all' / 't none')"))
            return
        }
        when (val targetId = parts[1]) {
            "all" -> setAllSelections(t, proposals, selected = true)
            "none" -> setAllSelections(t, proposals, selected = false)
            else -> {
                val prop = proposals.find { it.proposalId.startsWith(targetId) }
                if (prop != null) {
                    prop.enabled = !prop.enabled
                    renderProposalsList(t, proposals)
                } else {
                    System.err.println(red("Proposal not found: $targetId"))
                }
            }
        }
    }

    private fun executeBatchAction(
        action: String,
        parts: List<String>,
        proposals: MutableList<ProposalRecord>,
        t: Terminal,
        scanner: Scanner,
        autoYes: Boolean,
        repoRoot: File,
    ): Boolean {
        val targets = if (parts.size > 1) {
            proposals.filter { it.proposalId.startsWith(parts[1]) }
        } else {
            proposals.filter { it.enabled }
        }
        if (targets.isEmpty()) {
            System.err.println(yellow("No proposals selected for $action. Use 't <id>' or 'all' to select proposals."))
            return true
        }

        val prompt = buildBatchPrompt(action, parts, targets)
        if (!confirmAction(t, scanner, autoYes, prompt)) {
            val noun = if (action == "approve") "Approval" else "Rejection"
            System.err.println(yellow("$noun aborted."))
            return true
        }

        val (successCount, failCount, completedIds) = applyBatchProposalAction(action, targets, repoRoot)
        proposals.removeAll { it.proposalId in completedIds }
        val verb = if (action == "approve") "approved" else "rejected"
        System.err.println(bold("Batch complete: $successCount $verb, $failCount failed."))
        if (proposals.isEmpty()) {
            System.err.println(green("All proposals processed! Exiting."))
            return false
        }
        renderProposalsList(t, proposals)
        return true
    }

    private fun buildBatchPrompt(
        action: String,
        parts: List<String>,
        targets: List<ProposalRecord>,
    ): String {
        val verb = action.replaceFirstChar { it.uppercase() }
        return if (action == "approve") {
            val totalChanges = targets.sumOf { it.changesCount }
            if (parts.size > 1) {
                "$verb proposal ${targets.first().proposalId} ($totalChanges change(s))?"
            } else {
                "$verb ${targets.size} proposal(s) with total $totalChanges change(s)?"
            }
        } else {
            if (parts.size > 1) {
                "$verb proposal ${targets.first().proposalId}?"
            } else {
                "$verb ${targets.size} proposal(s)?"
            }
        }
    }

    private fun confirmAction(t: Terminal, scanner: Scanner, autoYes: Boolean, prompt: String): Boolean {
        if (autoYes) return true
        System.err.print(t.render(yellow("$prompt [y/N] > ")))
        if (!scanner.hasNextLine()) return false
        val ans = scanner.nextLine().trim().lowercase()
        return ans == "y" || ans == "yes"
    }

    private fun applyBatchProposalAction(
        action: String,
        targets: List<ProposalRecord>,
        repoRoot: File,
    ): Triple<Int, Int, List<String>> {
        var successCount = 0
        var failCount = 0
        val completedIds = mutableListOf<String>()
        for (p in targets) {
            val (ok, msg) = runProposalAction(repoRoot, action, p.proposalId)
            if (ok) {
                successCount++
                completedIds.add(p.proposalId)
                val badge = if (action == "approve") green("✔ Approved: ${p.proposalId}") else yellow("✔ Rejected: ${p.proposalId}")
                System.err.println(badge)
            } else {
                failCount++
                System.err.println(red("✘ Failed ${p.proposalId}: $msg"))
            }
        }
        return Triple(successCount, failCount, completedIds)
    }

    private fun inspectProposal(
        t: Terminal,
        firestore: Firestore?,
        isOffline: Boolean,
        repoRoot: File,
        proposalIdPrefix: String,
        inMemoryProposals: List<ProposalRecord>,
    ) {
        val target = inMemoryProposals.find { it.proposalId.startsWith(proposalIdPrefix) }
        if (target != null && (target.changes.isNotEmpty() || target.unmatched.isNotEmpty())) {
            ProposalDetailsRenderer.render(t, target)
            return
        }

        if (!isOffline && firestore != null) {
            lookupProposalFromFirestore(firestore, proposalIdPrefix)?.let { prop ->
                ProposalDetailsRenderer.render(t, prop)
                return
            }
        }

        lookupProposalFromTrackerScript(repoRoot, proposalIdPrefix)?.let { prop ->
            ProposalDetailsRenderer.render(t, prop)
            return
        }
        System.err.println(red("Proposal '$proposalIdPrefix' not found."))
    }

    private fun lookupProposalFromFirestore(firestore: Firestore, proposalIdPrefix: String): ProposalRecord? = try {
        val doc = firestore.collection("pending-proposals").document(proposalIdPrefix).get().get()
        if (!doc.exists()) {
            null
        } else {
            val data = doc.data ?: emptyMap()
            val changes = (data["changes"] as? List<*>)?.filterIsInstance<Map<String, Any?>>() ?: emptyList()
            val unmatched = (data["unmatched"] as? List<*>)?.filterIsInstance<Map<String, Any?>>() ?: emptyList()
            ProposalRecord(
                proposalId = data["proposalId"]?.toString() ?: doc.id,
                createdAt = data["createdAt"]?.toString() ?: "-",
                state = data["state"]?.toString() ?: "PENDING",
                changesCount = changes.size,
                unmatchedCount = unmatched.size,
                changes = changes,
                unmatched = unmatched,
            )
        }
    } catch (e: ExecutionException) {
        System.err.println("Warning: Firestore proposal lookup failed: ${e.message}")
        null
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        System.err.println("Warning: Firestore proposal lookup interrupted: ${e.message}")
        null
    } catch (e: FirestoreException) {
        System.err.println("Warning: Firestore proposal lookup failed: ${e.message}")
        null
    }

    private fun lookupProposalFromTrackerScript(repoRoot: File, proposalIdPrefix: String): ProposalRecord? {
        val trackerScript = File(repoRoot, "scripts/tracker.py")
        if (!trackerScript.exists()) {
            System.err.println(red("tracker.py not found at ${trackerScript.absolutePath}"))
            return null
        }
        return try {
            val pb = ProcessBuilder("python3", trackerScript.absolutePath, "proposals", "show", proposalIdPrefix)
            pb.directory(repoRoot)
            val proc = pb.start()
            val stdout = proc.inputStream.bufferedReader().readText()
            if (proc.waitFor() != 0 || stdout.isBlank()) return null

            val prop = TrackerStorageHelper.jsonParser.parseToJsonElement(stdout).jsonObject["proposal"]?.jsonObject
                ?: return null
            val changes = prop["changes"]?.jsonArray ?: JsonArray(emptyList())
            val unmatched = prop["unmatched"]?.jsonArray ?: JsonArray(emptyList())
            ProposalRecord(
                proposalId = prop["proposalId"]?.jsonPrimitive?.content ?: proposalIdPrefix,
                createdAt = prop["createdAt"]?.jsonPrimitive?.content ?: "-",
                state = prop["state"]?.jsonPrimitive?.content ?: "PENDING",
                changesCount = changes.size,
                unmatchedCount = unmatched.size,
                changes = TrackerStorageHelper.jsonArrayToMapList(changes),
                unmatched = TrackerStorageHelper.jsonArrayToMapList(unmatched),
            )
        } catch (e: IOException) {
            System.err.println(red("Failed to inspect proposal: ${e.message}"))
            null
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            System.err.println(red("Interrupted inspecting proposal: ${e.message}"))
            null
        } catch (e: SerializationException) {
            System.err.println(red("Failed to parse proposal JSON: ${e.message}"))
            null
        } catch (e: IllegalArgumentException) {
            System.err.println(red("Failed to inspect proposal: ${e.message}"))
            null
        }
    }

    private fun runProposalAction(
        repoRoot: File,
        action: String,
        proposalId: String,
        note: String? = null,
    ): Pair<Boolean, String> {
        val trackerScript = File(repoRoot, "scripts/tracker.py")
        if (!trackerScript.exists()) return false to "tracker.py not found"

        val cmd = mutableListOf("python3", trackerScript.absolutePath, "proposals", action, proposalId)
        if (!note.isNullOrBlank()) {
            cmd.add("--note")
            cmd.add(note)
        }
        return try {
            val pb = ProcessBuilder(cmd)
            pb.directory(repoRoot)
            pb.environment()["TRACKER_ALLOW_WRITES"] = "1"
            val proc = pb.start()
            val stdout = proc.inputStream.bufferedReader().readText()
            val stderr = proc.errorStream.bufferedReader().readText()
            if (proc.waitFor() == 0) {
                true to "${action.replaceFirstChar { it.uppercase() }}d $proposalId"
            } else {
                false to stderr.trim().ifEmpty { stdout.trim() }.ifEmpty { "Failed to $action" }
            }
        } catch (e: IOException) {
            false to (e.message ?: "Execution error")
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            false to (e.message ?: "Interrupted")
        }
    }
}

private object ProposalDetailsRenderer {
    private const val UNMATCHED_DISPLAY_LIMIT = 15
    private const val SNIPPET_MAX_CHARS = 400

    private val UNMATCHED_EXPLANATIONS = mapOf(
        "no application matched" to "No existing application's company was found in this email. It may be a new opportunity or unrelated mail.",
        "ambiguous" to "This email matched multiple applications for the same company. Review manually to determine which application it relates to.",
        "no classification pattern matched" to "An application was found but no known status-change phrase (e.g. interview, reject, offer) was detected in the email.",
        "outreach detected but no company identified" to "This appears to be recruiter outreach, but the company name could not be extracted automatically.",
    )

    fun render(t: Terminal, prop: ProposalRecord) {
        val pid = prop.proposalId
        val panelContent = buildString {
            appendLine("Proposal ID:  ${bold(pid)}")
            appendLine("Created At:   ${prop.createdAt.ifBlank { "-" }}")
            appendLine("State:        ${prop.state}")
            appendLine("Changes:      ${prop.changes.size}")
            appendLine("Unmatched:    ${prop.unmatched.size}")
            appendChangesSection(t, prop.changes)
            appendUnmatchedSection(t, prop.unmatched)
        }
        System.err.println(
            t.render(
                Panel(
                    content = panelContent.trimEnd(),
                    title = cyan("Proposal Details: $pid"),
                ),
            ),
        )
    }

    private fun StringBuilder.appendChangesSection(t: Terminal, changes: List<Map<String, Any?>>) {
        if (changes.isEmpty()) return
        val renderedChanges = table {
            header {
                row(cyan("#"), cyan("Application ID"), cyan("Status Transition"), cyan("Confidence"), cyan("Email Subject"))
            }
            body {
                changes.forEachIndexed { idx, ch ->
                    val appTarget = (ch["applicationId"] as? String)?.takeIf { it.isNotBlank() }
                        ?: (ch["leadCompany"] as? String)?.let { "lead: $it" }
                        ?: "-"
                    val trans = formatTransition(ch)
                    val conf = (ch["confidence"] as? String) ?: "medium"
                    val confColor = when (conf.uppercase()) {
                        "HIGH", "HIGH_CONFIDENCE" -> green
                        "MEDIUM", "MEDIUM_CONFIDENCE" -> yellow
                        else -> gray
                    }
                    val subj = ((ch["sourceEmail"] as? Map<*, *>)?.get("subject") as? String) ?: "(no subject)"
                    row((idx + 1).toString(), appTarget, trans, confColor(conf.removeSuffix("_CONFIDENCE").lowercase()), subj)
                }
            }
        }
        appendLine()
        appendLine(bold(cyan("=== Proposed State Changes (${changes.size}) ===")))
        appendLine(t.render(renderedChanges))

        val snippets = changes.mapNotNull { ch ->
            ((ch["sourceEmail"] as? Map<*, *>)?.get("snippet") as? String)?.takeIf { it.isNotBlank() }
        }
        if (snippets.isNotEmpty()) {
            appendSnippetsBlock("=== Email Content ===", "Change", snippets)
        }
    }

    private fun formatTransition(ch: Map<String, Any?>): String {
        val stFrom = TerminalApp.cleanStatus((ch["statusFrom"] as? String).orEmpty())
        val stTo = TerminalApp.cleanStatus((ch["statusTo"] as? String).orEmpty())
        return when {
            stFrom.isNotBlank() && stTo.isNotBlank() -> "$stFrom → $stTo"
            stTo.isNotBlank() -> "→ $stTo"
            else -> ch["eventType"]?.toString() ?: "-"
        }
    }

    private fun StringBuilder.appendUnmatchedSection(t: Terminal, unmatched: List<Map<String, Any?>>) {
        if (unmatched.isEmpty()) return
        val renderedUnmatched = table {
            header { row(yellow("#"), yellow("Sender"), yellow("Subject"), yellow("Reason")) }
            body {
                unmatched.take(UNMATCHED_DISPLAY_LIMIT).forEachIndexed { idx, u ->
                    val sender = (u["sender"] as? String)?.takeIf { it.isNotBlank() } ?: "-"
                    val subj = (u["subject"] as? String) ?: "(no subject)"
                    val reason = (u["reason"] as? String) ?: "-"
                    row((idx + 1).toString(), sender, subj, reason)
                }
            }
        }
        appendLine()
        appendLine(bold(yellow("=== Unmatched Emails (${unmatched.size}) ===")))
        appendLine(t.render(renderedUnmatched))
        if (unmatched.size > UNMATCHED_DISPLAY_LIMIT) {
            appendLine(dim("... and ${unmatched.size - UNMATCHED_DISPLAY_LIMIT} more unmatched emails"))
        }

        val snippets = unmatched.take(UNMATCHED_DISPLAY_LIMIT).mapNotNull { u ->
            (u["snippet"] as? String)?.takeIf { it.isNotBlank() }
        }
        if (snippets.isNotEmpty()) {
            appendSnippetsBlock("=== Unmatched Email Content ===", "Email", snippets)
        }
        appendReasonLegend(unmatched)
    }

    private fun StringBuilder.appendSnippetsBlock(title: String, itemLabel: String, snippets: List<String>) {
        appendLine()
        appendLine(bold(dim(title)))
        snippets.forEachIndexed { idx, snippet ->
            val display = if (snippet.length > SNIPPET_MAX_CHARS) {
                snippet.substring(0, SNIPPET_MAX_CHARS) + "..."
            } else {
                snippet
            }
            appendLine(dim("  $itemLabel ${idx + 1}:"))
            display.split("\n").forEach { line ->
                appendLine(dim("    > $line"))
            }
        }
    }

    private fun StringBuilder.appendReasonLegend(unmatched: List<Map<String, Any?>>) {
        val unmatchedReasons = unmatched.mapNotNull { (it["reason"] as? String)?.takeIf { r -> r.isNotBlank() } }.toSet()
        val matchedReasons = unmatchedReasons.filter { reason ->
            UNMATCHED_EXPLANATIONS.keys.any { it.startsWith(reason) || reason.startsWith(it) }
        }
        if (matchedReasons.isEmpty()) return

        appendLine()
        appendLine(bold(dim("=== Reason Legend ===")))
        matchedReasons.forEach { reason ->
            val explanation = UNMATCHED_EXPLANATIONS.entries.firstNotNullOfOrNull { (key, expl) ->
                if (key.startsWith(reason) || reason.startsWith(key)) expl else null
            }
            if (explanation != null) {
                appendLine(dim("  • $reason"))
                appendLine(dim("    $explanation"))
            }
        }
    }
}
