package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.table.table
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.Query
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.format.DateTimeParseException

private const val PROPOSAL_TERMINAL_WIDTH = 200

/**
 * Top-level Clikt command managing proposals (`proposals list`, `proposals show`, `proposals approve`, `proposals reject`, `proposals expire`).
 */
public class ProposalCommand : CliktCommand(name = "proposals") {
    init {
        subcommands(
            ListProposalsCommand(),
            ShowProposalCommand(),
            ApproveProposalCommand(),
            RejectProposalCommand(),
            ExpireProposalsCommand(),
            EditProposalCommand(),
            PurgeProposalsCommand(),
        )
    }

    override fun run(): Unit = Unit
}

internal class ListProposalsCommand : CliktCommand(name = "list") {
    private val state: String? by option("--state", help = "Filter by state (e.g. PENDING, APPROVED, REJECTED)")
    private val jsonOutput: Boolean by option("--json", help = "Output as JSON").flag(default = false)

    override fun run() {
        val t = Terminal(nonInteractiveWidth = PROPOSAL_TERMINAL_WIDTH)
        val db = RemoteDataSourceProvider.remote
        var query = db.collection("pending-proposals") as Query

        state?.takeIf { it.isNotBlank() }?.let { raw ->
            query = query.whereEqualTo("state", raw.removePrefix("proposal:").uppercase())
        }

        val docs = query.get().get().documents.map { doc ->
            doc.data.toMutableMap().apply { put("proposalId", doc.id) }
        }.sortedByDescending { (it["createdAt"] ?: it["collectedAt"])?.toString().orEmpty() }

        if (jsonOutput) {
            val jsonList = docs.map { doc ->
                JsonObject(doc.mapValues { (_, v) -> JsonPrimitive(v?.toString()) })
            }
            t.println(Json.encodeToString(jsonList))
            return
        }
        if (docs.isEmpty()) {
            t.println(gray("No proposals found."))
            return
        }
        renderProposalsTable(docs, t)
    }

    private fun renderProposalsTable(docs: List<Map<String, Any?>>, t: Terminal) {
        t.println(
            table {
                header {
                    row("Proposal ID", "State", "Changes", "Unmatched", "Created At", "Reviewed By")
                }
                body {
                    docs.forEach { doc ->
                        val pId = (doc["proposalId"] as? String)?.take(PROPOSAL_ID_DISPLAY_LENGTH) ?: "-"
                        val st = (doc["state"] as? String) ?: "PENDING"
                        val changes = ((doc["changes"] as? List<*>)?.size ?: 0).toString()
                        val unmatched = ((doc["unmatched"] as? List<*>)?.size ?: 0).toString()
                        val createdAt = (doc["createdAt"] ?: doc["collectedAt"])?.toString()
                            ?.take(CREATED_AT_DISPLAY_LENGTH)
                            ?: "-"
                        val reviewedBy = (doc["reviewedBy"] as? String) ?: "-"
                        row(pId, formatProposalState(st), changes, unmatched, createdAt, reviewedBy)
                    }
                }
            },
        )
    }

    private fun formatProposalState(st: String): String = when (st.uppercase()) {
        "PENDING" -> yellow(st)
        "APPROVED" -> green(st)
        "REJECTED" -> red(st)
        else -> gray(st)
    }

    private companion object {
        private const val PROPOSAL_ID_DISPLAY_LENGTH = 36
        private const val CREATED_AT_DISPLAY_LENGTH = 19
    }
}

internal class ShowProposalCommand : CliktCommand(name = "show") {
    private val proposalId: String by argument("id", help = "Proposal ID")

