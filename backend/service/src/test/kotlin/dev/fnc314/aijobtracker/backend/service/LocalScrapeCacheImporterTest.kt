package dev.fnc314.aijobtracker.backend.service

import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LocalScrapeCacheImporterTest {
  @Test
  fun `importer groups seen_jobs by date, maps statuses and portals, and persists idempotently`() {
    val tempDir = kotlin.io.path.createTempDirectory("seen-import-test").toFile()
    val seenFile = File(tempDir, "seen_jobs.json")
    seenFile.writeText(
      """
      {
        "seen": {
          "https://jobs.ashbyhq.com/Perplexity/375f9fc9": {
            "title": "Staff Android Engineer",
            "company": "Perplexity",
            "url": "https://jobs.ashbyhq.com/Perplexity/375f9fc9?utm_source=feed",
            "first_seen": "2026-12-01",
            "fit": "high",
            "status": "ranked",
            "portal": "ashby-search",
            "rank_score": 78,
            "rank_verdict": "Good Fit",
            "rank_date": "2026-12-01"
          },
          "https://nvidia.wd5.myworkdayjobs.com/en-US/NVIDIA/job/123": {
            "title": "Senior Android Developer",
            "company": "Nvidia",
            "url": "https://nvidia.wd5.myworkdayjobs.com/en-US/NVIDIA/job/123",
            "first_seen": "2026-12-02",
            "fit": "medium",
            "status": "new"
          }
        }
      }
      """.trimIndent(),
    )

    val repo = InMemoryScrapeCacheRepository()
    val importer = LocalScrapeCacheImporter(repositoryProvider = { repo })

    val drySummary = importer.importLocal(seenJobsFile = seenFile, dryRun = true)
    assertEquals(2, drySummary.sessionsImported)
    assertEquals(2, drySummary.postingsImported)
    assertEquals(0, repo.listSessions().size)

    val liveSummary = importer.importLocal(seenJobsFile = seenFile, dryRun = false)
    assertEquals(mapOf("2026-12-01" to 1, "2026-12-02" to 1), liveSummary.sessionCountsByDate)
    assertEquals(2, repo.listSessions().size)

    val dec1Session = repo.getSession("import-2026-12-01")
    assertNotNull(dec1Session)
    val dec1Postings = repo.listSessionPostings("import-2026-12-01")
    assertEquals(1, dec1Postings.size)
    val firstPosting = dec1Postings.first()
    assertEquals(78, firstPosting.evaluation?.fitRating)
    assertTrue(firstPosting.links.recruiterSearch.contains("linkedin.com/search/results/people"))
    assertEquals(ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REVIEWED, repo.getPosting(firstPosting.uuid)?.status)

    // Re-running import does not duplicate sessions or overwrite status
    importer.importLocal(seenJobsFile = seenFile, dryRun = false)
    assertEquals(2, repo.listSessions().size)
    assertEquals(1, repo.listSessionPostings("import-2026-12-02").size)
    assertEquals("workday-search", repo.listSessionPostings("import-2026-12-02").first().source.portal)
  }

  @Test
  fun `dry-run against real repo seen_jobs json succeeds cleanly`() {
    val realFile = LocalScrapeCacheImporter.resolveDefaultFile("job-scraper/seen_jobs.json")
    org.junit.Assume.assumeTrue("The local scrape cache is not present in this checkout.", realFile.isFile)
    val summary = LocalScrapeCacheImporter().importLocal(seenJobsFile = realFile, dryRun = true)
    assertTrue(summary.postingsImported >= 253)
    assertEquals(248, summary.sessionCountsByDate["2026-12-01"])
    assertEquals(5, summary.sessionCountsByDate["2026-12-02"])
  }
}
