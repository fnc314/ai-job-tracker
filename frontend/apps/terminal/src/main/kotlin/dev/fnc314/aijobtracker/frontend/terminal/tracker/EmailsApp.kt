package dev.fnc314.aijobtracker.frontend.terminal.tracker

import com.github.ajalt.mordant.rendering.TextColors.brightBlue
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.magenta
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.white
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.rendering.TextStyles.dim
import com.github.ajalt.mordant.table.table
import com.github.ajalt.mordant.terminal.Terminal
import com.github.ajalt.mordant.widgets.Panel
import com.google.cloud.Timestamp
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreException
import com.google.cloud.firestore.SetOptions
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.Instant
import java.util.Scanner
import java.util.concurrent.ExecutionException

internal object EmailsApp {
    private const val EMAIL_TABLE_DISPLAY_LIMIT = 25
    private const val APP_ID_PREVIEW_CHARS = 28
    private const val DATE_PREVIEW_CHARS = 10
    private const val MESSAGE_ID_PREVIEW_CHARS = 12
    private const val STATUS_PREVIEW_CHARS = 18
    private const val FROM_PREVIEW_CHARS = 22
    private const val SUBJECT_PREVIEW_CHARS = 34
    private const val SNIPPET_PREVIEW_CHARS = 400

    private val t: Terminal = Terminal()
    private val scanner = Scanner(System.`in`)
    private val repoRoot: File by lazy { TrackerStorageHelper.findRepoRoot() }

    private data class EmailFilterState(
        var includeNoise: Boolean = false,
        var filterQuery: String? = null,
        var statusFilter: String? = null,
        var unlinkedOnly: Boolean = false,
    )

    internal fun run() {
        val state = EmailFilterState()
        var running = true
        while (running) {
            val allEmails = loadEmails()
            val filtered = allEmails.filter { matchesFilter(it, state) }
            renderHeader(filtered.size, allEmails.size, state)
            renderEmailTable(filtered)

            t.println()
            t.print(brightBlue("emails [/ <query>, s <status>, u:unlinked, n:noise, r <id>:rectify, q:quit] > "))
            if (!scanner.hasNextLine()) {
                running = false
            } else {
                val line = scanner.nextLine().trim()
                if (line.isNotEmpty()) {
                    running = handleEmailCommand(line, allEmails, state)
                }
            }
        }
    }

    private fun handleEmailCommand(
        line: String,
        allEmails: List<EmailRecord>,
        state: EmailFilterState,
    ): Boolean {
        val parts = line.split("\\s+".toRegex())
        return when (parts[0].lowercase()) {
            "q", "quit", "exit" -> false
            "n", "noise" -> {
                state.includeNoise = !state.includeNoise
                true
            }
            "u", "unlinked" -> {
                state.unlinkedOnly = !state.unlinkedOnly
                true
            }
            "/", "f", "search" -> {
                state.filterQuery = if (parts.size > 1) parts.drop(1).joinToString(" ") else null
                true
            }
            "s", "status" -> {
                state.statusFilter = if (parts.size > 1) parts[1].uppercase() else null
                true
            }
            "all", "reset" -> {
                state.includeNoise = false
                state.unlinkedOnly = false
                state.filterQuery = null
                state.statusFilter = null
                true
            }
            "r", "rectify", "i", "inspect" -> {
                handleRectifyCommand(parts, allEmails)
                true
            }
            "h", "help" -> {
                printHelp()
                true
            }
            else -> {
                t.println(red("Unknown command: '${parts[0]}'. Type 'h' for help."))
                true
            }
        }
    }

    private fun handleRectifyCommand(parts: List<String>, allEmails: List<EmailRecord>) {
        if (parts.size <= 1) {
            t.println(yellow("Usage: r <messageId>"))
            return
        }
        val emailId = parts[1]
        val email = allEmails.firstOrNull { it.id.equals(emailId, ignoreCase = true) }
        if (email != null) {
            handleRectification(email)
        } else {
            t.println(red("Email message ID '$emailId' not found."))
        }
    }

