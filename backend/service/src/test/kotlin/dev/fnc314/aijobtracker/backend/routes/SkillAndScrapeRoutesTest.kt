package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.scraping.JobScraperService
import dev.fnc314.aijobtracker.backend.scraping.PortalSkillRegistry
import dev.fnc314.aijobtracker.backend.security.ApiKeyAuthPlugin
import dev.fnc314.aijobtracker.backend.security.ApiKeyAuthSettings
import dev.fnc314.aijobtracker.backend.service.InMemoryScrapeCacheRepository
import dev.fnc314.aijobtracker.backend.service.ScoringConfigRepository
import dev.fnc314.aijobtracker.backend.service.ScoringConfigStore
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalDetailProvider
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchProvider
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSkillDescriptor
import dev.fnc314.aijobtracker.records.parser.PaginationMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalDetailResponseRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingEmploymentRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingLocationRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.install
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SkillAndScrapeRoutesTest {
  @Test
  fun `ApiKeyAuthPlugin enforces key on skill and scrape endpoints`(): Unit = testApplication {
    val previousProvider = ApiKeyAuthSettings.keyProvider
    ApiKeyAuthSettings.keyProvider = { "secret-key" }
    try {
      val scraper = mockScraperService()
      val cache = InMemoryScrapeCacheRepository()
      application {
        routing {
          route("") {
            install(ApiKeyAuthPlugin)
            skillRoutes(scraper)
            scrapingRoutes(scraper, cacheRepository = cache)
          }
        }
      }

      val unauth = client.get("/skills")
      assertEquals(HttpStatusCode.Unauthorized, unauth.status)

      val auth = client.get("/skills") {
        header("X-Api-Key", "secret-key")
      }
      assertEquals(HttpStatusCode.OK, auth.status)
      val arr = SkillToolJson.parseToJsonElement(auth.bodyAsText()).jsonArray
      assertTrue(arr.any { it.jsonObject["id"]?.jsonPrimitive?.content == "ashby-search" })
    } finally {
      ApiKeyAuthSettings.keyProvider = previousProvider
    }
  }

  @Test
  fun `skill routes serve search, detail, health, and 400 on unknown portal`(): Unit = testApplication {
    val scraper = mockScraperService()
    application {
      routing {
        skillRoutes(scraper)
      }
    }

    val searchResp = client.post("/skills/search/ashby") {
      contentType(ContentType.Application.Json)
      setBody("""{"query":"Android","limit":5}""")
    }
    assertEquals(HttpStatusCode.OK, searchResp.status)
    val parsedSearch = SkillToolJson.decodeFromString<PortalSearchResponseRecord>(searchResp.bodyAsText())
    assertEquals(1, parsedSearch.results.size)

    val badPortal = client.post("/skills/search/not-a-portal") {
      contentType(ContentType.Application.Json)
      setBody("""{"query":"Android"}""")
    }
    assertEquals(HttpStatusCode.BadRequest, badPortal.status)

    val detailResp = client.post("/skills/search/ashby/detail") {
      contentType(ContentType.Application.Json)
      setBody("""{"target":"openai","id":"job-1"}""")
    }
    assertEquals(HttpStatusCode.OK, detailResp.status)
    assertTrue(detailResp.bodyAsText().contains("Full description for job-1"))

    val singleHealth = client.get("/skills/search/health?portal=ashby-search")
    assertEquals(HttpStatusCode.OK, singleHealth.status)
    assertTrue(singleHealth.bodyAsText().contains("HEALTHY"))
  }

  @Test
  fun `scrape session lifecycle persists, lists, inspects, ranks, applies, and patches status`(): Unit =
    testApplication {
      val scraper = mockScraperService()
      val cache = InMemoryScrapeCacheRepository()
      application {
        routing {
          scrapingRoutes(scraper, cacheRepository = cache)
        }
      }

      val runResp = client.post("/jobs/scrape") {
        contentType(ContentType.Application.Json)
        setBody("""{"query":"Android","searches":["ashby-search"],"saveSeen":true}""")
      }
      assertEquals(HttpStatusCode.OK, runResp.status)
      val runPayload = SkillToolJson.decodeFromString<ScrapeRunResponse>(runResp.bodyAsText())
      assertEquals(1, runPayload.postings.size)
      val sessionId = runPayload.session.sessionId
      val postingUuid = runPayload.postings.first().uuid

      val listResp = client.get("/scrape/sessions")
      assertEquals(HttpStatusCode.OK, listResp.status)
      assertTrue(listResp.bodyAsText().contains(sessionId))

      val sessionDetailResp = client.get("/scrape/sessions/$sessionId?portal=ashby-search")
      assertEquals(HttpStatusCode.OK, sessionDetailResp.status)
      assertTrue(sessionDetailResp.bodyAsText().contains(postingUuid))

      val detailResp = client.post("/scrape/postings/$postingUuid/detail")
      assertEquals(HttpStatusCode.OK, detailResp.status)
      assertTrue(detailResp.bodyAsText().contains("Full description"))

      val rankResp = client.post("/scrape/postings/$postingUuid/rank") {
        contentType(ContentType.Application.Json)
        setBody("""{"useAi":false}""")
      }
      assertEquals(HttpStatusCode.OK, rankResp.status)
      assertTrue(rankResp.bodyAsText().contains("deterministicScore"))

      val applyResp = client.post("/scrape/postings/$postingUuid/apply") {
        contentType(ContentType.Application.Json)
        setBody("""{"persist":false}""")
      }
      assertEquals(HttpStatusCode.OK, applyResp.status)
      assertTrue(applyResp.bodyAsText().contains("canonicalApplyUrl"))

      val patchResp = client.patch("/scrape/postings/$postingUuid/status") {
        contentType(ContentType.Application.Json)
        setBody("""{"status":"REVIEWED"}""")
      }
      assertEquals(HttpStatusCode.OK, patchResp.status)

      val updatedSessionResp = client.get("/scrape/sessions/$sessionId")
      val postingStatuses = SkillToolJson.parseToJsonElement(updatedSessionResp.bodyAsText())
        .jsonObject["postingStatuses"]
        ?.jsonObject
      assertEquals("SCRAPED_POSTING_STATUS_REVIEWED", postingStatuses?.get(postingUuid)?.jsonPrimitive?.content)

      val markAppliedResp = client.patch("/scrape/postings/$postingUuid/status") {
        contentType(ContentType.Application.Json)
        setBody("""{"status":"APPLIED","appliedToId":"openai--staff-android-engineer"}""")
      }
      assertEquals(HttpStatusCode.OK, markAppliedResp.status)
      assertEquals("openai--staff-android-engineer", cache.getPosting(postingUuid)?.appliedToId)
    }

  @Test
  fun `given async scrape when polling job then progress, session, and notification are available`() = testApplication {
    val searchStarted = CompletableDeferred<Unit>()
    val releaseSearch = CompletableDeferred<Unit>()
    val completed = CompletableDeferred<ScrapeJobSnapshot>()
    val notified = CompletableDeferred<String>()
    val writtenSnapshots = CopyOnWriteArrayList<ScrapeJobSnapshot>()
    val cache = InMemoryScrapeCacheRepository()
    val runner = ScrapeJobRunner(
      snapshotWriter = { snapshot ->
        writtenSnapshots.add(snapshot)
        if (snapshot.status == "COMPLETED") {
          completed.complete(snapshot)
        }
      },
      snapshotReader = { null },
      completionNotifier = { snapshot -> notified.complete(snapshot.jobId) },
    )
    val scraper = mockScraperService(
      beforeSearch = {
        searchStarted.complete(Unit)
        releaseSearch.await()
      },
    )

    application {
      routing {
        scrapingRoutes(scraper, cache, inMemoryScoringConfigRepository(), runner)
      }
    }

    assertEquals(HttpStatusCode.NotFound, client.get("/scrape/jobs/unknown-job").status)

    val acceptedResponse = client.post("/jobs/scrape?async=true") {
      contentType(ContentType.Application.Json)
      setBody("""{"query":"Android","searches":["ashby-search"],"saveSeen":true}""")
    }
    assertEquals(HttpStatusCode.Accepted, acceptedResponse.status)
    val accepted = SkillToolJson.decodeFromString<ScrapeJobSnapshot>(acceptedResponse.bodyAsText())
    assertEquals("IN_PROGRESS", accepted.status)

    withTimeout(5_000) { searchStarted.await() }
    val inProgressResponse = client.get("/scrape/jobs/${accepted.jobId}")
    assertEquals(HttpStatusCode.OK, inProgressResponse.status)
    val inProgress = SkillToolJson.decodeFromString<ScrapeJobSnapshot>(inProgressResponse.bodyAsText())
    assertEquals(0, inProgress.portals["ashby-search"]?.completedQueries)

    releaseSearch.complete(Unit)
    val finalWrittenSnapshot = withTimeout(5_000) { completed.await() }
    assertEquals(accepted.jobId, withTimeout(5_000) { notified.await() })

    val finalResponse = client.get("/scrape/jobs/${accepted.jobId}")
    assertEquals(HttpStatusCode.OK, finalResponse.status)
    val finalSnapshot = SkillToolJson.decodeFromString<ScrapeJobSnapshot>(finalResponse.bodyAsText())
    assertEquals("COMPLETED", finalSnapshot.status)
    assertEquals("COMPLETED", finalSnapshot.portals["ashby-search"]?.status)
    assertEquals(1, finalSnapshot.discoveredCount)
    assertTrue(
      writtenSnapshots.any {
        it.status == "IN_PROGRESS" && it.portals["ashby-search"]?.completedQueries == 1
      },
    )
    val sessionId = finalWrittenSnapshot.sessionId ?: error("Completed job should include its scrape session ID.")
    assertNotNull(cache.getSession(sessionId))
  }

  @Test
  fun `given portal failure when async scrape completes then failure is recorded per portal`() = testApplication {
    val completed = CompletableDeferred<ScrapeJobSnapshot>()
    val runner = ScrapeJobRunner(
      snapshotWriter = { snapshot ->
        if (snapshot.status == "COMPLETED") {
          completed.complete(snapshot)
        }
      },
      snapshotReader = { null },
      completionNotifier = {},
    )
    application {
      routing {
        scrapingRoutes(
          scraperService = mockScraperService(searchFailure = IllegalStateException("portal unavailable")),
          cacheRepository = InMemoryScrapeCacheRepository(),
          scoringConfigRepository = inMemoryScoringConfigRepository(),
          scrapeJobRunner = runner,
        )
      }
    }

    val acceptedResponse = client.post("/jobs/scrape?async=true") {
      contentType(ContentType.Application.Json)
      setBody("""{"query":"Android","searches":["ashby-search"],"saveSeen":false}""")
    }
    assertEquals(HttpStatusCode.Accepted, acceptedResponse.status)
    val accepted = SkillToolJson.decodeFromString<ScrapeJobSnapshot>(acceptedResponse.bodyAsText())
    val finalSnapshot = withTimeout(5_000) { completed.await() }

    assertEquals("COMPLETED", finalSnapshot.status)
    assertEquals("FAILED", finalSnapshot.portals["ashby-search"]?.status)
    assertEquals("portal unavailable", finalSnapshot.portals["ashby-search"]?.error)
    assertEquals(accepted.jobId, finalSnapshot.jobId)
  }

  @Test
  fun `given includeRemote false when launching a scrape then remote postings are excluded`() = testApplication {
    val scraper = mockScraperService()
    application {
      routing {
        scrapingRoutes(scraper, cacheRepository = InMemoryScrapeCacheRepository())
      }
    }

    val response = client.post("/jobs/scrape") {
      contentType(ContentType.Application.Json)
      setBody("""{"query":"Android","searches":["ashby-search"],"includeRemote":false,"saveSeen":false}""")
    }
    val payload = SkillToolJson.decodeFromString<ScrapeRunResponse>(response.bodyAsText())

    assertEquals(HttpStatusCode.OK, response.status)
    assertTrue(payload.postings.isEmpty())
    assertEquals(0, payload.session.counts.discovered)
  }

  @Test
  fun `given an active session when deleting it then it is archived and removed from active history`() =
    testApplication {
      val scraper = mockScraperService()
      val cache = InMemoryScrapeCacheRepository()
      application {
        routing {
          scrapingRoutes(scraper, cacheRepository = cache)
        }
      }

      val runResp = client.post("/jobs/scrape") {
        contentType(ContentType.Application.Json)
        setBody("""{"query":"Android","searches":["ashby-search"],"saveSeen":true}""")
      }
      val sessionId = SkillToolJson.decodeFromString<ScrapeRunResponse>(runResp.bodyAsText()).session.sessionId

      val deleteResp = client.delete("/scrape/sessions/$sessionId")
      assertEquals(HttpStatusCode.OK, deleteResp.status)
      assertTrue(deleteResp.bodyAsText().contains(sessionId))

      val listResp = client.get("/scrape/sessions")
      assertFalse(listResp.bodyAsText().contains(sessionId))
      assertEquals(HttpStatusCode.NotFound, client.delete("/scrape/sessions/$sessionId").status)
    }

  private fun mockScraperService(
    beforeSearch: suspend () -> Unit = {},
    searchFailure: Exception? = null,
  ): JobScraperService {
    val sample = ScrapedPostingRecord(
      id = "job-1",
      source = PostingSourceRecord(portal = "ashby-search", channel = "ASHBY", board = "openai"),
      company = PostingCompanyRecord(name = "OpenAI"),
      role = PostingRoleRecord(title = "Principal Android Engineer"),
      location = PostingLocationRecord(raw = "Remote - US", workMode = "REMOTE"),
      links = PostingLinksRecord(
        source = "https://jobs.ashbyhq.com/openai/job-1",
        canonicalApply = "https://jobs.ashbyhq.com/openai/job-1",
      ),
    )
    val descriptor = PortalSkillDescriptor(
      id = SkillId.Search.ASHBY,
      description = "Mock Ashby",
      defaultTargets = listOf("openai"),
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query ->
        beforeSearch()
        searchFailure?.let { throw it }
        PortalSearchResponseRecord(
          meta = PortalSearchMetaRecord(
            skillId = SkillId.Search.ASHBY,
            query = query.query,
            pagination = PaginationMetaRecord(count = 1, total = 1),
          ),
          results = listOf(sample),
        )
      },
      detailProvider = PortalDetailProvider { _, id ->
        PortalDetailResponseRecord(
          posting = sample.copy(description = "Full description for ${id ?: "job-1"} Kotlin Jetpack Compose"),
          employment = PostingEmploymentRecord(type = "FullTime", seniority = "Principal"),
        )
      },
    )
    return JobScraperService.create(PortalSkillRegistry(mapOf(SkillId.Search.ASHBY to descriptor)))
  }

  private fun inMemoryScoringConfigRepository(): ScoringConfigRepository = ScoringConfigRepository(
    store = object : ScoringConfigStore {
      override fun readDocument(): Map<String, Any?>? = null

      override fun writeDocument(fields: Map<String, Any?>) = Unit

      override fun deleteDocument() = Unit
    },
  )
}
