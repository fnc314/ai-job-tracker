package dev.fnc314.aijobtracker.backend.skills.search.ashby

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

class AshbySearchSkillTest {
  @Test
  fun `search filters and interleaves results and detail resolves board job`() = runTest {
    val payload =
      """
      {
        "jobs": [
          {
            "id": "job-1",
            "title": "Principal Android Engineer",
            "department": "Mobile",
            "location": "San Francisco",
            "isRemote": true,
            "publishedAt": "2026-12-01T12:00:00Z",
            "jobUrl": "https://jobs.ashbyhq.com/openai/job-1?utm_source=x",
            "applyUrl": "https://jobs.ashbyhq.com/openai/job-1/application",
            "employmentType": "FullTime",
            "descriptionPlain": "Kotlin Jetpack Compose architecture"
          },
          {
            "id": "job-2",
            "title": "Sales Operations Manager",
            "department": "GTM",
            "location": "New York",
            "isRemote": false,
            "jobUrl": "https://jobs.ashbyhq.com/openai/job-2"
          }
        ]
      }
      """.trimIndent()

    val engine = MockEngine { request ->
      assertTrue(request.url.encodedPath.contains("/posting-api/job-board/"))
      respond(
        content = payload,
        status = HttpStatusCode.OK,
        headers = headersOf(HttpHeaders.ContentType, "application/json"),
      )
    }

    val descriptor = AshbySearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val searchResp = descriptor.searchProvider(
      PortalSearchQuery(query = "Android", location = "Remote", targets = listOf("openai")),
    )
    assertEquals(1, searchResp.results.size)
    assertEquals("https://jobs.ashbyhq.com/openai/job-1", searchResp.results.first().links.normalized)

    val detailResp = descriptor.detailProvider?.invoke("https://jobs.ashbyhq.com/openai/job-1", null)
    assertEquals("FullTime", detailResp?.employment?.type)
    assertEquals("Kotlin Jetpack Compose architecture", detailResp?.posting?.description)
  }
}
