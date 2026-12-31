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
import java.util.Scanner

/**
 * Terminal UI renderer and interactive REPL for browsing and inspecting the job application pipeline.
 */
internal object TrackerPipelineView {
  private const val TIMESTAMP_PREVIEW_CHARS = 19

  /** Mutable filter, limit, and sort criteria for the interactive pipeline table. */
  private class PipelineFilterState(
    /** Whether only open applications are displayed. */
    internal var openOnly: Boolean = false,
    /** Optional status filter applied to fetched applications. */
    internal var statusFilter: String? = null,
    /** Optional tag filter applied to fetched applications. */
    internal var tagFilter: String? = null,
    /** Optional maximum number of rows displayed. */
    internal var limit: Int? = null,
    /** Optional free-text search query across ID, company, role, and tags. */
    internal var filterQuery: String? = null,
    /** Optional column name used to sort displayed rows. */
    internal var sortCol: String? = null,
  )

  /** Renders the top banner panel for the terminal pipeline view. */
  internal fun renderHeader(t: Terminal, isOffline: Boolean) {
    t.println()
    val sourceBadge = if (isOffline) {
      yellow(" [SOURCE: CACHE (OFFLINE)]")
    } else {
      ""
    }
    t.println(
      Panel(
        content = bold(brightBlue("AI Job Search Tracker — Kotlin Terminal Interface$sourceBadge")) +
          "\n" + dim("Monorepo Architecture (records + backend + frontend) • Scale-to-Zero Cloud Run"),
        title = cyan("★ Job Application Pipeline ★"),
      ),
    )
  }

  /** Filters, sorts, and prints the summary bar and table of tracked applications. */
  internal fun listApplications(
    t: Terminal,
    isOffline: Boolean,
    docsInput: List<ApplicationRecord>,
    pendingProposalsCount: Int,
    openOnly: Boolean,
    filterQuery: String?,
    limit: Int?,
    sortCol: String?,
  ) {
    renderHeader(t, isOffline)
    if (!isOffline) {
      t.println(dim("Connecting to pipeline storage..."))
    }

    val docs = sortAndSliceDocs(filterDocsByQuery(docsInput, filterQuery), sortCol, limit)
    printPipelineSummary(t, docs, openOnly, pendingProposalsCount)
    if (docs.isEmpty()) {
      t.println(gray("No applications matched the active criteria."))
      return
    }
    renderApplicationsTable(t, docs)
  }

  private fun filterDocsByQuery(docs: List<ApplicationRecord>, filterQuery: String?): List<ApplicationRecord> {
    if (filterQuery.isNullOrBlank()) {
      return docs
    }
    val q = filterQuery.lowercase()
    return docs.filter { doc ->
      doc.id.lowercase().contains(q) ||
        doc.company.lowercase().contains(q) ||
        doc.role.lowercase().contains(q) ||
        doc.tags.any { it.lowercase().contains(q) }
    }
  }

  private fun sortAndSliceDocs(
    docs: List<ApplicationRecord>,
    sortCol: String?,
    limit: Int?,
  ): List<ApplicationRecord> {
    val sorted = when (sortCol?.lowercase()) {
      "company" -> docs.sortedBy { it.company }
      "role" -> docs.sortedBy { it.role }
      "status" -> docs.sortedBy { it.status }
      "fit" -> docs.sortedByDescending { it.fitRating.toIntOrNull() ?: -1 }
      "date" -> docs.sortedByDescending { it.date }
      else -> docs.sortedBy { it.id }
    }
    return if (limit != null && limit > 0) {
      sorted.take(limit)
    } else {
      sorted
    }
  }

  private fun printPipelineSummary(
    t: Terminal,
    docs: List<ApplicationRecord>,
    openOnly: Boolean,
    pendingProposals: Int,
  ) {
    val openCount = docs.count { it.isOpen }
    val interviewCount = docs.count { it.status.uppercase() == "INTERVIEW" }
    val offerCount = docs.count { it.status.uppercase() == "OFFER" }
    val leadCount = docs.count { it.status.uppercase() == "LEAD" }

    t.println(
      white("Filter: ") + (
        if (openOnly) {
          green("OPEN ONLY")
        } else {
          cyan("ALL")
        }
        ) +
        white(" | Total: ") + bold(docs.size.toString()) +
        white(" | Open: ") + green(openCount.toString()) +
        white(" | Interviews: ") + yellow(interviewCount.toString()) +
        white(" | Offers: ") + bold(green(offerCount.toString())) +
        white(" | Leads: ") + magenta(leadCount.toString()) +
        white(" | Pending Proposals: ") +
        if (pendingProposals > 0) {
          yellow(bold(pendingProposals.toString()))
        } else {
          dim("0")
        },
    )
    t.println()
  }