    private fun printHelp() {
        t.println(
            """
            Commands:
              / <query>     - Search sender, subject, snippet, or app ID
              s <status>    - Filter by status (e.g. s interview_confirmation, s offer, s noise)
              u, unlinked   - Toggle unlinked emails only
              n, noise      - Toggle showing noise emails
              r <id>        - Inspect & rectify email attribution/status
              all, reset    - Clear active filters
              q, quit       - Exit emails view
            """.trimIndent(),
        )
    }

    private fun matchesFilter(email: EmailRecord, state: EmailFilterState): Boolean {
        val matchesNoise = state.includeNoise || email.status != "NOISE"
        val matchesUnlinked = !state.unlinkedOnly || email.applicationId.isNullOrBlank()
        val matchesStatus = state.statusFilter == null || email.status.equals(state.statusFilter, ignoreCase = true)
        val matchesQuery = state.filterQuery?.let { query ->
            val q = query.lowercase()
            email.id.lowercase().contains(q) ||
                email.from.lowercase().contains(q) ||
                email.subject.lowercase().contains(q) ||
                email.snippet.lowercase().contains(q) ||
                email.applicationId?.lowercase()?.contains(q) == true
        } ?: true
        return matchesNoise && matchesUnlinked && matchesStatus && matchesQuery
    }

    private fun loadEmails(): List<EmailRecord> {
        val firestore = TerminalApp.remoteInstance ?: return loadEmailsFromInboxCache()
        val snap = firestore.collection("emails").get().get()
        return snap.documents.map { doc ->
            val data = doc.data
            EmailRecord(
                id = doc.id,
                from = (data["from"] as? String).orEmpty(),
                subject = (data["subject"] as? String).orEmpty(),
                snippet = (data["snippet"] as? String).orEmpty(),
                receivedAt = (data["receivedAt"] as? String).orEmpty(),
                status = (data["status"] as? String) ?: "UNCLASSIFIED",
                applicationId = data["applicationId"] as? String,
                companyId = data["companyId"] as? String,
            )
        }
    }

    private fun loadEmailsFromInboxCache(): List<EmailRecord> {
        val inboxFile = listOf(
            File(repoRoot, "generated/gmail-inbox.json"),
            File("generated/gmail-inbox.json"),
            File("../generated/gmail-inbox.json"),
        ).firstOrNull { it.exists() } ?: return emptyList()
        val parsed = Json { ignoreUnknownKeys = true }.parseToJsonElement(inboxFile.readText()).jsonObject
        val arr = parsed["messages"]?.jsonArray ?: return emptyList()
        return arr.map { elem ->
            val obj = elem.jsonObject
            EmailRecord(
                id = obj["messageId"]?.jsonPrimitive?.content.orEmpty(),
                from = obj["sender"]?.jsonPrimitive?.content.orEmpty(),
                subject = obj["subject"]?.jsonPrimitive?.content.orEmpty(),
                snippet = obj["snippet"]?.jsonPrimitive?.content.orEmpty(),
                receivedAt = obj["receivedAt"]?.jsonPrimitive?.content.orEmpty(),
                status = "UNCLASSIFIED",
                applicationId = null,
                companyId = null,
            )
        }
    }

    private fun renderHeader(shown: Int, total: Int, state: EmailFilterState) {
        t.println()
        val badges = buildList {
            if (state.unlinkedOnly) add(yellow("[UNLINKED ONLY]"))
            if (state.includeNoise) add(magenta("[NOISE INCLUDED]"))
            state.statusFilter?.let { add(cyan("[STATUS: $it]")) }
            state.filterQuery?.let { add(green("[QUERY: '$it']")) }
        }

        t.println(
            t.render(
                Panel(
                    content = bold(brightBlue("AI Job Search Tracker — Email Evidence & Rectification")) + "\n" +
                        dim("Classify evidence, assign applications, filter noise • ") +
                        white("$shown shown") + dim(" of ") + bold("$total total") +
                        if (badges.isNotEmpty()) " " + badges.joinToString(" ") else "",
                    title = cyan("★ Email Evidence ★"),
                ),
            ),
        )
    }

