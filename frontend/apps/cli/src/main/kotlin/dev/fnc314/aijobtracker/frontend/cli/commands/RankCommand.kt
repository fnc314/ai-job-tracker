package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.terminal.Terminal
import dev.fnc314.aijobtracker.backend.ranking.RankScorer
import java.io.File

/**
 * CLI command for evaluating a job posting against the candidate profile.
 *
 * Auto-loads dynamic weights from Firestore `meta/scoring-weights` with build-time JAR
 * snapshot fallback and CLI override flags (`--weights`, `--ignore-location`, `--offline`).
 */
internal class RankCommand : CliktCommand(name = "rank") {
  private val urlOrJd: String by argument(
    "url-or-jd",
    help = "Job URL, local file path, or job description text",
  )
  private val jsonOutput: Boolean by option(
    "--json",
    help = "Output as JSON instead of markdown",
  ).flag()
  private val weightsJson: String? by option(
    "--weights",
    help = "Custom bucketed ScoringWeights JSON overriding Firestore/snapshot defaults",
  )
  private val ignoreLocation: Boolean by option(
    "--ignore-location",
    help = "Override location weighting to 0% (ignore location misses)",
  ).flag()
  private val offline: Boolean by option(
    "--offline",
    help = "Skip live Firestore weight loading and use JAR snapshot or built-in defaults",
  ).flag()

  override fun run() {
    val t = Terminal()

    val jobText =
      when {
        urlOrJd.startsWith("http") -> {
          t.println(
            red("URL fetching not supported in Kotlin version. Use a file path or provide text directly."),
          )
          return
        }

        else -> {
          val f = File(urlOrJd)
          if (f.exists() && f.isFile) {
            f.readText()
          } else if ("/" in urlOrJd || "\\" in urlOrJd || f.extension.isNotEmpty()) {
            t.println(red("File not found: $urlOrJd"))
            return
          } else {
            urlOrJd
          }
        }
      }

    if (jobText.isBlank()) {
      t.println(red("Job description is empty."))
      return
    }

    val loaded =
      runCatching {
        ScoringWeightsLoader.load(
          weightsJson = weightsJson,
          ignoreLocation = ignoreLocation,
          offline = offline,
        )
      }.getOrElse { error ->
        System.err.println("[rank] Invalid --weights payload (${error.message}); using snapshot/defaults")
        ScoringWeightsLoader.load(
          weightsJson = null,
          ignoreLocation = ignoreLocation,
          offline = offline,
        )
      }

    System.err.println("[rank] Scoring weights source=${loaded.source} (${loaded.detail})")

    val result = RankScorer.evaluate(jobText, loaded.weights)

    if (jsonOutput) {
      t.println(RankScorer.formatJson(result, trackerRecord = null))
    } else {
      t.println(RankScorer.formatMarkdown(result, trackerRecord = null, weights = loaded.weights))
    }
  }
}
