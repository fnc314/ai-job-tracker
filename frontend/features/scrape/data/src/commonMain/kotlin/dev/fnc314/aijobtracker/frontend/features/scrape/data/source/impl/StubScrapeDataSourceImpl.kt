package dev.fnc314.aijobtracker.frontend.features.scrape.data.source.impl

import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.ScrapeDataSource
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus

private const val HIGH_FIT_FIXTURE_SCORE = 91
private const val GOOD_FIT_FIXTURE_SCORE = 76
private const val FAIR_FIT_FIXTURE_SCORE = 61
private const val LOW_FIT_FIXTURE_SCORE = 48
private const val IMPORTED_FIT_FIXTURE_SCORE = 88

/** In-memory fixture [ScrapeDataSource] used for previews, offline fallback, and testing. */
internal class StubScrapeDataSourceImpl : ScrapeDataSource {
  override suspend fun getPortalOptions(): List<ScrapePortalOption> = listOf(
    ScrapePortalOption("greenhouse-search", "Greenhouse"),
    ScrapePortalOption("lever-search", "Lever"),
    ScrapePortalOption("ashby-search", "Ashby"),
  )
  private val sessions = mutableListOf(
    ScrapeSessionSummary(
      sessionId = "fixture-current",
      createdAtIso = "2026-12-02T14:15:00Z",
      isImported = false,
      portalCount = 8,
      discoveredCount = 248,
      highFitCount = 12,
      mediumFitCount = 44,
      lowFitCount = 192,
    ),
    ScrapeSessionSummary(
      sessionId = "fixture-imported",
      createdAtIso = "2026-11-28T09:30:00Z",
      isImported = true,
      portalCount = 5,
      discoveredCount = 93,
      highFitCount = 7,
      mediumFitCount = 29,
      lowFitCount = 57,
    ),
  )
  private val postingsBySession = mutableMapOf(
    "fixture-current" to mutableListOf(
      posting(
        "posting-android",
        "Senior Android Engineer",
        "Duolingo",
        "Pittsburgh, PA · Hybrid",
        HIGH_FIT_FIXTURE_SCORE,
        "Greenhouse",
      ),
      posting(
        "posting-platform",
        "Staff Mobile Platform Engineer",
        "Stripe",
        "Remote · United States",
        GOOD_FIT_FIXTURE_SCORE,
        "Lever",
      ),
      posting(
        "posting-product",
        "Product Engineer, Mobile",
        "Duolingo",
        "New York, NY · Hybrid",
        FAIR_FIT_FIXTURE_SCORE,
        "Ashby",
      ),
      posting(
        "posting-infra",
        "Mobile Infrastructure Lead",
        "Monzo",
        "Remote · Europe",
        LOW_FIT_FIXTURE_SCORE,
        "Workable",
      ),
    ),
    "fixture-imported" to mutableListOf(
      posting(
        "posting-fintech",
        "Principal Android Architect",
        "Block",
        "Remote · United States",
        IMPORTED_FIT_FIXTURE_SCORE,
        "Greenhouse",
      ),
    ),
  )
  private var launchCounter: Int = 0

  override suspend fun getSessions(): List<ScrapeSessionSummary> = sessions.toList()

  override suspend fun getPostings(sessionId: String): List<ScrapedPostingCard> =
    postingsBySession[sessionId]?.toList().orEmpty()

  override suspend fun launch(
    config: ScrapeLaunchConfig,
    onProgress: (completedPortals: Int, totalPortals: Int) -> Unit,
  ): String {
    onProgress(config.selectedPortals.size, config.selectedPortals.size)
    launchCounter += 1
    val sessionId = "fixture-new-$launchCounter"
    sessions.add(
      0,
      ScrapeSessionSummary(
        sessionId = sessionId,
        createdAtIso = "2026-12-02T18:35:00Z",
        isImported = false,
        portalCount = config.selectedPortals.size,
        discoveredCount = 0,
        highFitCount = 0,
        mediumFitCount = 0,
        lowFitCount = 0,
      ),
    )
    postingsBySession[sessionId] = mutableListOf()
    return sessionId
  }

  override suspend fun archive(sessionId: String) {
    sessions.removeAll { it.sessionId == sessionId }
    postingsBySession.remove(sessionId)
  }

  override suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus) {
    updatePosting(postingId) { it.copy(status = status, isNew = false) }
  }

  override suspend fun rankPosting(postingId: String): ScrapedPostingCard? {
    var ranked: ScrapedPostingCard? = null
    updatePosting(postingId) { it.copy(status = ScrapedPostingStatus.Ranked).also { ranked = it } }
    return ranked
  }

  private fun updatePosting(postingId: String, transform: (ScrapedPostingCard) -> ScrapedPostingCard) {
    postingsBySession.values.forEach { postings ->
      val index = postings.indexOfFirst { it.postingId == postingId }
      if (index >= 0) {
        postings[index] = transform(postings[index])
      }
    }
  }

  private fun posting(
    id: String,
    role: String,
    employer: String,
    location: String,
    fit: Int,
    source: String,
  ): ScrapedPostingCard = ScrapedPostingCard(
    postingId = id,
    role = role,
    employer = employer,
    location = location,
    fitScore = fit,
    source = source,
    isNew = true,
    url = "https://jobs.example.com/$id",
    description = "Build thoughtful products with a collaborative team using Kotlin and modern mobile tooling.",
  )
}
