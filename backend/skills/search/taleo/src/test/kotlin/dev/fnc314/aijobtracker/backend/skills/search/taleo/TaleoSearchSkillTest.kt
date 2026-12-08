package dev.fnc314.aijobtracker.backend.skills.search.taleo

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

class TaleoSearchSkillTest {
  @Test
  fun `search initializes session cookie and portal id and detail extracts descRequisition blocks`() = runTest {
    val descriptor = TaleoSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = taleoMockEngine()))
    val searchResp = descriptor.searchProvider(PortalSearchQuery(query = "Android", targets = listOf("cfopitt")))
    assertEquals(1, searchResp.results.size)
    val posting = searchResp.results.first()
    assertEquals("University of Pittsburgh", posting.company.name)
    assertEquals("Pittsburgh, PA", posting.location.raw)
    assertEquals("Nov 28, 2026", posting.dates.posted)

    val detail = descriptor.detailProvider?.invoke(posting.links.canonicalApply, null)
    assertEquals("Principal Android Architect", detail?.posting?.role?.title)
    assertTrue(detail?.posting?.description?.contains("Build native Kotlin mobile apps") == true)
  }

  private fun taleoMockEngine(): MockEngine = MockEngine { request ->
    val url = request.url.toString()
    when {
      "jobsearch.ftl" in url -> {
        respond(
          content = "<script>var config = { portal: '420123' };</script>",
          status = HttpStatusCode.OK,
          headers = headersOf(
            HttpHeaders.ContentType to listOf("text/html"),
            HttpHeaders.SetCookie to listOf("JSESSIONID=abc123; Path=/"),
          ),
        )
      }

      "rest/jobboard/searchjobs" in url -> {
        assertEquals(
          "abc123",
          request.headers[HttpHeaders.Cookie]?.substringAfter("JSESSIONID=")?.substringBefore(';'),
        )
        assertEquals("420123", request.url.parameters["portal"])
        respond(
          content = """
              {
                "requisitionList": [
                  {
                    "contestNo": "26000834",
                    "linkedColumn": 0,
                    "column": [
                      "<b>Principal Android Architect</b>",
                      "[\"Pittsburgh, PA\"]",
                      "Nov 28, 2026"
                    ]
                  }
                ]
              }
          """.trimIndent(),
          status = HttpStatusCode.OK,
          headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )
      }

      else -> {
        respond(
          content = """
            <html>
              <head><meta property="og:title" content="Principal Android Architect"/></head>
              <script>
                api.fillList('requisitionDescriptionInterface', 'descRequisition', [
                  '!*!%3Cp%3EBuild%20native%20Kotlin%20mobile%20apps%3C%2Fp%3E',
                  '!*!%3Cp%3EBuild%20native%20Kotlin%20mobile%20apps%3C%2Fp%3E',
                  'Pittsburgh%2C%20PA'
                ]);
              </script>
            </html>
          """.trimIndent(),
          status = HttpStatusCode.OK,
          headers = headersOf(HttpHeaders.ContentType, "text/html"),
        )
      }
    }
  }
}
