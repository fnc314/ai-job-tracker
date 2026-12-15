package dev.fnc314.aijobtracker.backend.scraping

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchProvider
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSkillDescriptor
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.PaginationMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingLocationRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ScrapeOrchestratorTest {
  @Test
  fun `defaultRegistry covers all SkillId Search entries`() {
    assertEquals(SkillId.Search.entries.toSet(), PortalSkillRegistry.defaultRegistry().registeredIds())
  }

  @Test
  fun `JobScraperService isolates portal failures without aborting healthy portals`() = runTest {
    val registry = PortalSkillRegistry(
      mapOf(
        SkillId.Search.ASHBY to descriptorFor(SkillId.Search.ASHBY) {
          PortalSearchResponseRecord(
            meta = PortalSearchMetaRecord(
              skillId = SkillId.Search.ASHBY,
              pagination = PaginationMetaRecord(count = 1, total = 1),
            ),
            results = listOf(
              posting(
                "1",
                "ashby-search",
                "OpenAI",
                "Principal Android Engineer",
                "Remote",
                "https://jobs.ashbyhq.com/openai/1?utm_source=x",
              ),
            ),
          )
        },
        SkillId.Search.WORKDAY to descriptorFor(SkillId.Search.WORKDAY) {
          throw IOException("timeout talking to workday")
        },
      ),
    )

    val batch = JobScraperService.create(registry).searchAll(
      query = dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery(query = "Android"),
    )

    assertEquals(listOf(SkillId.Search.ASHBY), batch.succeeded)
    assertEquals(setOf(SkillId.Search.WORKDAY), batch.failed.keys)
    assertEquals(1, batch.postings.size)
  }

  @Test
  fun `ScrapeOrchestrator clusters mass postings, scores fit, deduplicates, and adds referral links`() = runTest {
    val orchestrator = ScrapeOrchestrator(JobScraperService.create(massPostingRegistry()))
    val result = orchestrator.execute(
      ScrapeRequest(
        terms = listOf("Android"),
        existingUrls = setOf("https://boards.greenhouse.io/stripe/jobs/1"),
        existingApplications = listOf(
          PostingSimilarity.Candidate(
            id = "figma-principal-android-architect",
            companyId = "figma",
            role = "Principal Android Architect",
            jobUrl = null,
            status = "APPLIED",
          ),
        ),
      ),
    )

    assertEquals("SCRAPE_COMPLETED", result.session.status)
    assertEquals(3, result.session.counts.discovered)
    assertEquals(1, result.session.counts.massPostingGroups)
    assertTrue(result.duplicatePostings.any { it.id == "gh-1" })
    assertTrue(result.duplicatePostings.any { it.id == "gh-3" })

    val nycStripe = result.postings.first { it.id == "gh-1" }
    val remoteStripe = result.postings.first { it.id == "gh-2" }
    assertNotNull(nycStripe.massPosting)
    assertEquals(remoteStripe.massPosting?.groupId, nycStripe.massPosting?.groupId)
    assertEquals(listOf("New York, NY", "Remote - US"), nycStripe.massPosting?.locations)
    assertTrue(remoteStripe.links.recruiterSearch.contains("linkedin.com/search/results/people"))
    assertEquals("REMOTE", remoteStripe.location.tier)
    assertTrue((remoteStripe.evaluation?.fitRating ?: 0) > 0)
  }

  private fun massPostingRegistry(): PortalSkillRegistry = PortalSkillRegistry(
    mapOf(
      SkillId.Search.GREENHOUSE to descriptorFor(SkillId.Search.GREENHOUSE) {
        PortalSearchResponseRecord(
          meta = PortalSearchMetaRecord(
            skillId = SkillId.Search.GREENHOUSE,
            pagination = PaginationMetaRecord(count = 3, total = 3),
          ),
          results = listOf(
            posting(
              id = "gh-1",
              portal = "greenhouse-search",
              company = "Stripe",
              title = "Staff Android Engineer",
              location = "New York, NY",
              url = "https://boards.greenhouse.io/stripe/jobs/1?utm_source=feed",
            ),
            posting(
              id = "gh-2",
              portal = "greenhouse-search",
              company = "Stripe",
              title = "Staff Android Engineer",
              location = "Remote - US",
              url = "https://boards.greenhouse.io/stripe/jobs/2",
            ),
            posting(
              id = "gh-3",
              portal = "greenhouse-search",
              company = "Figma",
              title = "Principal Android Architect",
              location = "Pittsburgh, PA",
              url = "https://boards.greenhouse.io/figma/jobs/3",
            ),
          ),
        )
      },
    ),
  )

  private fun descriptorFor(id: SkillId.Search, provider: PortalSearchProvider): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = id,
      description = "Test descriptor for ${id.slug}",
      searchProvider = provider,
    )

  private fun posting(
    id: String,
    portal: String,
    company: String,
    title: String,
    location: String,
    url: String,
  ): ScrapedPostingRecord = ScrapedPostingRecord(
    id = id,
    source = PostingSourceRecord(portal = portal),
    company = PostingCompanyRecord(name = company),
    role = PostingRoleRecord(title = title),
    location = PostingLocationRecord(raw = location),
    links = PostingLinksRecord(source = url, canonicalApply = url),
    description = "Kotlin Jetpack Compose modular Gradle architecture Android SDK",
  )
}