    private fun renderEmailTable(emails: List<EmailRecord>) {
        if (emails.isEmpty()) {
            t.println(gray("No emails match current filter."))
            return
        }

        val tbl = table {
            header {
                row(cyan("Message ID"), cyan("Date"), cyan("Status"), cyan("From"), cyan("Subject"), cyan("Linked App"))
            }
            body {
                emails.take(EMAIL_TABLE_DISPLAY_LIMIT).forEach { e ->
                    val statusColor = statusColorFor(e.status)
                    val appDisplay = e.applicationId?.let { bold(cyan(it.take(APP_ID_PREVIEW_CHARS))) } ?: dim("unlinked")
                    row(
                        dim(e.id.take(MESSAGE_ID_PREVIEW_CHARS)),
                        e.receivedAt.take(DATE_PREVIEW_CHARS),
                        statusColor(e.status.take(STATUS_PREVIEW_CHARS)),
                        e.from.take(FROM_PREVIEW_CHARS),
                        e.subject.take(SUBJECT_PREVIEW_CHARS),
                        appDisplay,
                    )
                }
            }
        }
        t.println(t.render(tbl))
        if (emails.size > EMAIL_TABLE_DISPLAY_LIMIT) {
            t.println(dim("... and ${emails.size - EMAIL_TABLE_DISPLAY_LIMIT} more (use / <query> or s <status> to narrow)"))
        }
    }

    private fun statusColorFor(status: String) = when (status) {
        "OFFER" -> green
        "INTERVIEW_REQUEST", "INTERVIEW_CONFIRMATION" -> brightBlue
        "ASSESSMENT" -> magenta
        "ACKNOWLEDGEMENT" -> cyan
        "REJECTION" -> red
        "NOISE" -> gray
        else -> yellow
    }

    private fun handleRectification(email: EmailRecord) {
        printEmailInspectionHeader(email)
        t.print(brightBlue("select option [1-4, b] > "))
        if (!scanner.hasNextLine()) return
        when (scanner.nextLine().trim()) {
            "1" -> promptAndReassignApplication(email)
            "2" -> promptAndChangeStatus(email)
            "3" -> executeRectify(email.id, null, "NOISE")
            "4" -> executeRectify(email.id, null, email.status)
            else -> t.println("Cancelled.")
        }
    }

    private fun printEmailInspectionHeader(email: EmailRecord) {
        t.println()
        t.println(cyan("─── EMAIL INSPECTION: ${email.id} ───"))
        t.println("${bold("From:")} ${email.from}")
        t.println("${bold("Date:")} ${email.receivedAt}")
        t.println("${bold("Subject:")} ${bold(email.subject)}")
        t.println("${bold("Status:")} ${cyan(email.status)}")
        t.println("${bold("Linked Application:")} ${email.applicationId ?: dim("unlinked")}")
        t.println("${bold("Snippet:")}\n${dim(email.snippet.take(SNIPPET_PREVIEW_CHARS))}")
        t.println()
        t.println(
            """
            Rectification Options:
              [1] Reassign to Application
              [2] Change Status (Acknowledgement, Interview, Assessment, Offer, Rejection, Correspondence)
              [3] Mark as NOISE (unlinks from application)
              [4] Unlink from Application (keep status)
              [b] Cancel / Back
            """.trimIndent(),
        )
    }

    private fun promptAndReassignApplication(email: EmailRecord) {
        t.print(brightBlue("Enter target applicationId (e.g. pnc-principal-android) > "))
        if (!scanner.hasNextLine()) return
        val targetApp = scanner.nextLine().trim()
        if (targetApp.isNotBlank()) {
            executeRectify(email.id, targetApp, email.status)
        }
    }

    private fun promptAndChangeStatus(email: EmailRecord) {
        t.println(
            """
            Statuses:
              [1] ACKNOWLEDGEMENT
              [2] INTERVIEW_REQUEST
              [3] INTERVIEW_CONFIRMATION
              [4] ASSESSMENT
              [5] OFFER
              [6] REJECTION
              [7] CORRESPONDENCE
              [8] UNCLASSIFIED
            """.trimIndent(),
        )
        t.print(brightBlue("select status [1-8] > "))
        if (!scanner.hasNextLine()) return
        val newStatus = STATUS_CHOICE_MAP[scanner.nextLine().trim()] ?: "UNCLASSIFIED"
        executeRectify(email.id, email.applicationId, newStatus)
    }

