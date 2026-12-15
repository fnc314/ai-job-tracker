package dev.fnc314.aijobtracker.frontend.features.scrape.data.source

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus

internal interface ScrapeDataSource {
  suspend fun getPortalOptions(): List<ScrapePortalOption>
  suspend fun getSessions(): List<ScrapeSessionSummary>
  suspend fun getPostings(sessionId: String): List<ScrapedPostingCard>
  suspend fun launch(
    config: ScrapeLaunchConfig,
    onProgress: (completedPortals: Int, totalPortals: Int) -> Unit = { _, _ -> },
  ): String
  suspend fun archive(sessionId: String)
  suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus)
  suspend fun rankPosting(postingId: String): ScrapedPostingCard?
}