    override fun run() {
        val t = Terminal(nonInteractiveWidth = PROPOSAL_TERMINAL_WIDTH)
        val snap = RemoteDataSourceProvider.remote
            .collection("pending-proposals")
            .document(proposalId)
            .get()
            .get()
        if (!snap.exists()) {
            t.println(red("Proposal not found: $proposalId"))
            return
        }

        val data = snap.data ?: emptyMap<String, Any?>()
        val state = (data["state"] as? String) ?: "UNKNOWN"
        t.println(cyan("Proposal $proposalId [${state.uppercase()}]"))
        t.println(
            gray(
                "Created: ${data["createdAt"] ?: data["collectedAt"]}, " +
                    "Reviewed: ${data["reviewedAt"] ?: "-"}, ReviewedBy: ${data["reviewedBy"] ?: "-"}",
            ),
        )

        @Suppress("UNCHECKED_CAST")
        val changes = data["changes"] as? List<Map<String, Any?>> ?: emptyList()
        renderChanges(changes, t)

        @Suppress("UNCHECKED_CAST")
        val unmatched = data["unmatched"] as? List<Map<String, Any?>> ?: emptyList()
        renderUnmatched(unmatched, t)
    }

    private fun renderChanges(changes: List<Map<String, Any?>>, t: Terminal) {
        t.println("\nProposed Changes (${changes.size}):")
        if (changes.isEmpty()) {
            t.println(gray("  None"))
            return
        }
        changes.forEachIndexed { i, c ->
            val appId = (c["applicationId"] as? String) ?: c["discoveredCompany"] ?: "Unknown"
            val eventType = c["eventType"] ?: c["event"] ?: "STATUS_UPDATE"
            val sFrom = c["statusFrom"] ?: "-"
            val sTo = c["statusTo"] ?: "-"
            val conf = c["confidence"] ?: "MEDIUM_CONFIDENCE"
            val email = c["sourceEmail"] as? Map<*, *>
            val subject = email?.get("subject") ?: "-"
            t.println("  [${i + 1}] $appId: $eventType ($sFrom -> $sTo) [$conf]")
            t.println(gray("      Subject: $subject"))
        }
    }

    private fun renderUnmatched(unmatched: List<Map<String, Any?>>, t: Terminal) {
        if (unmatched.isEmpty()) return
        t.println("\nUnmatched Messages (${unmatched.size}):")
        unmatched.take(UNMATCHED_PREVIEW_LIMIT).forEach { u ->
            val sender = u["sender"] ?: "-"
            val subject = u["subject"] ?: "-"
            val reason = u["reason"] ?: "-"
            t.println("  - From: $sender | $subject | $reason")
        }
        if (unmatched.size > UNMATCHED_PREVIEW_LIMIT) {
            t.println(gray("  ... and ${unmatched.size - UNMATCHED_PREVIEW_LIMIT} more"))
        }
    }

    private companion object {
        private const val UNMATCHED_PREVIEW_LIMIT = 10
    }
}

internal class ApproveProposalCommand : CliktCommand(name = "approve") {
    private val proposalId: String? by argument("id", help = "Proposal ID").optional()
    private val yes: Boolean by option("-y", "--yes", help = "Skip confirmation").flag(default = false)
    private val note: String? by option("--note", help = "Resolution note")
    private val only: String? by option("--only", help = "Comma-separated change indexes (1-based) to approve")

