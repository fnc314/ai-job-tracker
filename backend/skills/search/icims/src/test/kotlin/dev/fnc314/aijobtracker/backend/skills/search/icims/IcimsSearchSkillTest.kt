package dev.fnc314.aijobtracker.backend.skills.search.icims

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

class IcimsSearchSkillTest {
  @Test
  fun `search parses icims rows with relative href and Remote dd tag and detail parses json-ld`() = runTest {
    val searchHtml =
      """
      <div class="row">
        <a href="/jobs/2272/senior-mobile-engineer/job?in_iframe=1"><h3>Senior Mobile Engineer</h3></a>
        <span class="field-label">Location</span><span>US-PA-Pittsburgh</span>
        <dt>Remote</dt><dd>Yes</dd>
      </div>
      """.trimIndent()

    val detailHtml =
      """
      <html>
        <script type="application/ld+json">
        {
          "@type": "JobPosting",
          "title": "Senior Mobile Engineer",
          "hiringOrganization": { "name": "ComPsych" },
          "employmentType": "FULL_TIME",
          "datePosted": "2026-12-01",
          "jobLocation": { "address": { "addressLocality": "Chicago", "addressRegion": "IL", "addressCountry": "US" } },
          "description": "<p>Build Android &amp; Kotlin platforms</p>"
        }
        </script>
      </html>
      """.trimIndent()

    val engine = MockEngine { request ->
      val body = if ("/jobs/search" in request.url.encodedPath) {
        searchHtml
      } else {
        detailHtml
      }
      respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html"))
    }

    val descriptor = IcimsSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(
      PortalSearchQuery(query = "Mobile", targets = listOf("careers-compsych.icims.com")),
    )
    assertEquals(1, resp.results.size)
    val posting = resp.results.first()
    assertEquals("ComPsych", posting.company.name)
    assertTrue(posting.location.raw.contains("Remote"))
    assertEquals(
      "https://careers-compsych.icims.com/jobs/2272/senior-mobile-engineer/job",
      posting.links.canonicalApply,
    )

    val detail = descriptor.detailProvider?.invoke(posting.links.canonicalApply, null)
    assertEquals("FULL_TIME", detail?.employment?.type)
    assertTrue(detail?.posting?.description?.contains("Android & Kotlin") == true)
  }
}
