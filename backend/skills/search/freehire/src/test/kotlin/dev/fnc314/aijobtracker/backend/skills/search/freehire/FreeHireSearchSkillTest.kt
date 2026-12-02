package dev.fnc314.aijobtracker.backend.skills.search.freehire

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

class FreeHireSearchSkillTest {
  @Test
  fun `search calls api v1 jobs search with facets and handles detail`() = runTest {
    var requestedPath = ""
    val payload = sampleSearchPayload()
    val engine = MockEngine { request ->
      requestedPath = request.url.encodedPathAndQuery
      val body = if ("/api/v1/jobs/staff-android-acme-123" in requestedPath) {
        """{"data": ${payload.substringAfter("[").substringBeforeLast("]")}}"""
      } else {
        payload
      }
      respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    val descriptor = FreeHireSearchSkill.createDescriptor(
      httpClient = SkillHttpClientFactory.create(engine = engine),
      baseUrlOverride = "https://freehire.test",
    )
    val resp = descriptor.searchProvider(
      PortalSearchQuery(query = "Android", skills = listOf("kotlin"), seniority = "staff", jobAgeDays = 7),
    )
    assertTrue(requestedPath.startsWith("/api/v1/jobs/search"))
    assertTrue("posted_within_days=7" in requestedPath)
    assertEquals(1, resp.results.size)
    assertEquals("USD 180000-220000", resp.results.first().compensation?.rawText)

    val detail = descriptor.detailProvider?.invoke("https://freehire.me/jobs/staff-android-acme-123", null)
    assertEquals("staff", detail?.employment?.seniority)
  }

  private fun sampleSearchPayload(): String =
    """
    {
      "data": [
        {
          "public_slug": "staff-android-acme-123",
          "company": "Acme",
          "company_slug": "acme",
          "title": "Staff Android Engineer",
          "location": "Remote - US",
          "work_mode": "remote",
          "url": "https://acme.test/jobs/123",
          "description": "<p>Kotlin &amp; Compose</p>",
          "skills": ["Kotlin", "Android"],
          "posted_at": "2026-12-01T00:00:00Z",
          "enrichment": {
            "seniority": "staff",
            "category": "engineering",
            "employment_type": "full_time",
            "salary_min": 180000,
            "salary_max": 220000,
            "salary_currency": "USD"
          }
        }
      ],
      "meta": { "total": 1 }
    }
    """.trimIndent()
}
