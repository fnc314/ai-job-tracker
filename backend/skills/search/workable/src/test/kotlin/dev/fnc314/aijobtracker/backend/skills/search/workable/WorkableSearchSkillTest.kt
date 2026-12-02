package dev.fnc314.aijobtracker.backend.skills.search.workable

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

class WorkableSearchSkillTest {
  @Test
  fun `search handles empty accounts and maps widget jobs`() = runTest {
    val engine = MockEngine { request ->
      val body = if ("the-fabulous" in request.url.encodedPath) {
        """
        {
          "name": "The Fabulous",
          "jobs": [
            {
              "shortcode": "ABC123",
              "title": "Staff Android Engineer",
              "city": "Pittsburgh",
              "country": "United States",
              "telecommuting": true,
              "url": "https://apply.workable.com/the-fabulous/j/ABC123/",
              "published_on": "2026-12-01"
            }
          ]
        }
        """.trimIndent()
      } else {
        """{"name": "Empty", "jobs": []}"""
      }
      respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    val descriptor = WorkableSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(
      PortalSearchQuery(query = "Android", targets = listOf("the-fabulous", "form")),
    )
    assertEquals(1, resp.results.size)
    val posting = resp.results.first()
    assertEquals("The Fabulous", posting.company.name)
    assertTrue(posting.location.raw.contains("Remote"))
    assertEquals("ABC123", posting.id)
  }
}
