package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.multiple
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import dev.fnc314.aijobtracker.frontend.cli.scrape.DEFAULT_SCRAPE_QUERY_TERMS
import dev.fnc314.aijobtracker.frontend.cli.scrape.ScrapeReviewServer
import dev.fnc314.aijobtracker.frontend.cli.scrape.ScrapeReviewService
import dev.fnc314.aijobtracker.frontend.cli.scrape.ScrapeReviewUpdateItem
import dev.fnc314.aijobtracker.frontend.cli.scrape.ScrapeRunReport
import dev.fnc314.aijobtracker.frontend.cli.scrape.ScrapeRunService
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.CountDownLatch
import com.github.ajalt.clikt.parameters.options.multiple as multipleOption

private fun resolveScrapeProjectRoot(): File {
  var dir = File(".").canonicalFile
  while (dir.parentFile != null && !File(dir, "mise.toml").exists()) {
    dir = dir.parentFile
  }
  return dir
}

private val scrapeCommandJson = Json {
  prettyPrint = true
  encodeDefaults = true
}

/**
 * Parent CLI command for running the unified scrape pipeline and serving its JSON-driven review page.
 */
public class ScrapeCommand : CliktCommand(name = "scrape") {
  init {
    subcommands(
      ScrapeReportCommand(),
      ScrapeRunCommand(),
      ScrapeUpdateCommand(),
      ScrapeServeCommand(),
    )
  }

  override fun run(): Unit = Unit
}

/**
 * Runs the unified Kotlin portal pipeline and prints only newly eligible current-run postings.
 */
public class ScrapeRunCommand : CliktCommand(name = "run") {
  private val mode: String by option("--mode", help = "Execution mode: auto, local, or remote")
    .default("auto")
  private val queries: List<String> by option(
    "-q",
    "--query",
    help = "Search query (repeatable; defaults to six configured role queries)",
  )
    .multipleOption()
  private val focus: String? by option("--focus", help = "Add a focus phrase to each query")
  private val portals: List<String> by option("--portal", help = "Limit search to a portal (repeatable)")
    .multipleOption()
  private val location: String by option("-l", "--location", help = "Location filter forwarded to portals")
    .default("")
  private val limit: Int by option("--limit", help = "Maximum results per portal query")
    .int()
    .default(DEFAULT_RESULT_LIMIT)
  private val priority: String by option("--priority", help = "Fit threshold: all, high, or medium")
    .default("all")
  private val noSaveSeen: Boolean by option("--no-save-seen", help = "Skip backend scrape-history persistence")
    .flag(default = false)
  private val jsonOutput: Boolean by option("--json", help = "Write machine-readable results to stdout")
    .flag(default = false)
  private val healthOnly: Boolean by option("--health", help = "Probe portal health without searching")
    .flag(default = false)

  override fun run(): Unit = runBlocking {
    val service = ScrapeRunService(resolveScrapeProjectRoot())
    if (healthOnly) {
      val outcome = service.checkHealth(portals)
      if (jsonOutput) {
        println(scrapeCommandJson.encodeToString(outcome))
      } else {
        if (outcome.disabledPortals.isNotEmpty()) {
          println("Skipped disabled portals: ${outcome.disabledPortals.joinToString()}")
        }
        outcome.reports.forEach(::println)
      }
      return@runBlocking
    }

    val focusText = focus?.trim().orEmpty()
    val searchTerms = queries.ifEmpty { DEFAULT_SCRAPE_QUERY_TERMS }
      .map { query ->
        if (focusText.isBlank() || query.contains(focusText, ignoreCase = true)) {
          query
        } else {
          "$query $focusText"
        }
      }
    val outcome = service.run(
      mode = mode,
      terms = searchTerms,
      requestedPortals = portals,
      location = location,
      limit = limit,
      priority = priority,
      saveSeen = !noSaveSeen,
    )
    outcome.warnings.forEach { System.err.println("warning: $it") }
    if (jsonOutput) {
      println(scrapeCommandJson.encodeToString(outcome))
      return@runBlocking
    }

    println("Scrape session ${outcome.session.sessionId}: ${outcome.meta.totalCount} eligible roles")
    println("Review JSON: reports/scrape-review.json")
    println(
      "Excluded ${outcome.meta.excludedDuplicates} repeats, " +
        "${outcome.meta.excludedClosed} closed roles, and ${outcome.meta.excludedExpired} expired roles.",
    )
    if (outcome.disabledPortals.isNotEmpty()) {
      println("Skipped disabled portals: ${outcome.disabledPortals.joinToString()}")
    }
    outcome.postings.forEach { eligible ->
      val posting = eligible.posting
      val applyUrl = posting.links.canonicalApply.ifBlank { posting.links.source }
      println("[${eligible.availability}] ${posting.company.name} — ${posting.role.title} — $applyUrl")
    }
  }

  private companion object {
    private const val DEFAULT_RESULT_LIMIT = 20
  }
}

/**
 * Displays the latest current-run scrape report without querying history or rewriting its JSON or HTML template.
 */
public class ScrapeReportCommand : CliktCommand(name = "report") {
  private val jsonOutput: Boolean by option("--json", help = "Print the current report JSON")
    .flag(default = false)

