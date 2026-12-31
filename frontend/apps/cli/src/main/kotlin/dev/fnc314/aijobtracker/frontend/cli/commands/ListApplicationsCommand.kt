package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.table.ColumnWidth
import com.github.ajalt.mordant.table.table
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.firestore.Query
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * CLI command that lists tracked job applications with optional status, open, limit, and JSON filters.
 */
internal class ListApplicationsCommand : CliktCommand(name = "list") {
  private val statuses: List<String> by option("--status", help = "Filter by status (repeatable)").multiple()
  private val openOnly: Boolean by option("--open", help = "Only open applications").flag(default = false)
  private val limit: Int? by option("--limit", help = "Max results to return").int()
  private val jsonOutput: Boolean by option("--json", help = "Output as JSON").flag(default = false)

  override fun run() {
    val t = Terminal(nonInteractiveWidth = TERMINAL_WIDTH)
    val docs = fetchApplications()
    if (jsonOutput) {
      val jsonList = docs.map { doc ->
        JsonObject(doc.mapValues { (_, v) -> JsonPrimitive(v?.toString()) })
      }
      t.println(Json.encodeToString(jsonList))
      return
    }
    if (docs.isEmpty()) {
      t.println(gray("No applications found matching criteria."))
      return
    }
    renderApplicationsTable(docs, t)
  }

  private fun fetchApplications(): List<Map<String, Any?>> {
    val db = RemoteDataSourceProvider.remote
    var query = db.collection("applications") as Query
    val distinctStatuses = statuses.distinct()
    when {
      distinctStatuses.size == 1 -> query = query.whereEqualTo("status", distinctStatuses.single())
      distinctStatuses.size > 1 -> query = query.whereIn("status", distinctStatuses)
    }
    if (openOnly) {
      query = query.whereEqualTo("isOpen", true)
    }
    limit?.takeIf { it > 0 }?.let { query = query.limit(it) }

    return query.get().get().documents.map { doc ->
      doc.data.toMutableMap().apply { put("id", doc.id) }
    }
  }

  private fun renderApplicationsTable(docs: List<Map<String, Any?>>, t: Terminal) {
    t.updateSize()
    val tbl = table {
      column(0) { width = ColumnWidth.Fixed(ID_COLUMN_WIDTH) }
      column(1) { width = ColumnWidth.Expand(1f) }
      column(2) { width = ColumnWidth.Expand(1f) }
      header {
        row(cyan("ID"), cyan("Company"), cyan("Role"), cyan("Status"), cyan("Fit"), cyan("Emails"))
      }
      body {
        docs.forEach { doc ->
          val emailList = (doc["emailMessageIds"] as? List<*>) ?: emptyList<Any>()
          val emailsBadge = if (emailList.isNotEmpty()) {
            green("${emailList.size} linked")
          } else {
            gray("-")
          }
          row(
            doc["id"]?.toString() ?: "",
            doc["company"]?.toString() ?: "",
            doc["role"]?.toString() ?: "",
            formatStatus(doc["status"]?.toString() ?: ""),
            doc["fitRating"]?.toString() ?: "-",
            emailsBadge,
          )
        }
      }
    }
    t.println(tbl)
  }

  private fun formatStatus(docStatus: String): String = when (docStatus.uppercase()) {
    "APPLIED", "OFFER", "HIRED" -> green(docStatus)
    "INTERVIEW" -> yellow(docStatus)
    else -> docStatus
  }

  private companion object {
    private const val TERMINAL_WIDTH = 200
    private const val ID_COLUMN_WIDTH = 40
  }
}
