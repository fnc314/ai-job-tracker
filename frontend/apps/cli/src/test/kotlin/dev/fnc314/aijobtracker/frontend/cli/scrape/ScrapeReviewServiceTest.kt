package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ScrapeReviewServiceTest {
  private val json = Json { ignoreUnknownKeys = true }

  private class FakeRemoteStore(
    var postings: MutableList<RawFirestorePosting> = mutableListOf(),
    var applications: MutableList<RawTrackerApplication> = mutableListOf(),
  ) : ScrapeReviewRemoteStore {
    data class PersistedUpdate(
      val docId: String,
      val status: ScrapedPostingStatus,
      val rejectionReason: String?,
      val appliedToId: String?,
      val clearRejectionReason: Boolean,
    )

    val updates = mutableListOf<PersistedUpdate>()

    override fun fetchPostings(): List<RawFirestorePosting> = postings.toList()

    override fun fetchApplications(): List<RawTrackerApplication> = applications.toList()

    override fun persistPostingUpdate(
      posting: ScrapeReviewPosting,
      targetStatus: ScrapedPostingStatus,
      rejectionReason: String?,
      appliedToId: String?,
      clearRejectionReason: Boolean,
    ): String {
      val docId = posting.firestoreId ?: "fs-${posting.id.removePrefix("seen:")}"
      updates.add(PersistedUpdate(docId, targetStatus, rejectionReason, appliedToId, clearRejectionReason))
      return docId
    }
  }

  private fun sampleFsPosting(
    docId: String,
    company: String,
    title: String,
    url: String,
    portal: String = "greenhouse-search",
    scrapedAt: String = "2026-12-10T10:00:00Z",
    fitBand: String = "",
    fitRating: Int? = null,
  ): RawFirestorePosting = RawFirestorePosting(
    docId = docId,
    company = company,
    title = title,
    location = "Remote",
    portal = portal,
    url = url,
    normalizedUrl = "",
    fitStatus = "SCRAPED_POSTING_STATUS_NEW",
    rejectionReason = "",
    appliedToId = "",
    fitBand = fitBand,
    fitRating = fitRating,
    verdict = if (fitRating != null) "Strong Fit" else "",
    firstScrapedAt = scrapedAt,
    lastScrapedAt = scrapedAt,
    scrapeCount = 1,
    postingDate = "",
    applicationDeadline = "",
  )

  private fun sampleSeenEntry(
    url: String,
    company: String,
    title: String,
    portal: String,
    firstSeen: String = "2026-12-01",
    status: String = "ranked",
    rankScore: Int? = 90,
  ): RawSeenJobEntry = RawSeenJobEntry(
    key = url,
    company = company,
    title = title,
    location = "",
    portal = portal,
    url = url,
    firstSeen = firstSeen,
    fit = "high",
    status = status,
    rankScore = rankScore,
    rankVerdict = "Strong Fit",
    rejectionReason = "",
    appliedToId = "",
  )

  private fun writeSeenFile(root: File, url: String): File = File(root, "job-scraper/seen_jobs.json").apply {
    parentFile.mkdirs()
    val body =
      """{"seen":{"$url":{"title":"Principal Android Engineer","company":"Acme <Corp>",""" +
        """"url":"$url","first_seen":"2026-12-10","fit":"high","status":"ranked",""" +
        """"portal":"freehire-search","rank_score":89,"rank_verdict":"Strong Fit"}}}"""
    writeText(body)
  }

  private fun httpGet(client: HttpClient, url: String): HttpResponse<String> = client.send(
    HttpRequest.newBuilder(URI.create(url)).GET().build(),
    HttpResponse.BodyHandlers.ofString(),
  )

  private fun httpPostJson(
    client: HttpClient,
    url: String,
    body: String,
  ): HttpResponse<String> = client.send(
    HttpRequest.newBuilder(URI.create(url))
      .header("Content-Type", "application/json")
      .POST(HttpRequest.BodyPublishers.ofString(body))
      .build(),
    HttpResponse.BodyHandlers.ofString(),
  )

  @Test
  fun `normalizeUrl strips tracking params while preserving job IDs and hash routes`() {
    assertEquals(
      "https://careers.duolingo.com/jobs/8628658002?gh_jid=8628658002",
      ScrapeReviewMerger.normalizeUrl(
        "https://careers.duolingo.com/jobs/8628658002?gh_jid=8628658002&gh_src=81b1e41f2us",
      ),
    )
    assertEquals(
      "https://jobs.ashbyhq.com/xoxo-ai/5721baf9-708e-4cb3-995e-406b93dfaad2",
      ScrapeReviewMerger.normalizeUrl(
        "https://jobs.ashbyhq.com/xoxo-ai/5721baf9-708e-4cb3-995e-406b93dfaad2?utm_source=freehire.me",
      ),
    )
    assertEquals(
      "https://purpledrive.oorwin.com/careers/index.html#/job/details/abc123",
      ScrapeReviewMerger.normalizeUrl(
        "https://purpledrive.oorwin.com/careers/index.html?utm_source=freehire.me#/job/details/abc123",
      ),
    )
  }

  private fun sampleMergeSnapshot(): ScrapeReviewSnapshot {
    val duolingoUrl = "https://careers.duolingo.com/jobs/8628658002?gh_jid=8628658002"
    val duoAppUrl = "$duolingoUrl&gh_src=81b1e41f2us"
    val fsPostings = listOf(
      sampleFsPosting("fs-1", "Duolingo", "Senior Software Engineer, Android", duolingoUrl),
      sampleFsPosting(
        "fs-2",
        "Stripe",
        "Android Engineer, Identity",
        "https://linkedin.com/jobs/view/123",
        "linkedin-search",
      ),
    )
    val seenEntries = listOf(
      sampleSeenEntry(
        duoAppUrl,
        "Duolingo",
        "Senior Software Engineer, Android",
        "greenhouse-search",
        rankScore = 92,
      ),
      sampleSeenEntry(
        "https://jobs.ashbyhq.com/ramp/123",
        "Ramp",
        "Staff Android Engineer",
        "ashby-search",
        "2026-12-10",
        "new",
      ),
    )
    val apps = listOf(
      RawTrackerApplication(
        id = "duolingo--senior-software-engineer-android",
        company = "Duolingo",
        companyId = "duolingo",
        role = "Senior Software Engineer, Android",
        status = "SUBMITTED",
        date = "2026-12-15",
        jobUrl = duoAppUrl,
      ),
      RawTrackerApplication(
        id = "stripe--mobile-platform-architect",
        company = "Stripe",
        companyId = "stripe",
        role = "Mobile Platform Architect",
        status = "SUBMITTED",
        date = "2026-11-01",
        jobUrl = "https://stripe.com/jobs/999",
      ),
    )
    return ScrapeReviewMerger.merge(fsPostings, seenEntries, apps, Instant.parse("2026-12-15T12:30:00Z"))
  }

  @Test
  fun `merge deduplicates Firestore and seen_jobs and auto-matches tracked applications`() {
    val snapshot = sampleMergeSnapshot()
    assertEquals(3, snapshot.meta.totalCount)
    assertEquals(2, snapshot.meta.activeCount)
    assertEquals(1, snapshot.meta.appliedCount)
    assertEquals(1, snapshot.meta.autoMatchedCount)

    val duolingo = snapshot.postings.first { it.company == "Duolingo" }
    assertEquals(ScrapeReviewPosting.STATUS_APPLIED, duolingo.status)
    assertTrue(duolingo.autoMatchedApplication)
    assertEquals("duolingo--senior-software-engineer-android", duolingo.appliedToId)
    assertEquals(92, duolingo.fitRating)
    assertEquals(listOf("firestore", "seen_jobs"), duolingo.sources)

    val stripe = snapshot.postings.first { it.company == "Stripe" }
    assertEquals(ScrapeReviewPosting.STATUS_NEW, stripe.status)
    assertEquals("stripe--mobile-platform-architect", stripe.sameCompanyApplications.single().id)
    assertEquals("2026-12-10", snapshot.postings.first { it.company == "Ramp" }.scrapedDate)
  }

  @Test
  fun `given manual status changes when updating a posting then persist history without rewriting the report`() {
    val root = Files.createTempDirectory("scrape-review-test").toFile()
    val url = "https://jobs.example.com/1?utm_source=freehire.me"
    val seenFile = writeSeenFile(root, url)
    val posting = sampleFsPosting("posting-uuid-1", "Acme <Corp>", "Principal Android Engineer", url, "freehire-search")
    val remote = FakeRemoteStore(postings = mutableListOf(posting))
    val service = ScrapeReviewService(root, remote, seenFile)
    val jsonFile = ScrapeReviewService.defaultJsonFile(root)
    val htmlFile = ScrapeReviewService.defaultHtmlFile(root)
    htmlFile.parentFile.mkdirs()
    htmlFile.writeText("source-controlled template")
    jsonFile.parentFile.mkdirs()
    jsonFile.writeText("""{"currentRunReport":true,"postings":[]}""")
    assertEquals("source-controlled template", htmlFile.readText())
    val jsonBeforeUpdate = jsonFile.readText()

    val closedItem = ScrapeReviewUpdateItem(id = "posting-uuid-1", action = "closed")
    val closedResp = service.updatePostings(listOf(closedItem), jsonFile, htmlFile)
    assertTrue(closedResp.results.single().updated)
    assertTrue(closedResp.results.single().seenJobsUpdated)
    assertEquals(ScrapeReviewPosting.STATUS_CLOSED, closedResp.snapshot.postings.single().status)
    assertEquals(ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REJECTED, remote.updates.last().status)

    val seenEntry = json.parseToJsonElement(seenFile.readText())
      .jsonObject["seen"]!!.jsonObject[url]!!.jsonObject
    assertEquals("expired", seenEntry["status"]?.jsonPrimitive?.content)
    assertEquals("89", seenEntry["rank_score"]?.jsonPrimitive?.content)

    val appliedItem = ScrapeReviewUpdateItem(
      id = "posting-uuid-1",
      action = "applied",
      applicationId = "acme-corp--principal-android-engineer",
    )
    val appliedResp = service.updatePostings(listOf(appliedItem), jsonFile, htmlFile)
    assertEquals(ScrapeReviewPosting.STATUS_APPLIED, appliedResp.snapshot.postings.single().status)
    assertEquals("acme-corp--principal-android-engineer", appliedResp.snapshot.postings.single().appliedToId)
    assertTrue(remote.updates.last().clearRejectionReason)
    assertEquals(jsonBeforeUpdate, jsonFile.readText())
    assertEquals("source-controlled template", htmlFile.readText())
  }

  @Test
  fun `given current-run JSON when serving the review then preserve template and report`() {
    val root = Files.createTempDirectory("scrape-server-test").toFile()
    val posting = sampleFsPosting("live-1", "Beta Labs", "Staff Android Engineer", "https://boards.greenhouse.io/b/42")
    val remote = FakeRemoteStore(postings = mutableListOf(posting))
    val service = ScrapeReviewService(root, remote)
    val jsonFile = ScrapeReviewService.defaultJsonFile(root)
    val htmlFile = ScrapeReviewService.defaultHtmlFile(root)
    ScrapeRunReportWriter.write(currentRunReport(), jsonFile)
    val jsonBeforeUpdate = jsonFile.readText()
    val htmlBeforeUpdate = service.loadHtmlTemplate()

    val server = ScrapeReviewServer(service, jsonFile, htmlFile, port = 0)
    val baseUrl = server.start()
    try {
      val client = HttpClient.newHttpClient()
      val health = httpGet(client, "${baseUrl}api/scrape/health")
      assertEquals(200, health.statusCode())
      assertTrue(health.body().contains("\"mode\":\"live\""))
      val html = httpGet(client, "${baseUrl}scrape-review.html")
      assertEquals(200, html.statusCode())
      assertEquals(htmlBeforeUpdate, html.body())
      assertTrue(html.body().contains("VERIFIED OPEN"))
      assertTrue(html.body().contains("AVAILABILITY UNVERIFIED"))
      assertTrue(html.body().contains("/api/scrape/data"))
      assertFalse(html.body().contains("__SCRAPE_REVIEW"))

      val updateResp = httpPostJson(client, "${baseUrl}api/scrape/update", """{"id":"live-1","action":"closed"}""")
      assertEquals(200, updateResp.statusCode())
      val decoded = json.decodeFromString(ScrapeReviewUpdateResponse.serializer(), updateResp.body())
      assertEquals(ScrapeReviewPosting.STATUS_CLOSED, decoded.snapshot.postings.single().status)

      val refreshed = httpGet(client, "${baseUrl}api/scrape/data")
      val reloaded = json.decodeFromString(ScrapeRunReport.serializer(), refreshed.body())
      assertNotNull(reloaded)
      assertEquals(1, reloaded.meta.totalCount)
      assertEquals("run-1", reloaded.session.sessionId)
      assertEquals(jsonBeforeUpdate, refreshed.body())
    } finally {
      server.stop()
    }
  }

  private fun currentRunReport() = ScrapeRunReport(
    meta = ScrapeRunReportMeta(
      generatedAt = "2026-12-15T12:00:00Z",
      totalCount = 1,
      openCount = 0,
      unverifiedCount = 1,
      excludedDuplicates = 0,
      excludedClosed = 0,
      excludedExpired = 0,
    ),
    session = ScrapeSessionRecord(sessionId = "run-1"),
    postings = listOf(
      ScrapeRunReportPosting(
        posting = ScrapedPostingRecord(
          id = "live-1",
          source = PostingSourceRecord(portal = "greenhouse-search"),
          company = PostingCompanyRecord(name = "Beta Labs"),
          role = PostingRoleRecord(title = "Staff Android Engineer"),
          links = PostingLinksRecord(source = "https://boards.greenhouse.io/b/42"),
        ),
        availability = ScrapeAvailability.UNVERIFIED,
        availabilityEvidence = "No availability signal was returned.",
      ),
    ),
    disabledPortals = emptyList(),
    warnings = emptyList(),
  )
}