  override fun run() {
    val terminal = Terminal()
    val root = resolveScrapeProjectRoot()
    val jsonFile = ScrapeReviewService.defaultJsonFile(root)
    if (!jsonFile.exists()) {
      throw IllegalStateException("No scrape report JSON exists; run `mise run search:scrape` first.")
    }
    val report = Json.decodeFromString<ScrapeRunReport>(jsonFile.readText(Charsets.UTF_8))
    if (jsonOutput) {
      println(scrapeCommandJson.encodeToString(report))
    } else {
      terminal.println(green("${report.meta.totalCount} eligible roles in the latest scrape report."))
      terminal.println("JSON: ${jsonFile.absolutePath}")
      terminal.println("Run `mise run scrape:serve --open` to view the tracked HTML template.")
    }
  }
}

/**
 * Updates one or more scraped postings as closed (no longer accepting applications), already applied,
 * ignored, or reopened across Firestore and `job-scraper/seen_jobs.json`; it does not rewrite the current-run report.
 */
public class ScrapeUpdateCommand : CliktCommand(name = "update") {
  private val targets: List<String> by argument(
    name = "target",
    help = "One or more posting IDs or posting URLs",
  ).multiple(required = true)
  private val closed: Boolean by option(
    "--closed",
    help = "Mark posting(s) as closed / no longer accepting applications",
  ).flag(default = false)
  private val applied: Boolean by option(
    "--applied",
    help = "Mark posting(s) as already applied",
  ).flag(default = false)
  private val ignore: Boolean by option(
    "--ignore",
    help = "Mark posting(s) as ignored",
  ).flag(default = false)
  private val reopen: Boolean by option(
    "--reopen",
    help = "Reopen posting(s) back to NEW active triage",
  ).flag(default = false)
  private val reason: String? by option(
    "--reason",
    help = "Optional closure or dismissal rationale",
  )
  private val applicationId: String? by option(
    "--app-id",
    help = "Optional tracker application ID to link when using --applied",
  )
  private val jsonOut: Boolean by option(
    "--json",
    help = "Emit machine-readable JSON output",
  ).flag(default = false)

  override fun run() {
    val terminal = Terminal()
    val action = resolveSingleAction(terminal) ?: return
    val root = resolveScrapeProjectRoot()
    val service = ScrapeReviewService(root)

    val items = targets.map { target ->
      val isUrl = target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true)
      ScrapeReviewUpdateItem(
        id = if (isUrl) {
          null
        } else {
          target
        },
        url = if (isUrl) {
          target
        } else {
          null
        },
        action = action,
        reason = reason,
        applicationId = applicationId,
      )
    }

    val response = service.updatePostings(items = items)

    if (jsonOut) {
      println(scrapeCommandJson.encodeToString(response.results))
      return
    }

    for (result in response.results) {
      if (result.updated) {
        val seenNote = if (result.seenJobsUpdated) {
          " + seen_jobs.json"
        } else {
          ""
        }
        terminal.println(green("✓ ${result.message} [Firestore$seenNote]"))
      } else {
        terminal.println(red("✗ ${result.message}"))
      }
    }
    terminal.println(cyan("Current-run report JSON was not changed; rerun `mise run search:scrape` to refresh it."))
  }

  private fun resolveSingleAction(terminal: Terminal): String? {
    val selected = listOfNotNull(
      if (closed) {
        "closed"
      } else {
        null
      },
      if (applied) {
        "applied"
      } else {
        null
      },
      if (ignore) {
        "ignored"
      } else {
        null
      },
      if (reopen) {
        "reopen"
      } else {
        null
      },
    )
    if (selected.size != 1) {
      terminal.println(red("Specify exactly one of: --closed, --applied, --ignore, or --reopen."))
      return null
    }
    return selected.first()
  }
}

/**
 * Starts a loopback-only HTTP server for the tracked HTML template and current-run JSON report.
 */
public class ScrapeServeCommand : CliktCommand(name = "serve") {
  private val port: Int by option(
    "-p",
    "--port",
    help = "Localhost port to bind (default: ${ScrapeReviewServer.DEFAULT_PORT})",
  ).int().default(ScrapeReviewServer.DEFAULT_PORT)
  private val jsonOutput: String? by option(
    "--json-output",
    help = "Current-run JSON report to serve (default: reports/scrape-review.json)",
  )
  private val openBrowser: Boolean by option(
    "--open",
    help = "Open the review URL in the default browser after startup",
  ).flag(default = false)

  override fun run() {
    val terminal = Terminal()
    val root = resolveScrapeProjectRoot()
    val htmlFile = ScrapeReviewService.defaultHtmlFile(root)
    val jsonFile = jsonOutput?.let(::File) ?: ScrapeReviewService.defaultJsonFile(root)
    val service = ScrapeReviewService(root)

    if (!jsonFile.exists()) {
      throw IllegalStateException(
        "No scrape report JSON exists at ${jsonFile.path}; run `mise run search:scrape` first.",
      )
    }

    val server = ScrapeReviewServer(service = service, jsonFile = jsonFile, htmlFile = htmlFile, port = port)
    val url = server.start()
    val latch = CountDownLatch(1)
    Runtime.getRuntime().addShutdownHook(
      Thread {
        server.stop()
        latch.countDown()
      },
    )

    terminal.println(green("Local /scrape review server running at $url"))
    terminal.println(
      "Serving the tracked HTML template and ${jsonFile.name}. Rerun `mise run search:scrape` to refresh the report.",
    )

    if (openBrowser) {
      runCatching { ProcessBuilder("open", url).start() }
        .onFailure { terminal.println(yellow("Could not open browser: ${it.message ?: "unknown error"}")) }
    }
    latch.await()
  }
}
