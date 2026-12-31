package dev.fnc314.aijobtracker.backend.skills.search.lever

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

class LeverSearchSkillTest {
  @Test
  fun `search and detail parse lever json postings`() = runTest {
    val nowMs = System.currentTimeMillis()
    val item =
      """
      {
        "id": "lev-1",
        "text": "Staff Android Engineer",
        "createdAt": $nowMs,
        "workplaceType": "remote",
        "categories": { "location": "Remote - US", "team": "Mobile", "commitment": "Full-time" },
        "hostedUrl": "https://jobs.lever.co/spotify/lev-1",
        "applyUrl": "https://jobs.lever.co/spotify/lev-1/apply",
        "descriptionPlain": "Kotlin & Gradle",
        "additionalPlain": "Equal opportunity"
      }
      """.trimIndent()

    val engine = MockEngine { request ->
      val body = if (request.url.encodedPath.endsWith("/lev-1")) {
        item
      } else {
        "[$item]"
      }
      respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    val descriptor = LeverSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(PortalSearchQuery(query = "Android", targets = listOf("spotify")))
    assertEquals(1, resp.results.size)
    assertEquals("Spotify", resp.results.first().company.name)

    val detail = descriptor.detailProvider?.invoke("https://jobs.lever.co/spotify/lev-1", null)
    assertEquals("Full-time", detail?.employment?.type)
    assertTrue(detail?.posting?.description?.contains("Additional Info") == true)
  }
}
