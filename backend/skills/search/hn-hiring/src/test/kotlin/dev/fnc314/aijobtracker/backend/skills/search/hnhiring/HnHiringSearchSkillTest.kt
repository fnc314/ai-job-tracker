package dev.fnc314.aijobtracker.backend.skills.search.hnhiring

import dev.fnc314.aijobtracker.backend.skills.runtime.SkillHttpClientFactory
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HnHiringSearchSkillTest {
  @Test
  fun `search resolves latest hiring story and parses header line and detail item`() = runTest {
    val engine = MockEngine { request ->
      val path = request.url.encodedPath
      val body = when {
        "search_by_date" in path -> {
          """{"hits":[{"objectID":"999999","title":"Ask HN: Who is hiring? (December 2026)"}]}"""
        }

        path.endsWith("/items/888111") -> {
          """{"id":888111,"author":"founder","text":"Acme Corp | Principal Android | Remote<p>Kotlin &amp; Compose</p>","created_at":"2026-12-01T15:00:00Z"}"""
        }

        else -> {
          """{"hits":[{"objectID":"888111","author":"founder","comment_text":"Acme Corp | Principal Android | Remote<p>Kotlin &amp; Compose</p>","created_at":"2026-12-01T15:00:00Z"}]}"""
        }
      }
      respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    val descriptor = HnHiringSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(PortalSearchQuery(query = "Android", location = "Remote"))
    assertEquals(1, resp.results.size)
    assertEquals("Acme Corp", resp.results.first().company.name)
    assertEquals("Principal Android", resp.results.first().role.title)
    assertTrue(resp.results.first().description.contains("Kotlin & Compose"))

    val detail = descriptor.detailProvider?.invoke("https://news.ycombinator.com/item?id=888111", null)
    assertEquals("Acme Corp", detail?.posting?.company?.name)
  }
}
