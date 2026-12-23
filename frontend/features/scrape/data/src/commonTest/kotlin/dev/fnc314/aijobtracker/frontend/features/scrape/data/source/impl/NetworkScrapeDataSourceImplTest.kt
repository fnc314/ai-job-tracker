package dev.fnc314.aijobtracker.frontend.features.scrape.data.source.impl

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class NetworkScrapeDataSourceImplTest {
  @Test
  fun `given registered skills when loading portal options then only search skills are mapped`() = runTest {
    val requests = mutableListOf<HttpRequestData>()
    val client = testClient { request ->
      requests += request
      respond(
        """[{"id":"ashby-search","description":"Search Ashby boards"},{"id":"job-scraper","description":"Scrape jobs"}]""",
        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
      )
    }
    val source = NetworkScrapeDataSourceImpl(client, "https://backend.example.test", "test-key")

    val portals = source.getPortalOptions()

    assertEquals("/skills", requests.single().url.encodedPath)
    assertEquals("test-key", requests.single().headers["X-Api-Key"])
    assertEquals(listOf("ashby-search"), portals.map { it.id })
    assertEquals("Ashby", portals.single().name)
    assertEquals("ashby-search", portals.single().id)
    client.close()
  }

  @Test
  fun `given cached sessions when loading sessions and postings then summaries and statuses are mapped`() = runTest {
    val requests = mutableListOf<HttpRequestData>()
    val client = testClient { request ->
      requests += request
      when (request.url.encodedPath) {
        "/scrape/sessions" -> {
          respond(
            """{"sessions":[{"sessionId":"session-1","createdAt":"2026-12-02T10:00:00Z","triggeredBy":"ACTOR_IMPORT","portals":{"requested":["ashby-search","lever-search"]},"counts":{"discovered":3}}]}""",
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }

        else -> {
          respond(
            sessionDetailJson,
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }
      }
    }
    val source = NetworkScrapeDataSourceImpl(client, "https://backend.example.test", "test-key")

    val session = source.getSessions().single()
    val postings = source.getPostings("session-1")

    assertTrue(session.isImported)
    assertEquals(2, session.portalCount)
    assertEquals(3, session.discoveredCount)
    assertEquals(1, session.highFitCount)
    assertEquals(1, session.mediumFitCount)
    assertEquals(1, session.lowFitCount)
    assertEquals(
      listOf(ScrapedPostingStatus.New, ScrapedPostingStatus.Investigating, ScrapedPostingStatus.Ignored),
      postings.map { it.status },
    )
    assertEquals("Staff Android Engineer", postings.first().role)
    assertTrue(requests.all { it.headers["X-Api-Key"] == "test-key" })
    assertTrue(requests.any { it.url.encodedPath == "/scrape/sessions" && it.url.parameters["limit"] == "30" })
    client.close()
  }

  @Test
  fun `given scrape config and posting when launching and triaging then expected API contracts are used`() = runTest {
    val requests = mutableListOf<HttpRequestData>()
    val client = launchAndTriageClient(requests)
    val source = NetworkScrapeDataSourceImpl(client, "https://backend.example.test", "test-key")

    assertEquals(
      "new-session",
      source.launch(
        ScrapeLaunchConfig(listOf("Android Engineer", "Kotlin"), listOf("ashby-search"), includeRemote = false),
      ),
    )
    source.archive("session-1")
    source.updatePostingStatus("posting-1", ScrapedPostingStatus.Ignored)
    val ranked = source.rankPosting("posting-1")

    assertEquals("Ranked", ranked?.status?.name)
    assertEquals("true", requests.first { it.url.encodedPath == "/jobs/scrape" }.url.parameters["async"])
    val launchBody = bodyText(requests.first { it.url.encodedPath == "/jobs/scrape" })
    val statusBody = bodyText(requests.first { it.method == HttpMethod.Patch })
    val rankBody = bodyText(requests.first { it.url.encodedPath.endsWith("/rank") })
    assertTrue(launchBody.contains("\"includeRemote\":false"))
    assertTrue(statusBody.contains("\"status\":\"IGNORED\""))
    assertTrue(rankBody.contains("\"useAi\":true"))
    assertFalse(requests.any { it.url.host != "backend.example.test" })
    client.close()
  }

  @Test
  fun `given accepted async scrape when polling then progress is emitted and session id is returned`() = runTest {
    val requests = mutableListOf<HttpRequestData>()
    val client = testClient { request ->
      requests += request
      when (request.method to request.url.encodedPath) {
        HttpMethod.Post to "/jobs/scrape" -> {
          respond(
            """{"jobId":"scrape-job-1","status":"IN_PROGRESS","completedPortals":0,"totalPortals":2}""",
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }

        HttpMethod.Get to "/scrape/jobs/scrape-job-1" -> {
          val pollNumber = requests.count { it.method == HttpMethod.Get }
          val body = if (pollNumber == 1) {
            """{"jobId":"scrape-job-1","status":"IN_PROGRESS","completedPortals":1,"totalPortals":2}"""
          } else {
            """{"jobId":"scrape-job-1","status":"SUCCESS","completedPortals":2,"totalPortals":2,"sessionId":"completed-session"}"""
          }
          respond(body, headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }

        else -> {
          error("Unexpected request: ${request.method} ${request.url.encodedPath}")
        }
      }
    }
    val source = NetworkScrapeDataSourceImpl(client, "https://backend.example.test", "test-key")
    val progress = mutableListOf<Pair<Int, Int>>()

    val sessionId = source.launch(
      ScrapeLaunchConfig(listOf("Android Engineer"), listOf("ashby-search", "lever-search"), includeRemote = false),
    ) { completedPortals, totalPortals -> progress += completedPortals to totalPortals }

    assertEquals("completed-session", sessionId)
    assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), progress)
    assertEquals(2, requests.count { it.method == HttpMethod.Get && it.url.encodedPath == "/scrape/jobs/scrape-job-1" })
    assertTrue(requests.all { it.headers["X-Api-Key"] == "test-key" })
    client.close()
  }

  @Test
  fun `given backend portal snapshots when polling then completed portal counts are emitted`() = runTest {
    var pollNumber = 0
    val client = testClient { request ->
      when (request.method to request.url.encodedPath) {
        HttpMethod.Post to "/jobs/scrape" -> {
          respond(
            """{"jobId":"scrape-job-3","status":"IN_PROGRESS","portals":{"ashby-search":{"status":"PENDING"},"lever-search":{"status":"PENDING"}}}""",
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }

        HttpMethod.Get to "/scrape/jobs/scrape-job-3" -> {
          pollNumber += 1
          val snapshot = if (pollNumber == 1) {
            """{"jobId":"scrape-job-3","status":"IN_PROGRESS","portals":{"ashby-search":{"status":"COMPLETED"},"lever-search":{"status":"IN_PROGRESS"}}}"""
          } else {
            """{"jobId":"scrape-job-3","status":"COMPLETED","sessionId":"backend-session","portals":{"ashby-search":{"status":"COMPLETED"},"lever-search":{"status":"COMPLETED"}}}"""
          }
          respond(snapshot, headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }

        else -> {
          error("Unexpected request: ${request.method} ${request.url.encodedPath}")
        }
      }
    }
    val source = NetworkScrapeDataSourceImpl(client, "https://backend.example.test", "test-key")
    val progress = mutableListOf<Pair<Int, Int>>()

    val sessionId = source.launch(
      ScrapeLaunchConfig(listOf("Android Engineer"), listOf("ashby-search", "lever-search"), includeRemote = false),
    ) { completedPortals, totalPortals -> progress += completedPortals to totalPortals }

    assertEquals("backend-session", sessionId)
    assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), progress)
    client.close()
  }

  @Test
  fun `given failed async scrape when polling then launch throws the backend error`() = runTest {
    val client = testClient { request ->
      when (request.method to request.url.encodedPath) {
        HttpMethod.Post to "/jobs/scrape" -> {
          respond(
            """{"jobId":"scrape-job-2","status":"IN_PROGRESS"}""",
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }

        HttpMethod.Get to "/scrape/jobs/scrape-job-2" -> {
          respond(
            """{"jobId":"scrape-job-2","status":"FAILED","error":"Portal search failed"}""",
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }

        else -> {
          error("Unexpected request: ${request.method} ${request.url.encodedPath}")
        }
      }
    }
    val source = NetworkScrapeDataSourceImpl(client, "https://backend.example.test", "test-key")

    val error = assertFailsWith<IllegalStateException> {
      source.launch(ScrapeLaunchConfig(listOf("Android"), listOf("ashby-search"), includeRemote = true))
    }

    assertEquals("Portal search failed", error.message)
    client.close()
  }

  private fun testClient(handler: io.ktor.client.engine.mock.MockRequestHandler): HttpClient =
    HttpClient(MockEngine(handler)) {
      install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
      }
    }

  private fun bodyText(request: HttpRequestData): String = (request.body as TextContent).text

  private companion object {
    private val sessionDetailJson: String = """
      {
        "session":{"sessionId":"session-1","createdAt":"2026-12-02T10:00:00Z","triggeredBy":"ACTOR_IMPORT","portals":{"requested":["ashby-search","lever-search"]},"counts":{"discovered":3}},
        "postings":[
          {"id":"job-high","uuid":"posting-high","role":{"title":"Staff Android Engineer"},"company":{"name":"Example"},"location":{"raw":"New York, NY","workMode":"HYBRID"},"evaluation":{"fitRating":91},"source":{"portal":"ashby-search"},"links":{"canonicalApply":"https://jobs.example.test/high"}},
          {"id":"job-mid","uuid":"posting-mid","role":{"title":"Android Engineer"},"company":{"name":"Example"},"location":{"raw":"Remote, US","workMode":"REMOTE"},"evaluation":{"fitRating":60},"source":{"portal":"lever-search"},"links":{"canonicalApply":"https://jobs.example.test/mid"}},
          {"id":"job-low","uuid":"posting-low","role":{"title":"Mobile Engineer"},"company":{"name":"Example"},"location":{"raw":"Pittsburgh, PA","workMode":"ONSITE"},"evaluation":{"fitRating":40},"source":{"portal":"ashby-search"},"links":{"canonicalApply":"https://jobs.example.test/low"}}
        ],
        "postingStatuses":{"posting-high":"NEW","posting-mid":"REVIEWED","posting-low":"IGNORED"}
      }
    """.trimIndent()
  }

  private fun launchAndTriageClient(requests: MutableList<HttpRequestData>): HttpClient = testClient { request ->
    requests += request
    when (request.method to request.url.encodedPath) {
      HttpMethod.Post to "/jobs/scrape" -> {
        respond(
          """{"session":{"sessionId":"new-session"},"postings":[],"newPostingsCount":0,"duplicateCount":0}""",
          headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
        )
      }

      HttpMethod.Delete to "/scrape/sessions/session-1" -> {
        respond("{}")
      }

      HttpMethod.Patch to "/scrape/postings/posting-1/status" -> {
        respond("{}")
      }

      HttpMethod.Post to "/scrape/postings/posting-1/rank" -> {
        respond(
          """
            {
              "posting": {
                "id": "job-1",
                "uuid": "posting-1",
                "role": {"title": "Senior Engineer"},
                "company": {"name": "Example"},
                "evaluation": {"fitRating": 91},
                "source": {"portal": "ashby-search"},
                "links": {"canonicalApply": "https://jobs.example.test/1"}
              },
              "deterministicScore": 91,
              "verdict": "STRONG"
            }
          """.trimIndent(),
          headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
        )
      }

      else -> {
        error("Unexpected request: ${request.method} ${request.url.encodedPath}")
      }
    }
  }
}
