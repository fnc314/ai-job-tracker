package dev.fnc314.aijobtracker.backend.skills.search.linkedin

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

class LinkedinSearchSkillTest {
  @Test
  fun `search parses guest html cards and detail extracts criteria and nested description`() = runTest {
    val searchHtml =
      """
      <li>
        <div data-entity-urn="urn:li:jobPosting:4426311357">
          <a class="base-card__full-link" href="https://www.linkedin.com/jobs/view/principal-android-4426311357?trk=public"></a>
          <h3 class="base-search-card__title">Principal Android &amp; KMP Engineer</h3>
          <h4 class="base-search-card__subtitle"><a href="https://www.linkedin.com/company/pnc">PNC Financial</a></h4>
          <span class="job-search-card__location">Pittsburgh, PA</span>
          <time class="job-search-card__listdate" datetime="2026-12-01"></time>
        </div>
      </li>
      """.trimIndent()

    val detailHtml =
      """
      <html>
        <h1 class="top-card-layout__title">Principal Android &amp; KMP Engineer</h1>
        <a class="topcard__org-name-link" href="https://www.linkedin.com/company/pnc">PNC Financial</a>
        <span class="topcard__flavor topcard__flavor--bullet">Pittsburgh, PA</span>
        <div class="show-more-less-html__markup"><p>Lead multi-module Kotlin architecture</p></div>
        <h3 class="description__job-criteria-subheader">Seniority level</h3>
        <span class="description__job-criteria-text">Mid-Senior level</span>
        <h3 class="description__job-criteria-subheader">Employment type</h3>
        <span class="description__job-criteria-text">Full-time</span>
      </html>
      """.trimIndent()

    val engine = MockEngine { request ->
      val body = if ("/jobPosting/" in request.url.encodedPath) {
        detailHtml
      } else {
        searchHtml
      }
      respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html"))
    }

    val descriptor = LinkedinSearchSkill.createDescriptor(SkillHttpClientFactory.create(engine = engine))
    val resp = descriptor.searchProvider(
      PortalSearchQuery(query = "Android", location = "Pittsburgh, PA", workMode = "hybrid", jobAgeDays = 7),
    )
    assertEquals(1, resp.results.size)
    assertEquals("Principal Android & KMP Engineer", resp.results.first().role.title)
    assertEquals("PNC Financial", resp.results.first().company.name)

    val detail = descriptor.detailProvider?.invoke("4426311357", null)
    assertEquals("Mid-Senior level", detail?.employment?.seniority)
    assertEquals("Full-time", detail?.employment?.type)
    assertTrue(detail?.posting?.description?.contains("Kotlin architecture") == true)
  }
}
