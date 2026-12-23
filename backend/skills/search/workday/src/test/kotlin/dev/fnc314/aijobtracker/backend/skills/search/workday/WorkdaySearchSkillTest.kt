package dev.fnc314.aijobtracker.backend.skills.search.workday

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

class WorkdaySearchSkillTest {
  @Test
  fun `search interleaves tenants fairly and detail decodes jobPostingInfo`() = runTest {
    val engine = mockWorkdayEngine()

    val descriptor = WorkdaySearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(
      PortalSearchQuery(query = "Android", targets = listOf("nvidia", "paypal"), limit = 2),
    )
    assertEquals(2, resp.results.size)
    // Round-robin interleaving takes 1st from nvidia then 1st from paypal
    assertEquals("Nvidia", resp.results[0].company.name)
    assertEquals("PayPal", resp.results[1].company.name)

    val detail = descriptor.detailProvider?.invoke(resp.results[0].links.canonicalApply, null)
    assertEquals("JR100", detail?.posting?.id)
    assertTrue(detail?.posting?.description?.contains("Android & Compose") == true)
  }

  private fun mockWorkdayEngine(): MockEngine = MockEngine { request ->
    val url = request.url.toString()
    when {
      url.endsWith("/nvidia/NVIDIAExternalCareerSite/jobs") -> {
        respond(
          content = """
            {
              "jobPostings": [
                {"title": "Principal Android", "externalPath": "/job/SC/Principal-Android_JR100", "locationsText": "Santa Clara, CA", "bulletFields": ["JR100"]},
                {"title": "Senior Android", "externalPath": "/job/SC/Senior-Android_JR101", "locationsText": "Remote", "bulletFields": ["JR101"]}
              ]
            }
          """.trimIndent(),
          status = HttpStatusCode.OK,
          headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )
      }

      url.endsWith("/paypal/custom_careers/jobs") -> {
        respond(
          content = """
            {
              "jobPostings": [
                {"title": "Staff Mobile Engineer", "externalPath": "/job/SJ/Staff-Mobile_R200", "locationsText": "San Jose, CA", "bulletFields": ["R200"]}
              ]
            }
          """.trimIndent(),
          status = HttpStatusCode.OK,
          headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )
      }

      "/wday/cxs/nvidia/NVIDIAExternalCareerSite/job/" in url -> {
        respond(
          content = """
            {
              "jobPostingInfo": {
                "id": "JR100",
                "title": "Principal Android",
                "location": "Santa Clara, CA",
                "postedOn": "Posted Today",
                "jobDescription": "<p>Build Android &amp; Compose tools.</p>"
              }
            }
          """.trimIndent(),
          status = HttpStatusCode.OK,
          headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )
      }

      else -> {
        respond(
          """{"jobPostings": []}""",
          HttpStatusCode.OK,
          headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )
      }
    }
  }
}
