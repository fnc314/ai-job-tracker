package dev.fnc314.aijobtracker.frontend.features.scrape.data.source.impl

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StubScrapeDataSourceImplTest {
  @Test
  fun `given fixture sessions when loading them then imported and recent runs are present`() = runTest {
    val source = StubScrapeDataSourceImpl()

    val sessions = source.getSessions()

    assertEquals(2, sessions.size)
    assertEquals("fixture-current", sessions.first().sessionId)
    assertTrue(sessions.last().isImported)
    assertEquals(listOf(91, 76, 61, 48), source.getPostings("fixture-current").map { it.fitScore })
  }

  @Test
  fun `given launch options when launching and archiving then session appears and is removed`() = runTest {
    val source = StubScrapeDataSourceImpl()

    val sessionId = source.launch(ScrapeLaunchConfig(listOf("Android"), listOf("Greenhouse"), true))

    assertEquals(sessionId, source.getSessions().first().sessionId)
    assertEquals(1, source.getSessions().first().portalCount)
    source.archive(sessionId)
    assertFalse(source.getSessions().any { it.sessionId == sessionId })
  }

  @Test
  fun `given a posting when status changes then it is marked read with the requested status`() = runTest {
    val source = StubScrapeDataSourceImpl()

    source.updatePostingStatus("posting-android", ScrapedPostingStatus.ToApply)

    val posting = source.getPostings("fixture-current").first()
    assertEquals(ScrapedPostingStatus.ToApply, posting.status)
    assertFalse(posting.isNew)
  }
}
