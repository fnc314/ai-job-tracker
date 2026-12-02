package dev.fnc314.aijobtracker.backend.skills.search.greenhouse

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

class GreenhouseSearchSkillTest {
  @Test
  fun `search filters jobs and detail strips html content`() = runTest {
    val engine = MockEngine { request ->
      val path = request.url.encodedPath
      val body = if (path.endsWith("/jobs/8851677002")) {
        """
        {
          "id": 8851677002,
          "title": "Principal Android Engineer",
          "company_name": "Duolingo",
          "location": { "name": "Pittsburgh, PA" },
          "absolute_url": "https://boards.greenhouse.io/duolingo/jobs/8851677002",
          "updated_at": "2026-12-01T10:00:00Z",
          "departments": [{ "name": "Mobile" }],
          "content": "&lt;p&gt;Build Kotlin apps&amp;tools&lt;/p&gt;"
        }
        """.trimIndent()
      } else {
        """
        {
          "jobs": [
            {
              "id": 8851677002,
              "title": "Principal Android Engineer",
              "company_name": "Duolingo",
              "location": { "name": "Pittsburgh, PA" },
              "absolute_url": "https://boards.greenhouse.io/duolingo/jobs/8851677002?gh_src=abc",
              "updated_at": "2026-12-01T10:00:00Z"
            }
          ]
        }
        """.trimIndent()
      }
      respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    val descriptor = GreenhouseSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(
      PortalSearchQuery(query = "Android", location = "Pittsburgh", targets = listOf("duolingo")),
    )
    assertEquals(1, resp.results.size)
    assertEquals("https://boards.greenhouse.io/duolingo/jobs/8851677002", resp.results.first().links.normalized)

    val detail = descriptor.detailProvider?.invoke("duolingo", "8851677002")
    assertEquals("Mobile", detail?.employment?.department)
    assertTrue(detail?.posting?.description?.contains("Kotlin") == true)
  }
}
