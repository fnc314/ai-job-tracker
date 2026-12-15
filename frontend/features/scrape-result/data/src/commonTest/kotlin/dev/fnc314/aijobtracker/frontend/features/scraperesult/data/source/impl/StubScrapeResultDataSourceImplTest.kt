package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.impl

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class StubScrapeResultDataSourceImplTest {
  @Test
  fun `given an existing posting when loading details then fixture profile links and fit are returned`() = runTest {
    val source = StubScrapeResultDataSourceImpl(FakeScrapeRepository())

    val detail = source.getPostingDetail("posting-android")

    assertNotNull(detail)
    assertEquals(91, detail.fitScore)
    assertEquals("Senior Android Engineer", detail.role)
    assertEquals("Recruiting team at Duolingo", detail.recruiters.single().label)
  }

  @Test
  fun `given a missing posting when loading details then no detail is returned`() = runTest {
    val source = StubScrapeResultDataSourceImpl(FakeScrapeRepository())

    assertNull(source.getPostingDetail("missing"))
  }

  @Test
  fun `given an existing posting when ranking then updated fixture details are returned`() = runTest {
    val source = StubScrapeResultDataSourceImpl(FakeScrapeRepository())

    val detail = source.rankPosting("posting-android")

    assertNotNull(detail)
    assertEquals("posting-android", detail.postingId)
  }

  private class FakeScrapeRepository : ScrapeRepository {
    private val posting = ScrapedPostingCard(
      postingId = "posting-android",
      role = "Senior Android Engineer",
      employer = "Duolingo",
      location = "Remote",
      fitScore = 91,
      source = "Greenhouse",
      isNew = true,
      url = "https://jobs.example.com/posting-android",
      description = "Build an Android product.",
    )

    override suspend fun getPortalOptions(): List<ScrapePortalOption> = emptyList()

    override suspend fun getSessions(): List<ScrapeSessionSummary> = listOf(
      ScrapeSessionSummary("fixture", "2026-12-02T10:00:00Z", false, 1, 1, 1, 0, 0),
    )

    override suspend fun getPostings(sessionId: String): List<ScrapedPostingCard> = listOf(posting)

    override suspend fun launch(
      config: ScrapeLaunchConfig,
      onProgress: (completedPortals: Int, totalPortals: Int) -> Unit,
    ): String = "fixture"

    override suspend fun archive(sessionId: String) = Unit

    override suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus) = Unit

    override suspend fun rankPosting(postingId: String): ScrapedPostingCard? = posting.takeIf {
      it.postingId ==
        postingId
    }
  }
}