  private fun renderApplicationsTable(t: Terminal, docs: List<ApplicationRecord>) {
    val tbl = table {
      header {
        row(
          cyan("ID"),
          cyan("Company"),
          cyan("Role"),
          cyan("Status"),
          cyan("Fit"),
          cyan("Sync Cues"),
          cyan("Emails"),
        )
      }
      body {
        docs.forEach { doc ->
          val syncCue = if (doc.emailMessageIds.isNotEmpty()) {
            green("[AUTO-SYNCED]")
          } else {
            dim("-")
          }
          val emailsBadge = if (doc.emailMessageIds.isNotEmpty()) {
            cyan("${doc.emailMessageIds.size} linked")
          } else {
            dim("0")
          }
          row(
            doc.id,
            doc.company,
            doc.role,
            formatApplicationStatus(doc),
            doc.fitRating,
            syncCue,
            emailsBadge,
          )
        }
      }
    }
    t.println(tbl)
  }

  private fun formatApplicationStatus(doc: ApplicationRecord): String {
    val baseStatus = doc.status.uppercase()
    val displayStatus = if ((baseStatus == "INTERVIEW" || baseStatus == "INTERVIEWING") &&
      doc.interviewProgress != null
    ) {
      "INTERVIEWING (${doc.interviewProgress.roundBadge()})"
    } else {
      doc.status
    }
    return when (baseStatus) {
      "APPLIED", "SUBMITTED" -> green(displayStatus)
      "INTERVIEW", "INTERVIEWING" -> yellow(displayStatus)
      "RECRUITER_SCREENED" -> cyan(displayStatus)
      "OFFER", "HIRED" -> bold(green(displayStatus))
      "REJECTED" -> red(displayStatus)
      "WITHDRAWN", "APPLICATION_WITHDRAWN", "NO_RESPONSE" -> dim(displayStatus)
      "LEAD", "DRAFTING", "DRAFTED" -> magenta(displayStatus)
      else -> displayStatus
    }
  }

  /** Prints detailed panels for an application, its linked emails, and its chronological timeline events. */
  internal fun inspectApplication(
    t: Terminal,
    app: ApplicationRecord?,
    applicationId: String,
    events: List<TimelineEventRecord>,
  ) {
    if (app == null) {
      t.println(red("Application not found: $applicationId"))
      return
    }

    val detailsContent = buildString {
      appendLine("Company:       ${bold(app.company)}")
      appendLine("Role:          ${bold(app.role)}")
      appendLine("Status:        ${app.status}")
      if ((app.status.uppercase() == "INTERVIEW" || app.status.uppercase() == "INTERVIEWING") &&
        app.interviewProgress != null
      ) {
        appendLine("Interview:     ${bold(yellow(app.interviewProgress.formattedSummary()))}")
      }
      appendLine("Channel:       ${app.channel}")
      appendLine("Location:      ${app.location}")
      appendLine("Fit Rating:    ${app.fitRating}")
      appendLine("UUID:          ${app.uuid}")
      appendLine("Job URL:       ${app.jobUrl.ifEmpty { "-" }}")
      appendLine("Portal URL:    ${app.jobApplicationUrl.ifEmpty { "-" }}")
      if (app.tags.isNotEmpty()) {
        appendLine("Tags:          ${app.tags.joinToString(", ")}")
      }
    }

    t.println(Panel(content = detailsContent, title = cyan("Application: ${app.id}")))
    val emailCardContent = if (app.emailMessageIds.isEmpty()) {
      gray("No linked email messages recorded.")
    } else {
      app.emailMessageIds.joinToString("\n") { "  • ${green(it)} ${dim("(Linked)")}" }
    }
    t.println(Panel(content = emailCardContent, title = green("✉ Related Emails (${app.emailMessageIds.size})")))

    t.println()
    t.println(cyan("=== Timeline History (${events.size} events) ==="))
    if (events.isEmpty()) {
      t.println(gray("No timeline events recorded."))
    } else {
      val eventsTbl = table {
        header {
          row(cyan("Timestamp"), cyan("Type"), cyan("Actor"), cyan("Email Msg ID"), cyan("Notes"))
        }
        body {
          events.forEach { ev ->
            row(
              ev.ts.take(TIMESTAMP_PREVIEW_CHARS).replace("T", " "),
              ev.type,
              ev.actor,
              ev.emailMessageId,
              ev.note,
            )
          }
        }
      }
      t.println(eventsTbl)
    }
  }

