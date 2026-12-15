package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import dev.fnc314.aijobtracker.backend.scraping.ScrapeOrchestrator
import dev.fnc314.aijobtracker.backend.scraping.ScrapeRequest
import dev.fnc314.aijobtracker.backend.service.KnownScrapeDedupState
import dev.fnc314.aijobtracker.backend.service.ScoringConfigRepository
import dev.fnc314.aijobtracker.backend.service.ScrapeCacheRepository
import dev.fnc314.aijobtracker.records.parser.SkillId
import kotlinx.coroutines.CancellationException

/** Executes a synchronous scrape and assembles the canonical route response. */
internal suspend fun executeSynchronousScrape(
  request: ScrapeRunRequest,
  resolvedPortals: Set<SkillId.Search>?,
  orchestrator: ScrapeOrchestrator,
  cacheRepository: ScrapeCacheRepository,
  scoringConfigRepository: ScoringConfigRepository,
): ScrapeRunResponse {
  val terms = request.terms.ifEmpty {
    listOfNotNull(request.query.takeIf { it.isNotBlank() })
  }
  val dedupState = loadKnownDedupState(cacheRepository)
  val weights = loadScoringWeights(scoringConfigRepository)

  val result = orchestrator.execute(
    ScrapeRequest(
      terms = terms,
      location = request.location,
      portals = resolvedPortals,
      includeRemote = request.includeRemote,
      targets = request.targets,
      limit = request.limit,
      weights = weights,
      existingUrls = dedupState.existingUrls,
      existingDedupKeys = dedupState.existingDedupKeys,
      existingApplications = dedupState.existingApplications,
    ),
  )

  if (request.saveSeen) {
    cacheRepository.saveSession(result.session)
    cacheRepository.upsertPostings(result.session.sessionId, result.postings)
  }

  return ScrapeRunResponse(
    session = result.session,
    postings = result.postings,
    newPostingsCount = result.newPostings.size,
    duplicateCount = result.duplicatePostings.size,
  )
}

private suspend fun loadKnownDedupState(cacheRepository: ScrapeCacheRepository): KnownScrapeDedupState = try {
  cacheRepository.loadKnownDedupState()
} catch (cancelled: CancellationException) {
  throw cancelled
} catch (_: Exception) {
  KnownScrapeDedupState()
}

private suspend fun loadScoringWeights(scoringConfigRepository: ScoringConfigRepository): ScoringWeights = try {
  scoringConfigRepository.getScoringConfig().weights
} catch (cancelled: CancellationException) {
  throw cancelled
} catch (_: Exception) {
  ScoringWeights.DEFAULT
}
