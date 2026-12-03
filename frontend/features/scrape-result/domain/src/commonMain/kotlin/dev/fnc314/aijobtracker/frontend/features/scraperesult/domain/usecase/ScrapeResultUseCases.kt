package dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail

/** Loads complete posting information for the investigation screen. */
public fun interface GetScrapePostingDetailUseCase {
  /** @param postingId Stable posting identifier. @return Details, or null when unavailable. */
  public suspend operator fun invoke(postingId: String): ScrapePostingDetail?
}

/** Requests a fixture-backed AI fit assessment update. */
public fun interface RankScrapePostingUseCase {
  /** @param postingId Stable posting identifier. @return Updated details, or null when unavailable. */
  public suspend operator fun invoke(postingId: String): ScrapePostingDetail?
}

/** Updates the status of a posting from its investigation screen. */
public fun interface UpdateScrapePostingStatusUseCase {
  /** @param postingId Stable posting identifier. @param status New triage state. */
  public suspend operator fun invoke(postingId: String, status: ScrapedPostingStatus)
}