    override fun run() {
        val t = Terminal()
        RemoteDataSourceProvider.assertWritesAllowed("proposal approval")

        val targetId = proposalId ?: run {
            t.println(red("Proposal ID required."))
            return
        }

        val db = RemoteDataSourceProvider.remote
        val docRef = db.collection("pending-proposals").document(targetId)
        val snap = docRef.get().get()
        if (!snap.exists()) {
            t.println(red("Proposal not found: $targetId"))
            return
        }

        val data = snap.data ?: emptyMap<String, Any?>()
        val state = (data["state"] as? String) ?: "PENDING"
        if (state != "PENDING") {
            t.println(red("Proposal $targetId is already $state"))
            return
        }

        val selectedIndexes = only?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.toSet()
        @Suppress("UNCHECKED_CAST")
        val changes = data["changes"] as? List<Map<String, Any?>> ?: emptyList()

        val approved = mutableListOf<Map<String, Any?>>()
        val skipped = mutableListOf<Map<String, Any?>>()
        for ((idx0, change) in changes.withIndex()) {
            processChangeItem(db, idx0 + 1, change, selectedIndexes, approved, skipped)
        }

        val resolution = "approved ${approved.size} change(s)"
        docRef.set(
            mapOf(
                "state" to "APPROVED",
                "reviewedAt" to Instant.now().toString(),
                "reviewedBy" to "actor:user",
                "resolution" to (note ?: resolution),
            ),
            SetOptions.merge(),
        ).get()
        t.println(green("✓ Successfully approved proposal $targetId ($resolution, ${skipped.size} skipped)"))
    }

    private fun processChangeItem(
        db: Firestore,
        idx: Int,
        change: Map<String, Any?>,
        selectedIndexes: Set<Int>?,
        approved: MutableList<Map<String, Any?>>,
        skipped: MutableList<Map<String, Any?>>,
    ) {
        if (selectedIndexes != null && idx !in selectedIndexes) {
            skipped.add(mapOf("index" to idx, "reason" to "not selected"))
            return
        }

        val appId = change["applicationId"] as? String
        if (appId.isNullOrBlank()) {
            skipped.add(mapOf("index" to idx, "reason" to "unsupported lead or non-app change in cli runner"))
            return
        }

        val appRef = db.collection("applications").document(appId)
        val appSnap = appRef.get().get()
        if (!appSnap.exists()) {
            skipped.add(mapOf("applicationId" to appId, "reason" to "application record not found"))
            return
        }

        val eventType = (change["eventType"] as? String) ?: (change["event"] as? String) ?: "ADD_NOTE"
        val statusTo = change["statusTo"] as? String
        val currentStatus = appSnap.data?.get("status") as? String
        if (statusTo != null && currentStatus == statusTo) {
            skipped.add(mapOf("applicationId" to appId, "reason" to "already $currentStatus; $eventType would duplicate it"))
            return
        }

        val eventId = applyApprovedChange(appRef, eventType, statusTo, change["sourceEmail"] as? Map<*, *>)
        approved.add(mapOf("applicationId" to appId, "eventId" to eventId, "type" to eventType))
    }

    private fun applyApprovedChange(
        appRef: DocumentReference,
        eventType: String,
        statusTo: String?,
        sourceEmail: Map<*, *>?,
    ): String {
        val eventDoc = appRef.collection("events").document()
        val now = Timestamp.now()
        val messageId = sourceEmail?.get("messageId") as? String
        val evData = mutableMapOf<String, Any?>(
            "eventId" to eventDoc.id,
            "ts" to now,
            "date" to now.toDate().toInstant().toString().substringBefore("T"),
            "eventType" to eventType,
            "actor" to "EMAIL_SYNC",
            "statusTo" to statusTo,
            "note" to (sourceEmail?.get("subject") ?: note),
        )
        messageId?.let { evData["emailMessageId"] = it }
        eventDoc.set(evData).get()

        val updateMap = mutableMapOf<String, Any>("updatedAt" to now)
        statusTo?.let { updateMap["status"] = it }
        appRef.set(updateMap, SetOptions.merge()).get()
        return eventDoc.id
    }
}

internal class RejectProposalCommand : CliktCommand(name = "reject") {
    private val proposalId: String by argument("id", help = "Proposal ID")
    private val reason: String? by option("--reason", help = "Rejection reason")

