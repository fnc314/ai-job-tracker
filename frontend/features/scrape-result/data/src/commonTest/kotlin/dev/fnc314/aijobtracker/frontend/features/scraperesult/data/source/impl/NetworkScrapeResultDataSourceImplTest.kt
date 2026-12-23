package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.impl

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class NetworkScrapeResultDataSourceImplTest {
  @Test
  fun `given a cached posting when loading details ranking and triaging then cached endpoints are used`() = runTest {
    val requests = mutableListOf<HttpRequestData>()
    val client = cachedPostingClient(requests)
    val source = NetworkScrapeResultDataSourceImpl(client, "https://backend.example.test", "test-key")

    val detail = assertNotNull(source.getPostingDetail("posting-1"))
    val ranked = assertNotNull(source.rankPosting("posting-1"))
    source.updatePostingStatus("posting-1", ScrapedPostingStatus.Ignored)

    assertEquals("Staff Android Engineer", detail.role)
    assertEquals("Example", detail.employer)
    assertEquals("Remote · REMOTE", detail.location)
    assertEquals("https://jobs.example.test/1", detail.url)
    assertEquals(listOf("Kotlin", "Android"), detail.matchingSkills)
    assertEquals("Strong Kotlin and Android fit", detail.fitAssessment)
    assertEquals("Staff Android Engineer", ranked.role)
    assertEquals(4, requests.size)
    assertTrue(requests.all { it.headers["X-Api-Key"] == "test-key" })
    assertEquals(
      listOf(
        "/scrape/postings/posting-1",
        "/scrape/postings/posting-1/detail",
        "/scrape/postings/posting-1/rank",
        "/scrape/postings/posting-1/status",
      ),
      requests.map { it.url.encodedPath },
    )
    client.close()
  }

  private companion object {
    private val cachedPostingJson: String = """
      {
        "id":"job-1",
        "uuid":"posting-1",
        "role":{"title":"Staff Android Engineer"},
        "company":{"name":"Example"},
        "location":{"raw":"Remote","workMode":"REMOTE"},
        "evaluation":{"fitRating":91,"quickFitBand":"STRONG","verdict":"Strong Kotlin and Android fit"},
        "source":{"portal":"ashby-search"},
        "links":{"source":"https://jobs.example.test/1","canonicalApply":"https://jobs.example.test/1"},
        "description":"Cached job description."
      }
    """.trimIndent()
    private val detailJson: String = """
      {
        "posting": {
          "id":"job-1",
          "uuid":"posting-1",
          "role":{"title":"Staff Android Engineer"},
          "company":{"name":"Example"},
          "location":{"raw":"Remote","workMode":"REMOTE"},
          "evaluation":{"fitRating":91,"quickFitBand":"STRONG","verdict":"Strong Kotlin and Android fit"},
          "source":{"portal":"ashby-search"},
          "links":{"source":"https://jobs.example.test/1","canonicalApply":"https://jobs.example.test/1","recruiterSearch":"https://linkedin.example.test/recruiters","peerSearch":"https://linkedin.example.test/team"},
          "keyRequirements":["Kotlin","Android"],
          "description":"Build Kotlin and Android apps."
        },
        "employment":{"type":"FullTime","seniority":"Staff"}
      }
    """.trimIndent()

    private val rankJson: String = """
      {
        "posting": {
          "id":"job-1",
          "uuid":"posting-1",
          "role":{"title":"Staff Android Engineer"},
          "company":{"name":"Example"},
          "location":{"raw":"Remote","workMode":"REMOTE"},
          "evaluation":{"fitRating":94,"quickFitBand":"STRONG","verdict":"Strong match"},
          "source":{"portal":"ashby-search"},
          "links":{"canonicalApply":"https://jobs.example.test/1"},
          "keyRequirements":["Kotlin","Android"],
          "description":"Build Kotlin and Android apps."
        },
        "deterministicScore":94,
        "verdict":"STRONG"
      }
    """.trimIndent()
  }

  private fun cachedPostingClient(requests: MutableList<HttpRequestData>): HttpClient = HttpClient(
    MockEngine { request ->
      requests += request
      when (request.method to request.url.encodedPath) {
        HttpMethod.Get to "/scrape/postings/posting-1" -> {
          respond(
            cachedPostingJson,
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }

        HttpMethod.Post to "/scrape/postings/posting-1/detail" -> {
          respond(
            detailJson,
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }

        HttpMethod.Post to "/scrape/postings/posting-1/rank" -> {
          respond(
            rankJson,
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
          )
        }

        HttpMethod.Patch to "/scrape/postings/posting-1/status" -> {
          respond("{}")
        }

        else -> {
          error("Unexpected request: ${request.method} ${request.url.encodedPath}")
        }
      }
    },
  ) {
    install(ContentNegotiation) {
      json(Json { ignoreUnknownKeys = true })
    }
  }
}
