package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.records.conventions.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.parser.PostingAvailabilityRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingDatesRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScrapeEligibilityTest {
  private fun posting(
    id: String,
    company: String,
    title: String,
    url: String,
    deadline: String = "",
    availability: PostingAvailabilityRecord? = null,
  ): ScrapedPostingRecord = ScrapedPostingRecord(
    id = id,
    source = PostingSourceRecord(portal = "greenhouse-search"),
    company = PostingCompanyRecord(company, DocumentIdGenerator.slug(company)),
    role = PostingRoleRecord(title, DocumentIdGenerator.slug(title)),
    links = PostingLinksRecord(source = url, normalized = url),
    dates = PostingDatesRecord(deadline = deadline),
    availability = availability,
  )

  @Test
  fun `given mixed search results when determining eligibility then exclude repeats and expired roles`() {
    val result = ScrapeReviewMerger.filterEligibleCurrentRun(
      postings = currentRunCandidates(),
      history = eligibilityHistory(),
      today = LocalDate.parse("2026-12-15"),
    )

    assertEquals(
      listOf("explicit-open", "open", "unknown", "duplicate-first"),
      result.eligible.map { it.posting.id },
    )
    assertEquals(
      listOf(
        ScrapeAvailability.OPEN,
        ScrapeAvailability.UNVERIFIED,
        ScrapeAvailability.UNVERIFIED,
        ScrapeAvailability.UNVERIFIED,
      ),
      result.eligible.map { it.availability },
    )
    assertTrue(result.eligible[1].availabilityEvidence.contains("did not confirm active status"))
    assertEquals(4, result.excludedDuplicates)
    assertEquals(1, result.excludedClosed)
    assertEquals(2, result.excludedExpired)
  }

  private fun currentRunCandidates() = listOf(
    posting("open", "NewCo", "Principal Android Engineer", "https://newco.example/jobs/1", "2026-12-31"),
    posting("unknown", "UnknownCo", "Staff Kotlin Developer", "https://unknown.example/jobs/2"),
    posting("firestore-repeat", "SeenCo", "Android Engineer", "https://seen.example/jobs/3?utm_source=search"),
    posting("seen-title-repeat", "LocalCo", "Mobile Platform Engineer", "https://local.example/jobs/4"),
    posting("tracked-repeat", "AppliedCo", "Android Platform Engineer", "https://applied.example/jobs/5"),
    posting("expired", "ExpiredCo", "Senior Kotlin Engineer", "https://expired.example/jobs/6", "2026-12-14"),
    posting("duplicate-first", "RunCo", "Android Engineer", "https://run.example/jobs/7"),
    posting("duplicate-second", "RunCo", "Android Engineer", "https://run.example/jobs/7?utm_campaign=repeat"),
    explicitPosting("explicit-closed", "ClosedCo", "Android Engineer", "https://closed.example/jobs/8", "CLOSED"),
    explicitPosting("explicit-open", "ActiveCo", "Kotlin Engineer", "https://active.example/jobs/9", "OPEN"),
    explicitPosting("explicit-expired", "OldCo", "Senior Kotlin Engineer", "https://old.example/jobs/10", "EXPIRED"),
  )

  private fun explicitPosting(
    id: String,
    company: String,
    title: String,
    url: String,
    status: String,
  ) = posting(
    id = id,
    company = company,
    title = title,
    url = url,
    availability = PostingAvailabilityRecord(status, "Portal reported $status."),
  )

  private fun eligibilityHistory() = ScrapeEligibilityHistory(
    firestorePostings = listOf(
      RawFirestorePosting(
        docId = "seen-firestore",
        company = "SeenCo",
        title = "Android Engineer",
        location = "",
        portal = "greenhouse-search",
        url = "https://seen.example/jobs/3",
        normalizedUrl = "",
        fitStatus = "SCRAPED_POSTING_STATUS_NEW",
        rejectionReason = "",
        appliedToId = "",
        fitBand = "",
        fitRating = null,
        verdict = "",
        firstScrapedAt = "",
        lastScrapedAt = "",
        scrapeCount = 1,
        postingDate = "",
        applicationDeadline = "",
      ),
    ),
    seenEntries = listOf(
      RawSeenJobEntry(
        key = "local-title-entry",
        company = "LocalCo",
        title = "Mobile Platform Engineer",
        location = "",
        portal = "linkedin-search",
        url = "https://local.example/jobs/old",
        firstSeen = "2026-12-01",
        fit = "high",
        status = "new",
        rankScore = null,
        rankVerdict = "",
        rejectionReason = "",
        appliedToId = "",
      ),
    ),
    applications = listOf(
      RawTrackerApplication(
        id = "appliedco--android-platform-engineer",
        company = "AppliedCo",
        companyId = "appliedco",
        role = "Android Platform Engineer",
        status = "SUBMITTED",
        date = "2026-12-01",
        jobUrl = null,
      ),
    ),
  )
}