  /** Runs the interactive terminal command loop initialized with the given filter options. */
  internal fun interactiveLoop(
    t: Terminal,
    initialOpenOnly: Boolean,
    initialStatusFilter: String?,
    initialTagFilter: String?,
    initialLimit: Int?,
  ) {
    val state = PipelineFilterState(
      openOnly = initialOpenOnly,
      statusFilter = initialStatusFilter,
      tagFilter = initialTagFilter,
      limit = initialLimit,
    )
    refreshList(state)

    val scanner = Scanner(System.`in`)
    var running = true
    while (running) {
      t.println()
      t.print(
        brightBlue(
          "tracker [o:open, l:leads, s <status>, / <query>, i <id>, b <id>, r <id>, p:proposals, q:quit] > ",
        ),
      )
      if (!scanner.hasNextLine()) {
        running = false
      } else {
        val line = scanner.nextLine().trim()
        if (line.isNotEmpty()) {
          running = handlePipelineCommand(t, line, state)
        }
      }
    }
  }

  private fun refreshList(state: PipelineFilterState) {
    TerminalApp.listApplications(
      openOnly = state.openOnly,
      filterQuery = state.filterQuery,
      statusFilter = state.statusFilter,
      tagFilter = state.tagFilter,
      limit = state.limit,
      sortCol = state.sortCol,
    )
  }

  private fun handlePipelineCommand(
    t: Terminal,
    line: String,
    state: PipelineFilterState,
  ): Boolean {
    val parts = line.split("\\s+".toRegex())
    return when (val cmd = parts[0].lowercase()) {
      "q", "quit", "exit" -> {
        t.println(cyan("Exiting tracker. Goodbye!"))
        false
      }

      "o", "open", "lead", "leads", "l", "s", "status", "/", "f", "filter", "search", "sort", "all", "reset" -> {
        applyFilterCommand(cmd, parts, state)
        refreshList(state)
        true
      }

      "i", "inspect", "get" -> {
        runWithIdArg(t, parts, "Usage: i <applicationId>") { TerminalApp.inspectApplication(it) }
        true
      }

      "b", "browse", "open-url" -> {
        runWithIdArg(t, parts, "Usage: b <applicationId>") { TerminalApp.openBrowserUrl(it) }
        true
      }

      "r", "recalc" -> {
        runWithIdArg(t, parts, "Usage: r <applicationId>") { TerminalApp.queueRecalculation(it) }
        true
      }

      "e", "emails" -> {
        EmailsApp.run()
        refreshList(state)
        true
      }

      "p", "proposals" -> {
        TerminalApp.runProposalsMode()
        refreshList(state)
        true
      }

      "h", "help" -> {
        printPipelineHelp(t)
        true
      }

      else -> {
        t.println(red("Unknown command: '$cmd'. Type 'h' for help."))
        true
      }
    }
  }

  private fun applyFilterCommand(
    cmd: String,
    parts: List<String>,
    state: PipelineFilterState,
  ) {
    when (cmd) {
      "o", "open" -> {
        state.openOnly = !state.openOnly
      }

      "lead", "leads", "l" -> {
        state.statusFilter = if (state.statusFilter == "LEAD") {
          null
        } else {
          "LEAD"
        }
      }

      "s", "status" -> {
        state.statusFilter = if (parts.size > 1) {
          parts[1]
        } else {
          null
        }
      }

      "/", "f", "filter", "search" -> {
        state.filterQuery = if (parts.size > 1) {
          parts.drop(
            1,
          ).joinToString(" ")
        } else {
          null
        }
      }

      "sort" -> {
        state.sortCol = if (parts.size > 1) {
          parts[1]
        } else {
          null
        }
      }

      "all", "reset" -> {
        state.openOnly = false
        state.statusFilter = null
        state.tagFilter = null
        state.filterQuery = null
        state.sortCol = null
      }
    }
  }

  private fun runWithIdArg(
    t: Terminal,
    parts: List<String>,
    usage: String,
    action: (String) -> Unit,
  ) {
    if (parts.size > 1) {
      action(parts[1])
    } else {
      t.println(yellow(usage))
    }
  }

  private fun printPipelineHelp(t: Terminal) {
    t.println(
      """
            Available Commands:
              o, open             - Toggle between Open Only and All
              l, leads            - Filter leads
              s <status>          - Filter by status (e.g. 's applied', 's interview')
              / <query>           - Search in company, role, ID, or tags
              sort <col>          - Sort by: company, role, status, fit, date, id
              all, reset          - Clear active filters
              i <id>              - Deep inspection: details, related emails, and timeline
              b <id>              - Open Job or Portal URL in default browser
              r <id>              - Queue fit recalculation to .recalc_queue
              p, proposals        - Review staged inbox proposals (approve/reject)
              q, quit             - Exit tracker
      """.trimIndent(),
    )
  }
}
