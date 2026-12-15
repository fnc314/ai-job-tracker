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

internal val DEFAULT_SCRAPE_QUERY_TERMS = listOf(
  "Principal Android",
  "Staff Android",
  "Mobile Architect",
  "Android Architect",
  "Lead Android",
  "Android Platform",
)

@Serializable
internal data class ScrapeRunReportMeta(
  val generatedAt: String,
  val totalCount: Int,
  val openCount: Int,
  val unverifiedCount: Int,
  val excludedDuplicates: Int,
  val excludedClosed: Int,
  val excludedExpired: Int,
)

@Serializable
internal data class ScrapeRunReportPosting(
  val posting: ScrapedPostingRecord,
  val availability: ScrapeAvailability,
  val availabilityEvidence: String,
  val hunterCompanyMetadata: ScrapeHunterCompanyMetadata? = null,
)

@Serializable
internal data class ScrapeHunterCompanyMetadata(val domain: String, val company: HunterCompanyInfo)

@Serializable
internal data class ScrapeRunReport(
  val meta: ScrapeRunReportMeta,
  val session: ScrapeSessionRecord,
  val postings: List<ScrapeRunReportPosting>,
  val disabledPortals: List<String>,
  val warnings: List<String>,
)

internal object ScrapeRunReportWriter {
  private val json = Json {
    prettyPrint = true
    encodeDefaults = true
  }

  fun write(report: ScrapeRunReport, destination: File): File {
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
