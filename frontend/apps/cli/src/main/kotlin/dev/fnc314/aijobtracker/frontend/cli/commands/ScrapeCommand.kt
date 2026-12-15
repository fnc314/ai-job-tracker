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
import dev.fnc314.aijobtracker.frontend.cli.scrape.ScrapeReviewServer
import dev.fnc314.aijobtracker.frontend.cli.scrape.ScrapeReviewService
import dev.fnc314.aijobtracker.frontend.cli.scrape.ScrapeReviewUpdateItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.CountDownLatch

private fun resolveScrapeProjectRoot(): File {
  var dir = File(".").canonicalFile
  while (dir.parentFile != null && !File(dir, "mise.toml").exists()) {
    dir = dir.parentFile
  }
  return dir
}

/**
 * Parent CLI command for generating, updating, and serving the unified `/scrape` review HTML page.
 */
public class ScrapeCommand : CliktCommand(name = "scrape") {
  init {
    subcommands(
      ScrapeReportCommand(),
      ScrapeUpdateCommand(),
      ScrapeServeCommand(),
    )
  }

  override fun run(): Unit = Unit
}

/**
 * Generates the unified `/scrape` review HTML page and backing JSON snapshot from Firestore
 * `scraped-postings`, Firestore `applications`, and `job-scraper/seen_jobs.json`.
 */
public class ScrapeReportCommand : CliktCommand(name = "report") {
  private val output: String? by option(
    "-o",
    "--output",
    help = "Output HTML file path (default: reports/scrape-review.html)",
  )
  private val jsonOutput: String? by option(
    "--json-output",
    help = "Output JSON data file path (default: reports/scrape-review.json)",
  )
  private val syncMatched: Boolean by option(
    "--sync-matched",
    help = "Persist auto-matched APPLIED / CLOSED tracker matches back to Firestore and seen_jobs.json",
  ).flag(default = false)

  override fun run() {
    val terminal = Terminal()
    val root = resolveScrapeProjectRoot()
    val htmlFile = output?.let(::File) ?: ScrapeReviewService.defaultHtmlFile(root)
    val jsonFile = jsonOutput?.let(::File) ?: ScrapeReviewService.defaultJsonFile(root)
    val service = ScrapeReviewService(root)

    terminal.println(cyan("Building unified /scrape review snapshot from Firestore + seen_jobs.json..."))
    val snapshot = service.buildSnapshot(syncMatched = syncMatched)
    service.writeReportFiles(snapshot, jsonFile = jsonFile, htmlFile = htmlFile)

    val m = snapshot.meta
    val summary =
      "✓ Wrote ${m.totalCount} unique scraped postings " +
        "(${m.activeCount} active, ${m.appliedCount} applied, " +
        "${m.closedCount} closed, ${m.ignoredCount} ignored)"
    terminal.println(green(summary))
    if (m.autoMatchedCount > 0) {
      val matchNote =
        "  ↳ Auto-matched ${m.autoMatchedCount} postings against " +
          "${m.applicationsCheckedCount} tracked applications"
      terminal.println(yellow(matchNote))
    }
    terminal.println("  JSON: ${jsonFile.absolutePath}")
    terminal.println("  HTML: ${htmlFile.absolutePath}")
  }
}

