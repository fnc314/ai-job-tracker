package dev.fnc314.aijobtracker.records.parser

import dev.fnc314.aijobtracker.records.ApplicationChannel
import dev.fnc314.aijobtracker.records.PortalHealthStatus
import dev.fnc314.aijobtracker.records.ScrapeSessionStatus
import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SkillToolModelsTest {
  @Test
  fun `SkillId covers all 12 search portals and 4 workflows`() {
    assertEquals(12, SkillId.Search.entries.size)
    assertEquals(4, SkillId.Workflow.entries.size)
    assertEquals(16, SkillId.entries.size)

    assertEquals(SkillId.Search.ASHBY, SkillId.fromSlugOrNull("ashby-search"))
    assertEquals(SkillId.Search.ASHBY, SkillId.fromSlugOrNull("ashby"))
    assertEquals(SkillId.Search.HN_HIRING, SkillId.fromSlugOrNull("hacker-news"))
    assertEquals(SkillId.Search.FREEHIRE, SkillId.fromSlugOrNull("FREEHIRE-SEARCH"))
    assertEquals(SkillId.Workflow.JOB_SCRAPER, SkillId.fromSlugOrNull("job-scraper"))
    assertNull(SkillId.fromSlugOrNull("unknown-skill"))
  }

  @Test
  fun `applicationChannelFromPortalSlug maps all search portals cleanly`() {
    assertEquals(ApplicationChannel.ASHBY, applicationChannelFromPortalSlug("ashby-search"))
    assertEquals(ApplicationChannel.FREEHIRE, applicationChannelFromPortalSlug("freehire-search"))
    assertEquals(ApplicationChannel.GREENHOUSE, applicationChannelFromPortalSlug("greenhouse"))
    assertEquals(ApplicationChannel.HACKER_NEWS, applicationChannelFromPortalSlug("hn-hiring-search"))
    assertEquals(ApplicationChannel.HACKER_NEWS, applicationChannelFromPortalSlug("hacker-news"))
    assertEquals(ApplicationChannel.ICIMS, applicationChannelFromPortalSlug("icims-search"))
    assertEquals(ApplicationChannel.LEVER, applicationChannelFromPortalSlug("lever-search"))
    assertEquals(ApplicationChannel.LINKEDIN, applicationChannelFromPortalSlug("linkedin-search"))
    assertEquals(ApplicationChannel.REMOTEOK, applicationChannelFromPortalSlug("remoteok-search"))
    assertEquals(ApplicationChannel.SMARTRECRUITERS, applicationChannelFromPortalSlug("smartrecruiters-search"))
    assertEquals(ApplicationChannel.TALEO, applicationChannelFromPortalSlug("taleo-search"))
    assertEquals(ApplicationChannel.WORKABLE, applicationChannelFromPortalSlug("workable-search"))
    assertEquals(ApplicationChannel.WORKDAY, applicationChannelFromPortalSlug("workday-search"))
    assertEquals(ApplicationChannel.APPLICATION_CHANNEL_UNSPECIFIED, applicationChannelFromPortalSlug("missing"))
  }

  @Test
  fun `wireKey extensions expose canonical non-unspecified values`() {
    assertEquals("HEALTHY", PortalHealthStatus.HEALTHY.wireKey)
    assertEquals("", PortalHealthStatus.PORTAL_HEALTH_STATUS_UNSPECIFIED.wireKey)
    assertEquals("SCRAPE_COMPLETED", ScrapeSessionStatus.SCRAPE_COMPLETED.wireKey)
    assertEquals("NEW", ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW.wireKey)
  }

  @Test
  fun `SkillToolJson serializes nested search response`() {
    val posting = samplePosting()
    val response = PortalSearchResponseRecord(
      meta = PortalSearchMetaRecord(
        skillId = SkillId.Search.ASHBY,
        query = "Android",
        location = "Remote",
        targetsSearched = listOf("openai"),
        pagination = PaginationMetaRecord(page = 1, count = 1, total = 1),
      ),
      results = listOf(posting),
    )

    val jsonText = SkillToolJson.encodeToString(response)
    val rootObj = SkillToolJson.parseToJsonElement(jsonText).jsonObject
    val metaObj = rootObj["meta"]?.jsonObject
    assertNotNull(metaObj)
    assertEquals("ashby-search", metaObj["skillId"]?.jsonPrimitive?.content)
    assertEquals("1", metaObj["pagination"]?.jsonObject?.get("count")?.jsonPrimitive?.content)

    val decoded = SkillToolJson.decodeFromString<PortalSearchResponseRecord>(jsonText)
    assertEquals(response, decoded)
  }

  @Test
  fun `SkillToolJson serializes nested scrape session structures`() {
    val session = ScrapeSessionRecord(
      sessionId = "019a0000-0000-7000-8000-000000000001",
      query = ScrapeQueryRecord(terms = listOf("Principal Android"), location = "Remote"),
      portals = ScrapePortalsRecord(
        requested = listOf("ashby-search", "workday-search"),
        succeeded = listOf("ashby-search"),
        failed = mapOf("workday-search" to "timeout"),
      ),
      counts = ScrapeSessionCountsRecord(
        discovered = 10,
        newPostings = 4,
        duplicates = 6,
        massPostingGroups = 1,
      ),
      postingUuids = listOf("uuid-1"),
      createdAt = "2026-12-02T01:00:00Z",
      completedAt = "2026-12-02T01:01:00Z",
    )

    val sessionJson = SkillToolJson.encodeToString(session)
    val sessionObj = SkillToolJson.parseToJsonElement(sessionJson).jsonObject
    assertTrue(sessionObj.containsKey("portals"))
    assertTrue(sessionObj.containsKey("counts"))
    assertEquals(session, SkillToolJson.decodeFromString<ScrapeSessionRecord>(sessionJson))
  }

  private fun samplePosting(): ScrapedPostingRecord =
    ScrapedPostingRecord(
      id = "job-123",
      source = PostingSourceRecord(
        portal = "ashby-search",
        channel = "ASHBY",
        board = "openai",
      ),
      company = PostingCompanyRecord(name = "OpenAI", slug = "openai"),
      role = PostingRoleRecord(title = "Staff Android Engineer", slug = "staff-android-engineer"),
      location = PostingLocationRecord(raw = "Remote - US", tier = "REMOTE", workMode = "REMOTE"),
      links = PostingLinksRecord(
        source = "https://jobs.ashbyhq.com/openai/123?utm_source=feed",
        normalized = "https://jobs.ashbyhq.com/openai/123",
        canonicalApply = "https://jobs.ashbyhq.com/openai/123",
      ),
      dates = PostingDatesRecord(posted = "2026-12-01"),
      compensation = PostingCompensationRecord(rawText = "$220k - $280k"),
      massPosting = MassPostingClusterRecord(groupId = "openai--staff-android-engineer", locations = listOf("NYC", "SF")),
      evaluation = PostingEvaluationRecord(quickFitBand = "STRONG", fitRating = 90, verdict = "Go"),
      sessionIds = listOf("sess-1"),
    )

  @Test
  fun `ScrapedPostingRecordBuilder and ScrapeSessionRecordBuilder round-trip proto and remote maps`() {
    val postingRecord = ScrapedPostingRecord(
      id = "gh-42",
      uuid = UuidGenerator.newUuid(),
      source = PostingSourceRecord(portal = "greenhouse-search", channel = "GREENHOUSE"),
      company = PostingCompanyRecord(name = "Stripe"),
      role = PostingRoleRecord(title = "Principal Android Engineer"),
      location = PostingLocationRecord(raw = "Remote", tier = "REMOTE", workMode = "REMOTE"),
      links = PostingLinksRecord(canonicalApply = "https://boards.greenhouse.io/stripe/jobs/42?gh_jid=42&utm_source=x"),
      compensation = PostingCompensationRecord(rawText = "$230k"),
      evaluation = PostingEvaluationRecord(quickFitBand = "STRONG", fitRating = 88, verdict = "Apply"),
      sessionIds = listOf("sess-42"),
    )

    val proto = ScrapedPostingRecordBuilder.toProto(postingRecord)
    assertEquals("stripe", proto.companySlug)
    assertEquals("principal-android-engineer", proto.titleSlug)
    assertEquals("https://boards.greenhouse.io/stripe/jobs/42?gh_jid=42", proto.normalizedUrl)
    assertEquals(listOf("sess-42"), proto.sessionIdsList)

    val roundTripped = ScrapedPostingRecordBuilder.fromProto(proto)
    assertEquals("Stripe", roundTripped.company.name)
    assertEquals("$230k", roundTripped.compensation?.rawText)
    assertEquals("STRONG", roundTripped.evaluation?.quickFitBand)

    val remotePostingMap = ScrapedPostingRecordBuilder.toRemoteMap(proto)
    assertTrue(remotePostingMap["links"] is Map<*, *>)
    assertTrue(remotePostingMap["locationDetails"] is Map<*, *>)

    val sessionRecord = ScrapeSessionRecord(
      sessionId = UuidGenerator.newUuid(),
      query = ScrapeQueryRecord(terms = listOf("Android"), location = "Pittsburgh"),
      portals = ScrapePortalsRecord(requested = listOf("ashby-search"), succeeded = listOf("ashby-search")),
      counts = ScrapeSessionCountsRecord(discovered = 5, newPostings = 2, duplicates = 3),
      createdAt = "2026-12-02T01:00:00Z",
      completedAt = "2026-12-02T01:00:10Z",
    )

    val sessionProto = ScrapeSessionRecordBuilder.toProto(sessionRecord)
    val sessionFromProto = ScrapeSessionRecordBuilder.fromProto(sessionProto)
    assertEquals(sessionRecord.sessionId, sessionFromProto.sessionId)
    assertEquals(sessionRecord.portals, sessionFromProto.portals)
    assertEquals(sessionRecord.counts, sessionFromProto.counts)

    val remoteSessionMap = ScrapeSessionRecordBuilder.toRemoteMap(sessionProto)
    assertTrue(remoteSessionMap["query"] is Map<*, *>)
    assertTrue(remoteSessionMap["portals"] is Map<*, *>)
    assertTrue(remoteSessionMap["counts"] is Map<*, *>)
  }

  @Test
  fun `SkillToolErrorRecord and Descriptor round-trip SkillId polymorphic values`() {
    val error = SkillToolErrorRecord(
      error = "Remote unreachable",
      code = "REMOTE_UNAVAILABLE",
      skillId = SkillId.Search.WORKDAY,
      retryable = true,
    )
    val descriptor = SkillDescriptorRecord(
      id = SkillId.Workflow.JOB_SCRAPER,
      description = "Orchestrate multi-portal scraping",
      endpoints = listOf("/jobs/scrape"),
    )
    val encodedErr = SkillToolJson.encodeToString(error)
    val encodedDesc = SkillToolJson.encodeToString(descriptor)
    assertEquals(error, SkillToolJson.decodeFromString<SkillToolErrorRecord>(encodedErr))
    assertEquals(descriptor, SkillToolJson.decodeFromString<SkillDescriptorRecord>(encodedDesc))
  }
}
