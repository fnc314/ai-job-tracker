package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.backend.enrichment.HunterCompanyInfo
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Default role search queries executed when `--query` is not explicitly provided. */
internal val DEFAULT_SCRAPE_QUERY_TERMS = listOf(
  "Principal Android",
  "Staff Android",
  "Mobile Architect",
  "Android Architect",
  "Lead Android",
  "Android Platform",
)

/**
 * Summary counts and generation timestamp for a current-run scrape report.
 */
@Serializable
internal data class ScrapeRunReportMeta(
  /** ISO-8601 timestamp when the report was generated. */
  internal val generatedAt: String,
  /** Total number of eligible postings included in the report. */
  internal val totalCount: Int,
  /** Number of eligible postings confirmed as open. */
  internal val openCount: Int,
  /** Number of eligible postings with unverified availability. */
  internal val unverifiedCount: Int,
  /** Number of postings excluded as duplicates. */
  internal val excludedDuplicates: Int,
  /** Number of postings excluded as closed. */
  internal val excludedClosed: Int,
  /** Number of postings excluded as expired. */
  internal val excludedExpired: Int,
)

/**
 * Single eligible posting entry serialized into the current-run scrape report.
 */
@Serializable
internal data class ScrapeRunReportPosting(
  /** Underlying scraped posting record. */
  internal val posting: ScrapedPostingRecord,
  /** Availability classification for the posting. */
  internal val availability: ScrapeAvailability,
  /** Human-readable explanation of [availability]. */
  internal val availabilityEvidence: String,
  /** Optional Hunter company metadata enriched by domain lookup. */
  internal val hunterCompanyMetadata: ScrapeHunterCompanyMetadata? = null,
)

/**
 * Hunter.io company enrichment metadata attached to a report posting.
 */
@Serializable
internal data class ScrapeHunterCompanyMetadata(
  /** Normalized company domain queried in Hunter.io. */
  internal val domain: String,
  /** Enriched company profile returned by Hunter.io. */
  internal val company: HunterCompanyInfo,
)

/**
 * Full current-run scrape report written to `reports/scrape-review.json`.
 */
@Serializable
internal data class ScrapeRunReport(
  /** Summary counts and generation metadata. */
  internal val meta: ScrapeRunReportMeta,
  /** Underlying scrape session execution metadata. */
  internal val session: ScrapeSessionRecord,
  /** Eligible enriched postings discovered during this run. */
  internal val postings: List<ScrapeRunReportPosting>,
  /** Portal slugs skipped because they are disabled in skill configuration. */
  internal val disabledPortals: List<String>,
  /** Non-fatal warnings gathered across history loading, search, and enrichment. */
  internal val warnings: List<String>,
)

/**
 * Atomically serializes [ScrapeRunReport] payloads to JSON files on disk.
 */
internal object ScrapeRunReportWriter {
  private val json = Json {
    prettyPrint = true
    encodeDefaults = true
  }

  /** Serializes [report] as pretty-printed JSON and atomically replaces [destination]. */
  internal fun write(report: ScrapeRunReport, destination: File): File {
    val output = destination.absoluteFile
    val parent = output.parentFile ?: error("Report destination must have a parent directory.")
    check(parent.exists() || parent.mkdirs()) { "Could not create report directory '${parent.path}'." }
    val temporary = File.createTempFile(".${output.name}.", ".tmp", parent)
    try {
      Files.writeString(temporary.toPath(), json.encodeToString(report))
      try {
        Files.move(
          temporary.toPath(),
          output.toPath(),
          StandardCopyOption.ATOMIC_MOVE,
          StandardCopyOption.REPLACE_EXISTING,
        )
      } catch (_: AtomicMoveNotSupportedException) {
        Files.move(temporary.toPath(), output.toPath(), StandardCopyOption.REPLACE_EXISTING)
      }
    } finally {
      Files.deleteIfExists(temporary.toPath())
    }
    return output
  }
}
