package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentSnapshot
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import java.util.regex.Pattern

/**
 * Scans emails classified as CORRESPONDENCE and re-classifies them using improved patterns.
 * Updates both the email status and the application status when a better classification is found.
 */
internal class ReclassifyCommand : CliktCommand(name = "reclassify") {
    private val dryRun: Boolean by option("--dry-run", help = "Show what would be changed without making changes").flag()

    private val rejectionPatterns = listOf(
        Pattern.compile("\\bunfortunately\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("not moving forward", Pattern.CASE_INSENSITIVE),
        Pattern.compile("regret to inform", Pattern.CASE_INSENSITIVE),
        Pattern.compile("no longer under consideration", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\bnot selected\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("won't be moving forward", Pattern.CASE_INSENSITIVE),
        Pattern.compile("will not be moving forward", Pattern.CASE_INSENSITIVE),
        Pattern.compile("decided to (?:move forward|proceed) with other", Pattern.CASE_INSENSITIVE),
        Pattern.compile("decision to (?:move forward|proceed) with other", Pattern.CASE_INSENSITIVE),
        Pattern.compile("move forward with other candidates", Pattern.CASE_INSENSITIVE),
        Pattern.compile("difficult decision", Pattern.CASE_INSENSITIVE),
        Pattern.compile("other candidates were more aligned", Pattern.CASE_INSENSITIVE),
        Pattern.compile("application status", Pattern.CASE_INSENSITIVE),
        Pattern.compile("position (?:has been|was) filled", Pattern.CASE_INSENSITIVE),
    )

    private val offerPatterns = listOf(
        Pattern.compile("\\bjob offer\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("pleased to offer", Pattern.CASE_INSENSITIVE),
        Pattern.compile("offer letter", Pattern.CASE_INSENSITIVE),
        Pattern.compile("we would like to offer", Pattern.CASE_INSENSITIVE),
    )

    private val interviewPatterns = listOf(
        Pattern.compile("\\binterview\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("schedule (?:a )?(?:call|chat|conversation)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("phone screen", Pattern.CASE_INSENSITIVE),
    )

    private data class ReclassifyStats(var totalScanned: Int = 0, var reclassified: Int = 0)

    override fun run() {
        val t = Terminal()
        if (!dryRun) {
            RemoteDataSourceProvider.assertWritesAllowed("reclassify emails")
        }

        val db = RemoteDataSourceProvider.remote
        val emailsSnap = db.collection("emails").get().get()
        val appsCollection = db.collection("applications")
        val stats = ReclassifyStats()

        for (doc in emailsSnap.documents) {
            processEmailDoc(doc, appsCollection, stats, t)
        }

        val actionSummary = if (dryRun) "Dry run: scanned" else "Scanned"
        val resultVerb = if (dryRun) "would be reclassified" else "reclassified"
        t.println(green("✓ $actionSummary ${stats.totalScanned} CORRESPONDENCE emails, ${stats.reclassified} $resultVerb"))
    }

    private fun processEmailDoc(
        doc: DocumentSnapshot,
        appsCollection: CollectionReference,
        stats: ReclassifyStats,
        t: Terminal,
    ) {
        val data = doc.data ?: return
        if (data["status"] as? String != "CORRESPONDENCE") return

        stats.totalScanned++
        val subject = (data["subject"] as? String).orEmpty()
        val snippet = (data["snippet"] as? String).orEmpty()
        val appId = data["applicationId"] as? String ?: return
        val classification = classify("$subject $snippet") ?: return

        val (eventType, statusTo) = classification
        t.println(yellow("Email ${doc.id}: ${subject.take(SUBJECT_PREVIEW_MAX_CHARS)} -> $eventType/$statusTo (app: $appId)"))

        if (dryRun) {
            stats.reclassified++
            return
        }

        doc.reference.update("status", eventType, "updatedAt", Timestamp.now()).get()
        updateApplicationAndAppendEvent(appsCollection, appId, doc.id, eventType, statusTo, t)
        stats.reclassified++
    }

    private fun updateApplicationAndAppendEvent(
        appsCollection: CollectionReference,
        appId: String,
        emailDocId: String,
        eventType: String,
        statusTo: String,
        t: Terminal,
    ) {
        val appSnap = appsCollection.document(appId).get().get()
        if (!appSnap.exists()) {
            t.println(yellow("  ✗ Application $appId not found, skipping"))
            return
        }

        val currentAppStatus = appSnap.data?.get("status") as? String ?: return
        if (currentAppStatus == statusTo) {
            t.println(yellow("  - Application already at $statusTo, no change needed"))
            return
        }

        val isTerminal = statusTo in TERMINAL_RECLASSIFY_STATUSES
        appsCollection.document(appId).update(
            "status", statusTo,
            "isOpen", !isTerminal,
            "updatedAt", Timestamp.now(),
        ).get()
        t.println(green("  ✓ Application status updated: $currentAppStatus -> $statusTo"))

        val eventRef = appsCollection.document(appId).collection("events").document()
        eventRef.set(
            mapOf(
                "eventId" to eventRef.id,
                "ts" to Timestamp.now(),
                "eventType" to eventType,
                "actor" to "SYSTEM",
                "statusFrom" to currentAppStatus,
                "statusTo" to statusTo,
                "emailMessageId" to emailDocId,
                "note" to "Auto-reclassified from CORRESPONDENCE by reclassify command",
            ),
        ).get()
        t.println(green("  ✓ Timeline event added"))
    }

    private fun classify(combined: String): Pair<String, String>? = when {
        rejectionPatterns.any { it.matcher(combined).find() } -> "REJECT" to "REJECTED"
        offerPatterns.any { it.matcher(combined).find() } -> "OFFER" to "OFFER"
        interviewPatterns.any { it.matcher(combined).find() } -> "SCHEDULE_INTERVIEW" to "INTERVIEWING"
        else -> null
    }

    private companion object {
        private const val SUBJECT_PREVIEW_MAX_CHARS = 60
        private val TERMINAL_RECLASSIFY_STATUSES = setOf(
            "REJECTED",
            "APPLICATION_WITHDRAWN",
            "OFFER_DECLINED",
            "HIRED",
        )
    }
}