/**
 * Updates one or more scraped postings as closed (no longer accepting applications), already applied,
 * ignored, or reopened across Firestore, `job-scraper/seen_jobs.json`, and the unified review files.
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
  private val output: String? by option(
    "-o",
    "--output",
    help = "HTML review page path to refresh (default: reports/scrape-review.html)",
  )
  private val jsonOutput: String? by option(
    "--json-output",
    help = "JSON data file path to refresh (default: reports/scrape-review.json)",
  )
  private val noRegen: Boolean by option(
    "--no-regen",
    help = "Skip rewriting reports/scrape-review.json and reports/scrape-review.html",
  ).flag(default = false)
  private val jsonOut: Boolean by option(
    "--json",
    help = "Emit machine-readable JSON output",
  ).flag(default = false)

  override fun run() {
    val terminal = Terminal()
    val action = resolveSingleAction(terminal) ?: return
    val root = resolveScrapeProjectRoot()
    val htmlFile = output?.let(::File) ?: ScrapeReviewService.defaultHtmlFile(root)
    val jsonFile = jsonOutput?.let(::File) ?: ScrapeReviewService.defaultJsonFile(root)
    val service = ScrapeReviewService(root)

    val items = targets.map { target ->
      val isUrl = target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true)
      ScrapeReviewUpdateItem(
        id = if (isUrl) null else target,
        url = if (isUrl) target else null,
        action = action,
        reason = reason,
        applicationId = applicationId,
      )
    }

    val response = service.updatePostings(
      items = items,
      jsonFile = jsonFile,
      htmlFile = htmlFile,
      rewriteFiles = !noRegen,
    )

    if (jsonOut) {
      val encoder = Json {
        prettyPrint = true
        encodeDefaults = true
      }
      println(encoder.encodeToString(response.results))
      return
    }

    for (result in response.results) {
      if (result.updated) {
        val seenNote = if (result.seenJobsUpdated) " + seen_jobs.json" else ""
        terminal.println(green("✓ ${result.message} [Firestore$seenNote]"))
      } else {
        terminal.println(red("✗ ${result.message}"))
      }
    }
    if (!noRegen) {
      terminal.println(cyan("Refreshed ${jsonFile.path} and ${htmlFile.path} — reload your browser to view."))
    }
  }

  private fun resolveSingleAction(terminal: Terminal): String? {
    val selected = listOfNotNull(
      if (closed) "closed" else null,
      if (applied) "applied" else null,
      if (ignore) "ignored" else null,
      if (reopen) "reopen" else null,
    )
    if (selected.size != 1) {
      terminal.println(red("Specify exactly one of: --closed, --applied, --ignore, or --reopen."))
      return null
    }
    return selected.first()
  }
}

/**
 * Starts a localhost HTTP server for the unified `/scrape` review page so browser buttons
 * update Firestore, `job-scraper/seen_jobs.json`, and `reports/scrape-review.json` live.
 */
public class ScrapeServeCommand : CliktCommand(name = "serve") {
  private val port: Int by option(
    "-p",
    "--port",
    help = "Localhost port to bind (default: ${ScrapeReviewServer.DEFAULT_PORT})",
  ).int().default(ScrapeReviewServer.DEFAULT_PORT)
  private val output: String? by option(
    "-o",
    "--output",
    help = "HTML review page path (default: reports/scrape-review.html)",
  )
  private val jsonOutput: String? by option(
    "--json-output",
    help = "JSON data file path (default: reports/scrape-review.json)",
  )
  private val noRefresh: Boolean by option(
    "--no-refresh",
    help = "Serve existing reports/scrape-review.json without querying Firestore on startup",
  ).flag(default = false)
  private val openBrowser: Boolean by option(
    "--open",
    help = "Open the review URL in the default browser after startup",
  ).flag(default = false)

  override fun run() {
    val terminal = Terminal()
    val root = resolveScrapeProjectRoot()
    val htmlFile = output?.let(::File) ?: ScrapeReviewService.defaultHtmlFile(root)
    val jsonFile = jsonOutput?.let(::File) ?: ScrapeReviewService.defaultJsonFile(root)
    val service = ScrapeReviewService(root)

    if (!noRefresh || !jsonFile.exists() || !htmlFile.exists()) {
      terminal.println(cyan("Refreshing unified /scrape review snapshot from Firestore..."))
      val snapshot = service.buildSnapshot(syncMatched = false)
      service.writeReportFiles(snapshot, jsonFile = jsonFile, htmlFile = htmlFile)
      terminal.println(
        green("✓ Loaded ${snapshot.meta.totalCount} postings (${snapshot.meta.activeCount} active)."),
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

    terminal.println(green("Live /scrape review server running at $url"))
    terminal.println("Press Ctrl+C to stop. Updates write directly to Firestore, seen_jobs.json, and ${jsonFile.name}.")

    if (openBrowser) {
      runCatching { ProcessBuilder("open", url).start() }
    }
    latch.await()
  }
}
