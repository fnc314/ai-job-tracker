package dev.fnc314.aijobtracker.frontend.features.scrape.domain.di

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.ArchiveScrapeSessionUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetScrapePortalOptionsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetScrapeSessionsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetSessionPostingsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.LaunchScrapeUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.RankPostingUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.UpdatePostingStatusUseCase
import org.koin.core.module.Module
import org.koin.dsl.module

/** Dependency bindings for the scrape domain use cases. */
public val scrapeDomainModule: Module = module {
  factory<GetScrapePortalOptionsUseCase> {
    GetScrapePortalOptionsUseCase { get<ScrapeRepository>().getPortalOptions() }
  }
  factory<GetScrapeSessionsUseCase> { GetScrapeSessionsUseCase { get<ScrapeRepository>().getSessions() } }
  factory<GetSessionPostingsUseCase> {
    GetSessionPostingsUseCase { sessionId ->
      get<ScrapeRepository>().getPostings(
        sessionId,
      )
    }
  }
  factory<LaunchScrapeUseCase> {
    LaunchScrapeUseCase { config: ScrapeLaunchConfig ->
      get<ScrapeRepository>().launch(
        config,
      )
    }
  }
  factory<ArchiveScrapeSessionUseCase> {
    ArchiveScrapeSessionUseCase { sessionId ->
      get<ScrapeRepository>().archive(
        sessionId,
      )
    }
  }
  factory<UpdatePostingStatusUseCase> {
    UpdatePostingStatusUseCase { postingId, status ->
      get<ScrapeRepository>().updatePostingStatus(
        postingId,
        status,
      )
    }
  }
  factory<RankPostingUseCase> { RankPostingUseCase { postingId -> get<ScrapeRepository>().rankPosting(postingId) } }
}