    override fun run() {
        val t = Terminal()
        RemoteDataSourceProvider.assertWritesAllowed("proposal rejection")

        val docRef = RemoteDataSourceProvider.remote.collection("pending-proposals").document(proposalId)
        val snap = docRef.get().get()
        if (!snap.exists()) {
            t.println(red("Proposal not found: $proposalId"))
            return
        }

        val state = (snap.data?.get("state") as? String) ?: "PENDING"
        if (state != "PENDING") {
            t.println(red("Proposal $proposalId is already $state"))
            return
        }

        val res = reason ?: "rejected by user"
        docRef.set(
            mapOf(
                "state" to "REJECTED",
                "reviewedAt" to Instant.now().toString(),
                "reviewedBy" to "actor:user",
                "resolution" to res,
            ),
            SetOptions.merge(),
        ).get()
        t.println(green("✓ Rejected proposal $proposalId ($res)"))
    }
}

internal class ExpireProposalsCommand : CliktCommand(name = "expire") {
    override fun run() {
        val t = Terminal()
        RemoteDataSourceProvider.assertWritesAllowed("proposal expiration")

        val db = RemoteDataSourceProvider.remote
        val snapshot = db.collection("pending-proposals").whereEqualTo("state", "PENDING").get().get()
        val now = Instant.now()
        var count = 0

        for (doc in snapshot.documents) {
            val dueAt = parseProposalDueAt(doc.id, doc.getString("dueAt"))
            if (dueAt != null && dueAt.isBefore(now)) {
                doc.reference.set(
                    mapOf(
                        "state" to "EXPIRED",
                        "reviewedAt" to now.toString(),
                        "reviewedBy" to "actor:system",
                        "resolution" to "expired past dueAt",
                    ),
                    SetOptions.merge(),
                ).get()
                count++
            }
        }
        t.println(green("✓ Expired $count pending proposal(s)"))
    }

    private fun parseProposalDueAt(proposalId: String, dueAtStr: String?): Instant? {
        if (dueAtStr == null) return null
        return try {
            Instant.parse(dueAtStr)
        } catch (e: DateTimeParseException) {
            System.err.println("Warning: ignoring invalid dueAt '$dueAtStr' on proposal $proposalId: ${e.message}")
            null
        }
    }
}

internal class EditProposalCommand : CliktCommand(name = "edit") {
    private val proposalId: String by argument("id", help = "Proposal ID to edit")
    private val item: String? by option("--item", "-i", help = "1-based index of the change item to edit or remove")
    private val event: String? by option("--event", help = "Change eventType (e.g. REJECT, SCREEN, OFFER, INTERVIEW, RECEIVED, LEAD)")
    private val statusTo: String? by option("--status-to", help = "Target status transition (e.g. REJECTED, INTERVIEWING, OFFER, CONSIDERING, or NONE)")
    private val appId: String? by option("--app-id", help = "Target application ID")
    private val remove: Boolean by option("--remove", help = "Remove this change item from the proposal").flag(default = false)
    private val note: String? by option("--note", help = "Reason for the edit")

