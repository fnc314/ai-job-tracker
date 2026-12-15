package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.backend.enrichment.HunterCompanyInfo
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScrapeRunReportWriterTest {
  @Test
  fun `given report destination when writing then atomically replace JSON without touching HTML`() {
    val root = Files.createTempDirectory("scrape-run-report-test").toFile()
    try {
      val template = root.resolve("scrape-review.html").apply { writeText("source-controlled template") }
      val destination = root.resolve("scrape-review.json").apply { writeText("stale report") }

      val written = ScrapeRunReportWriter.write(reportWithHunterMetadata(), destination)

      assertEquals(destination.absoluteFile, written)
      assertTrue(destination.readText().contains("\"totalCount\": 1"))
      assertTrue(destination.readText().contains("\"sessionId\": \"session-1\""))
      assertTrue(destination.readText().contains("\"industry\": \"Software\""))
      assertEquals("source-controlled template", template.readText())
      assertTrue(root.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
    } finally {
      root.deleteRecursively()
    }
  }

  private fun reportWithHunterMetadata() = ScrapeRunReport(
    meta = ScrapeRunReportMeta(
      generatedAt = "2026-12-15T12:00:00Z",
      totalCount = 1,
      openCount = 0,
      unverifiedCount = 1,
      excludedDuplicates = 2,
      excludedClosed = 1,
      excludedExpired = 3,
    ),
    session = ScrapeSessionRecord(sessionId = "session-1"),
    postings = listOf(
      ScrapeRunReportPosting(
        posting = ScrapedPostingRecord(
          id = "acme-role",
          source = PostingSourceRecord(portal = "greenhouse-search"),
          company = PostingCompanyRecord(name = "Acme"),
          role = PostingRoleRecord(title = "Staff Kotlin Engineer"),
          links = PostingLinksRecord(source = "https://jobs.acme.example/1"),
        ),
        availability = ScrapeAvailability.UNVERIFIED,
        availabilityEvidence = "Availability not confirmed by the portal.",
        hunterCompanyMetadata = ScrapeHunterCompanyMetadata("acme.example", hunterCompanyInfo()),
      ),
    ),
    disabledPortals = listOf("linkedin-search"),
    warnings = listOf("Hunter metadata unavailable."),
  )

  private fun hunterCompanyInfo() = HunterCompanyInfo(
    id = "acme-hunter",
    name = "Acme Inc.",
    industry = "Software",
    subIndustry = "Developer Tools",
    sector = "Technology",
    linkedinHandle = null,
    twitterHandle = null,
    crunchbaseHandle = null,
    logoUrl = null,
    description = null,
    foundedYear = null,
    companyType = "PRIVATE",
    employees = "51-200",
    employeesCount = 100,
    location = "Pittsburgh",
    city = "Pittsburgh",
    state = "Pennsylvania",
    country = "United States",
    tags = listOf("technology"),
    raised = null,
  )
}
