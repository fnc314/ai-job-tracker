package dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.di

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.repository.ScrapeResultRepository
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.GetScrapePostingDetailUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.RankScrapePostingUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.UpdateScrapePostingStatusUseCase
import org.koin.core.module.Module
import org.koin.dsl.module

/** Dependency bindings for the scrape-result domain use cases. */
public val scrapeResultDomainModule: Module = module {
  factory<GetScrapePostingDetailUseCase> {
    GetScrapePostingDetailUseCase { postingId -> get<ScrapeResultRepository>().getPostingDetail(postingId) }
  }
  factory<RankScrapePostingUseCase> {
    RankScrapePostingUseCase { postingId -> get<ScrapeResultRepository>().rankPosting(postingId) }
  }
  factory<UpdateScrapePostingStatusUseCase> {
    UpdateScrapePostingStatusUseCase { postingId, status: ScrapedPostingStatus ->
      get<ScrapeResultRepository>().updatePostingStatus(postingId, status)
    }
  }
}
