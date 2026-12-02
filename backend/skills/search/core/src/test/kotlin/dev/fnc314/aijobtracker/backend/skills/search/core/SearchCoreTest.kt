package dev.fnc314.aijobtracker.backend.skills.search.core

import dev.fnc314.aijobtracker.records.parser.PaginationMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchCoreTest {
  @Test
  fun `HtmlTextUtils decodes entities, strips tags, and normalizes tracking URLs`() {
    val rawHtml = "<p>Staff &amp; Principal Engineer&#39;s team.<br/>Build&nbsp;Android&#x2122; apps.</p>"
    val stripped = HtmlTextUtils.stripHtmlTags(rawHtml)
    assertTrue(stripped.contains("Staff & Principal Engineer's team."))
    assertTrue(stripped.contains("Build Android™ apps."))

    assertEquals(
      "https://boards.greenhouse.io/stripe/jobs/123?gh_jid=123",
      HtmlTextUtils.normalizeUrl("https://boards.greenhouse.io/stripe/jobs/123?gh_jid=123&utm_source=x&trk=y"),
    )
  }

  @Test
  fun `interleaveResults mixes targets round-robin and deduplicates URLs`() {
    val nvidia1 = samplePosting("nv-1", "Nvidia", "https://nvidia.test/1")
    val nvidia2 = samplePosting("nv-2", "Nvidia", "https://nvidia.test/2")
    val target1 = samplePosting("tgt-1", "Target", "https://target.test/1")
    val dupNvidia1 = samplePosting("nv-1-dup", "Nvidia", "https://nvidia.test/1")

    val merged = HtmlTextUtils.interleaveResults(
      groups = listOf(listOf(nvidia1, nvidia2), listOf(target1, dupNvidia1)),
      limit = 3,
    )

    assertEquals(listOf("nv-1", "tgt-1", "nv-2"), merged.map { it.id })
  }

  @Test
  fun `PortalHealthEvaluator classifies HEALTHY, DEGRADED, BROKEN, and INCONCLUSIVE`() = runTest {
    val healthy = PortalHealthEvaluator.evaluate(
      descriptorWithSearch { query ->
        emptyOrSampleResponse(query, listOf(samplePosting("1", "Acme", "https://acme.test/1")))
      },
    )
    assertEquals("HEALTHY", healthy.status)

    val degraded = PortalHealthEvaluator.evaluate(
      descriptorWithSearch { query ->
        emptyOrSampleResponse(query, listOf(samplePosting("2", "", "https://acme.test/2")))
      },
    )
    assertEquals("DEGRADED", degraded.status)

    val broken = PortalHealthEvaluator.evaluate(
      descriptorWithSearch { query ->
        emptyOrSampleResponse(query, emptyList())
      },
    )
    assertEquals("BROKEN", broken.status)

    val inconclusive = PortalHealthEvaluator.evaluate(
      descriptorWithSearch {
        throw IOException("429 upstream blocked")
      },
    )
    assertEquals("INCONCLUSIVE", inconclusive.status)
  }

  private fun descriptorWithSearch(
    provider: PortalSearchProvider,
  ): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.WORKDAY,
      description = "Test descriptor",
      defaultTargets = listOf("nvidia"),
      searchProvider = provider,
    )

  private fun emptyOrSampleResponse(
    query: PortalSearchQuery,
    results: List<ScrapedPostingRecord>,
  ): PortalSearchResponseRecord =
    PortalSearchResponseRecord(
      meta = PortalSearchMetaRecord(
        skillId = SkillId.Search.WORKDAY,
        query = query.query,
        pagination = PaginationMetaRecord(page = 1, count = results.size, total = results.size),
      ),
      results = results,
    )

  private fun samplePosting(
    id: String,
    company: String,
    url: String,
  ): ScrapedPostingRecord =
    ScrapedPostingRecord(
      id = id,
      source = PostingSourceRecord(portal = "workday-search", channel = "WORKDAY"),
      company = PostingCompanyRecord(name = company),
      role = PostingRoleRecord(title = "Principal Android Engineer"),
      links = PostingLinksRecord(source = url, normalized = url, canonicalApply = url),
    )
}
