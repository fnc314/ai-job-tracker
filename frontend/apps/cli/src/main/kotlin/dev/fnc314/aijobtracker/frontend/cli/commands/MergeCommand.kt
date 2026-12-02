package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider

internal class MergeCommand : CliktCommand(name = "merge") {
    private val canonicalId: String by argument("canonical", help = "Canonical application slug ID (the record to keep)")
    private val duplicateId: String by argument("duplicate", help = "Duplicate application slug ID (the record to merge and delete)")
    private val dryRun: Boolean by option("--dry-run", help = "Show what would be merged without making changes").flag()
    private val note: String? by option("--note", help = "Optional context note for the merge event")

    override fun run() {
        val t = Terminal()
        if (!dryRun) {
            RemoteDataSourceProvider.assertWritesAllowed("merge applications")
        }
        if (canonicalId == duplicateId) {
            t.println(yellow("Canonical and duplicate IDs are the same. Nothing to merge."))
            return
        }

        val db = RemoteDataSourceProvider.remote
        val appsCollection = db.collection("applications")
        val canonicalRef = appsCollection.document(canonicalId)
        val duplicateRef = appsCollection.document(duplicateId)
        val canonicalSnap = canonicalRef.get().get()
        val duplicateSnap = duplicateRef.get().get()

        if (!canonicalSnap.exists()) {
            t.println(red("Canonical application not found: $canonicalId"))
            return
        }
        if (!duplicateSnap.exists()) {
            t.println(red("Duplicate application not found: $duplicateId"))
            return
        }

        t.println(yellow("Merging '$duplicateId' into '$canonicalId'..."))
        val duplicateEmails = (duplicateSnap.get("emailMessageIds") as? List<*>)?.map { it.toString() }.orEmpty()
        val canonicalEmails = (canonicalSnap.get("emailMessageIds") as? List<*>)?.map { it.toString() }.orEmpty()
        val newEmails = duplicateEmails.filter { it !in canonicalEmails }
        previewEmailMoves(newEmails, t)

        if (dryRun) {
            t.println(green("✓ Dry run complete. No changes made."))
            t.println(yellow("Run without --dry-run to execute the merge (requires TRACKER_ALLOW_WRITES=1)"))
            return
        }

        executeMerge(db, canonicalRef, duplicateRef, newEmails, t)
    }

    private fun previewEmailMoves(newEmails: List<String>, t: Terminal) {
        if (newEmails.isEmpty()) return
        t.println(yellow("  → Moving ${newEmails.size} email(s) from duplicate to canonical"))
        newEmails.forEach { emailId -> t.println(yellow("    - $emailId")) }
    }

    private fun executeMerge(
        db: Firestore,
        canonicalRef: DocumentReference,
        duplicateRef: DocumentReference,
        newEmails: List<String>,
        t: Terminal,
    ) {
        val emailsCollection = db.collection("emails")
        newEmails.forEach { emailId ->
            emailsCollection.document(emailId).update("applicationId", canonicalId).get()
        }

        val eventsCopied = copySubcollection(duplicateRef, canonicalRef, "events") { data ->
            data["ts"] = Timestamp.now()
            val prefix = if (note.isNullOrBlank()) "" else "$note "
            data["note"] = "$prefix(merged from $duplicateId)"
        }
        val artifactsCopied = copySubcollection(duplicateRef, canonicalRef, "artifacts") { data ->
            data["ts"] = Timestamp.now()
        }

        appendMergeEvent(canonicalRef)
        val updates = mutableMapOf<String, Any>("updatedAt" to Timestamp.now())
        if (newEmails.isNotEmpty()) {
            updates["emailMessageIds"] = FieldValue.arrayUnion(*newEmails.toTypedArray())
        }
        canonicalRef.update(updates).get()
        duplicateRef.delete().get()

        printMergeSummary(newEmails.size, eventsCopied, artifactsCopied, t)
    }

    private fun copySubcollection(
        source: DocumentReference,
        target: DocumentReference,
        collectionName: String,
        transform: (MutableMap<String, Any>) -> Unit,
    ): Int {
        val docs = source.collection(collectionName).get().get().documents
        for (snap in docs) {
            val data = snap.data.toMutableMap()
            transform(data)
            target.collection(collectionName).document().set(data).get()
        }
        return docs.size
    }

    private fun appendMergeEvent(canonicalRef: DocumentReference) {
        val mergeEventRef = canonicalRef.collection("events").document()
        val noteSuffix = if (note.isNullOrBlank()) "" else ": $note"
        mergeEventRef.set(
            mapOf(
                "eventId" to mergeEventRef.id,
                "ts" to Timestamp.now(),
                "eventType" to "IMPORT",
                "actor" to "USER",
                "note" to "Merged duplicate application '$duplicateId' into this record$noteSuffix",
            ),
        ).get()
    }

    private fun printMergeSummary(emailCount: Int, eventsCopied: Int, artifactsCopied: Int, t: Terminal) {
        t.println(green("✓ Merged '$duplicateId' into '$canonicalId'"))
        if (emailCount > 0) t.println(green("  → $emailCount email(s) moved"))
        if (eventsCopied > 0) t.println(green("  → $eventsCopied event(s) copied"))
        if (artifactsCopied > 0) t.println(green("  → $artifactsCopied artifact(s) copied"))
        t.println(green("  → Duplicate record deleted"))
    }
}