    override fun run() {
        val t = Terminal()
        RemoteDataSourceProvider.assertWritesAllowed("proposal edit")

        val index1 = item?.toIntOrNull()
        if (index1 == null || index1 < 1) {
            t.println(red("Error: --item <1-based index> is required (e.g. --item 1)"))
            return
        }

        val docRef = RemoteDataSourceProvider.remote.collection("pending-proposals").document(proposalId)
        val snap = docRef.get().get()
        if (!snap.exists()) {
            t.println(red("Proposal not found: $proposalId"))
            return
        }

        val data = snap.data ?: emptyMap<String, Any?>()
        val state = (data["state"] as? String) ?: "PENDING"
        if (state != "PENDING") {
            t.println(red("Cannot edit proposal $proposalId: state is already $state"))
            return
        }

        @Suppress("UNCHECKED_CAST")
        val changes = ((data["changes"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.toMutableList())
            ?: mutableListOf()
        if (index1 > changes.size) {
            t.println(red("Invalid item index $index1. Proposal has ${changes.size} change(s)."))
            return
        }

        val targetIndex = index1 - 1
        if (remove) {
            removeProposalItem(docRef, data, changes, targetIndex, index1, t)
        } else {
            updateProposalItem(docRef, changes, targetIndex, index1, t)
        }
    }

    private fun removeProposalItem(
        docRef: DocumentReference,
        data: Map<String, Any?>,
        changes: MutableList<Map<String, Any?>>,
        targetIndex: Int,
        index1: Int,
        t: Terminal,
    ) {
        val targetChange = changes.removeAt(targetIndex)
        val sourceEmail = targetChange["sourceEmail"] as? Map<*, *>
        @Suppress("UNCHECKED_CAST")
        val unmatched = ((data["unmatched"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }?.toMutableList())
            ?: mutableListOf()
        if (sourceEmail != null) {
            unmatched.add(
                mapOf(
                    "sender" to sourceEmail["sender"],
                    "subject" to sourceEmail["subject"],
                    "receivedAt" to sourceEmail["receivedAt"],
                    "snippet" to sourceEmail["snippet"],
                    "reason" to (note ?: "Removed during proposal edit (not a valid job change)"),
                ),
            )
        }
        docRef.set(
            mapOf(
                "changes" to changes,
                "unmatched" to unmatched,
                "updatedAt" to Instant.now().toString(),
            ),
            SetOptions.merge(),
        ).get()
        t.println(green("✓ Removed item [$index1] from proposal $proposalId (${changes.size} changes remaining)"))
    }

    private fun updateProposalItem(
        docRef: DocumentReference,
        changes: MutableList<Map<String, Any?>>,
        targetIndex: Int,
        index1: Int,
        t: Terminal,
    ) {
        val targetChange = changes[targetIndex].toMutableMap()
        event?.let { targetChange["eventType"] = it.uppercase() }
        statusTo?.let { raw ->
            targetChange["statusTo"] = if (raw.equals("NONE", ignoreCase = true) || raw.isBlank()) {
                null
            } else {
                raw.uppercase()
            }
        }
        appId?.let {
            targetChange["applicationId"] = it
            targetChange["leadCompany"] = null
            targetChange["leadChannel"] = null
        }
        targetChange["confidence"] = "HIGH_CONFIDENCE"
        note?.let { targetChange["editNote"] = it }
        changes[targetIndex] = targetChange

        docRef.set(
            mapOf("changes" to changes, "updatedAt" to Instant.now().toString()),
            SetOptions.merge(),
        ).get()
        t.println(
            green(
                "✓ Updated item [$index1] in proposal $proposalId: " +
                    "eventType=${targetChange["eventType"]}, statusTo=${targetChange["statusTo"]}, " +
                    "appId=${targetChange["applicationId"]}",
            ),
        )
    }
}

internal class PurgeProposalsCommand : CliktCommand(name = "purge") {
    private val state: String? by option("--state", help = "Filter state to purge (default: PENDING)")
    private val force: Boolean by option("--force", "-f", help = "Bypass confirmation prompt").flag(default = false)

    override fun run() {
        val t = Terminal(nonInteractiveWidth = PROPOSAL_TERMINAL_WIDTH)
        val allowWrites = System.getenv("TRACKER_ALLOW_WRITES") == "1"
        if (!allowWrites) {
            t.println(red("Error: Writes are disabled. Set TRACKER_ALLOW_WRITES=1 to purge proposals."))
            return
        }

        val db = RemoteDataSourceProvider.remote
        val targetState = (state ?: "PENDING").removePrefix("proposal:").uppercase()
        val docs = db.collection("pending-proposals")
            .whereEqualTo("state", targetState)
            .get()
            .get()
            .documents
        if (docs.isEmpty()) {
            t.println(gray("No proposals found with state $targetState."))
            return
        }

        var deletedCount = 0
        for (doc in docs) {
            doc.reference.delete().get()
            deletedCount++
        }
        t.println(green("✓ Successfully purged $deletedCount proposal(s) with state $targetState."))
    }
}
