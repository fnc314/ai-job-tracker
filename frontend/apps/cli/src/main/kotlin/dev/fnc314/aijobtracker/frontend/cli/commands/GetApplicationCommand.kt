package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.table.ColumnWidth
import com.github.ajalt.mordant.table.table
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.firestore.DocumentReference
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider

internal class GetApplicationCommand : CliktCommand(name = "get") {
    private val applicationId: String by argument("id", help = "Application slug ID")

    override fun run() {
        val t = Terminal(nonInteractiveWidth = TERMINAL_WIDTH)
        val docRef = RemoteDataSourceProvider.remote.collection("applications").document(applicationId)
        val snap = docRef.get().get()
        if (!snap.exists()) {
            t.println(yellow("Application not found: $applicationId"))
            return
        }

        val data = snap.data ?: emptyMap<String, Any?>()
        renderDetails(data, t)
        renderLinkedEmails(data, t)
        renderTimelineEvents(docRef, t)
    }

    private fun renderDetails(data: Map<String, Any?>, t: Terminal) {
        t.println(cyan("=== Application Details: $applicationId ==="))
        t.println("Company:       ${data["company"]}")
        t.println("Role:          ${data["role"]}")
        t.println("Status:        ${data["status"]}")
        t.println("Channel:       ${data["channel"]}")
        t.println("Location:      ${data["location"]}")
        t.println("Fit Rating:    ${data["fitRating"] ?: "-"}")
        t.println("Job URL:       ${data["jobUrl"] ?: "-"}")
        t.println("App URL:       ${data["jobApplicationUrl"] ?: "-"}")
        t.println("UUID:          ${data["uuid"] ?: "-"}")
    }

    private fun renderLinkedEmails(data: Map<String, Any?>, t: Terminal) {
        val emailIds = (data["emailMessageIds"] as? List<*>) ?: emptyList<Any>()
        t.println("\n" + cyan("--- Linked Email Messages (${emailIds.size}) ---"))
        if (emailIds.isEmpty()) {
            t.println(gray("No linked email messages."))
        } else {
            emailIds.forEach { emailId ->
                t.println("  • ${green(emailId.toString())}")
            }
        }
    }

    private fun renderTimelineEvents(docRef: DocumentReference, t: Terminal) {
        val eventsSnap = docRef.collection("events").orderBy("ts").get().get()
        t.println("\n" + cyan("--- Timeline Events (${eventsSnap.size()}) ---"))
        if (eventsSnap.isEmpty) {
            t.println(gray("No events recorded."))
            return
        }
        t.updateSize()
        val eventsTbl = table {
            column(0) { width = ColumnWidth.Fixed(TIMESTAMP_COLUMN_WIDTH) }
            column(NOTES_COLUMN_INDEX) { width = ColumnWidth.Expand(1f) }
            header {
                row(cyan("Date/Time"), cyan("Event Type"), cyan("Actor"), cyan("Email Message ID"), cyan("Notes"))
            }
            body {
                eventsSnap.documents.forEach { eventDoc ->
                    val ev = eventDoc.data
                    val ts = ev["ts"]?.toString() ?: ev["date"]?.toString() ?: ""
                    val type = ev["eventType"]?.toString() ?: ev["type"]?.toString() ?: ""
                    val actor = ev["actor"]?.toString() ?: ""
                    val emailMsgId = ev["emailMessageId"]?.toString() ?: "-"
                    val note = ev["note"]?.toString() ?: ""
                    row(ts, type, actor, emailMsgId, note)
                }
            }
        }
        t.println(eventsTbl)
    }

    private companion object {
        private const val TERMINAL_WIDTH = 200
        private const val TIMESTAMP_COLUMN_WIDTH = 25
        private const val NOTES_COLUMN_INDEX = 4
    }
}