    private fun executeRectify(messageId: String, targetAppId: String?, status: String) {
        val firestore = TerminalApp.remoteInstance ?: run {
            t.println(red("Cannot write rectification in offline/cache mode."))
            return
        }

        t.println(dim("Applying transactional rectification..."))
        try {
            applyRectificationTransaction(firestore, messageId, targetAppId, status)
        } catch (e: ExecutionException) {
            t.println(red("Error applying rectification: ${e.message}"))
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            t.println(red("Interrupted applying rectification: ${e.message}"))
        } catch (e: FirestoreException) {
            t.println(red("Error applying rectification: ${e.message}"))
        } catch (e: IllegalStateException) {
            t.println(red("Error applying rectification: ${e.message}"))
        }
    }

    private fun applyRectificationTransaction(
        firestore: Firestore,
        messageId: String,
        targetAppId: String?,
        status: String,
    ) {
        val emailRef = firestore.collection("emails").document(messageId)
        val emailSnap = emailRef.get().get()
        val previousAppId = if (emailSnap.exists()) emailSnap.getString("applicationId") else null

        var resolvedCompanyId: String? = null
        if (!targetAppId.isNullOrBlank()) {
            val appDoc = firestore.collection("applications").document(targetAppId).get().get()
            if (!appDoc.exists()) {
                t.println(red("Target application '$targetAppId' does not exist in Firestore."))
                return
            }
            resolvedCompanyId = appDoc.getString("companyId")
        }

        firestore.runTransaction { tx ->
            if (!previousAppId.isNullOrBlank() && previousAppId != targetAppId) {
                unlinkEmailFromApplication(tx, firestore, previousAppId, messageId)
            }
            if (!targetAppId.isNullOrBlank() && targetAppId != previousAppId) {
                linkEmailToApplication(tx, firestore, targetAppId, messageId)
            }
            tx.set(
                emailRef,
                mapOf(
                    "id" to messageId,
                    "status" to status,
                    "applicationId" to targetAppId,
                    "companyId" to resolvedCompanyId,
                    "rectifiedAt" to Instant.now().toString(),
                    "updatedAt" to Instant.now().toString(),
                ),
                SetOptions.merge(),
            )
            null
        }.get()
        t.println(green("✓ Rectified $messageId: status=$status, app=${targetAppId ?: "none"}"))
    }

    private fun unlinkEmailFromApplication(
        tx: com.google.cloud.firestore.Transaction,
        firestore: Firestore,
        previousAppId: String,
        messageId: String,
    ) {
        val prevRef = firestore.collection("applications").document(previousAppId)
        val prevSnap = tx.get(prevRef).get()
        if (!prevSnap.exists()) return
        val ids = ((prevSnap.get("emailMessageIds") as? List<*>) ?: emptyList<Any>())
            .map { it.toString() }
            .filter { it != messageId }
        tx.update(prevRef, mapOf("emailMessageIds" to ids, "updatedAt" to Timestamp.now()))
    }

    private fun linkEmailToApplication(
        tx: com.google.cloud.firestore.Transaction,
        firestore: Firestore,
        targetAppId: String,
        messageId: String,
    ) {
        val targetRef = firestore.collection("applications").document(targetAppId)
        val targetSnap = tx.get(targetRef).get()
        if (!targetSnap.exists()) return
        val ids = ((targetSnap.get("emailMessageIds") as? List<*>) ?: emptyList<Any>())
            .map { it.toString() }
            .toMutableSet()
        ids.add(messageId)
        tx.update(targetRef, mapOf("emailMessageIds" to ids.toList(), "updatedAt" to Timestamp.now()))
    }

    private val STATUS_CHOICE_MAP = mapOf(
        "1" to "ACKNOWLEDGEMENT",
        "2" to "INTERVIEW_REQUEST",
        "3" to "INTERVIEW_CONFIRMATION",
        "4" to "ASSESSMENT",
        "5" to "OFFER",
        "6" to "REJECTION",
        "7" to "CORRESPONDENCE",
    )
}
