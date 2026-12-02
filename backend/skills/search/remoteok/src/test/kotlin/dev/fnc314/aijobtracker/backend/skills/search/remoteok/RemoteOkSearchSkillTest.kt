package dev.fnc314.aijobtracker.backend.skills.search.remoteok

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

class RemoteOkSearchSkillTest {
  @Test
  fun `search skips legal header, formats salary band, and supports detail`() = runTest {
    val payload =
      """
      [
        { "legal": "API disclaimer" },
        {
          "id": "9001",
          "slug": "remote-android-kotlin",
          "position": "Staff Android Engineer",
          "company": "RemoteCo",
          "location": "Worldwide",
          "salary_min": 180000,
          "salary_max": 220000,
          "tags": ["kotlin", "android"],
          "description": "<p>Build Kotlin apps</p>",
          "date": "2026-12-01T10:00:00Z",
          "url": "https://remoteok.com/l/9001"
        }
      ]
      """.trimIndent()

    val engine = MockEngine {
      respond(payload, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    val descriptor = RemoteOkSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(PortalSearchQuery(query = "kotlin"))
    assertEquals(1, resp.results.size)
    assertEquals("$180k-$220k", resp.results.first().compensation?.rawText)

    val detail = descriptor.detailProvider?.invoke("9001", null)
    assertEquals("Staff Android Engineer", detail?.posting?.role?.title)
  }
}
