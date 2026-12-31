package dev.fnc314.aijobtracker.backend.skills.search.smartrecruiters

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

class SmartRecruitersSearchSkillTest {
  @Test
  fun `search and detail parse smartrecruiters postings and jobAd sections`() = runTest {
    val searchPayload =
      """
      {
        "content": [
          {
            "id": "sr-777",
            "name": "Staff Android Engineer",
            "company": { "name": "Visa" },
            "location": { "fullLocation": "Austin, TX", "remote": true },
            "releasedDate": "2026-12-01T12:00:00Z"
          }
        ]
      }
      """.trimIndent()
    val detailPayload =
      """
      {
        "id": "sr-777",
        "name": "Staff Android Engineer",
        "company": { "name": "Visa" },
        "location": { "fullLocation": "Austin, TX", "remote": true },
        "typeOfEmployment": { "label": "Full-time" },
        "experienceLevel": { "label": "Mid-Senior Level" },
        "department": { "label": "Mobile Engineering" },
        "jobAd": {
          "sections": {
            "jobDescription": { "text": "<p>Kotlin &amp; Compose payments SDK</p>" },
            "qualifications": { "text": "<p>8+ years Android</p>" }
          }
        }
      }
      """.trimIndent()

    val engine = MockEngine { request ->
      val body = if (request.url.encodedPath.endsWith("/sr-777")) {
        detailPayload
      } else {
        searchPayload
      }
      respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    val descriptor = SmartRecruitersSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(PortalSearchQuery(query = "Android", targets = listOf("visa")))
    assertEquals(1, resp.results.size)
    assertTrue(resp.results.first().location.raw.contains("Remote"))

    val detail = descriptor.detailProvider?.invoke("visa", "sr-777")
    assertEquals("Full-time", detail?.employment?.type)
    assertTrue(detail?.posting?.description?.contains("Kotlin & Compose") == true)
  }
}
