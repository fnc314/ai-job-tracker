package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.impl

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.ScrapeResultDataSource
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingLink

/** Fallback [ScrapeResultDataSource] deriving posting details from [ScrapeRepository] cards. */
internal class StubScrapeResultDataSourceImpl(private val scrapeRepository: ScrapeRepository) :
  ScrapeResultDataSource {
  override suspend fun getPostingDetail(postingId: String): ScrapePostingDetail? {
    val sessions = scrapeRepository.getSessions()
    for (session in sessions) {
      val posting = scrapeRepository.getPostings(session.sessionId).firstOrNull { it.postingId == postingId }
      if (posting != null) {
        return posting.toDetail()
      }
    }
    return null
  }

  override suspend fun rankPosting(postingId: String): ScrapePostingDetail? =
    scrapeRepository.rankPosting(postingId)?.toDetail()

  override suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus) {
    scrapeRepository.updatePostingStatus(postingId, status)
  }

  private fun dev.fnc314.aijobtracker.frontend.features.scrape.domain.model
    .ScrapedPostingCard.toDetail(): ScrapePostingDetail {
    val organization = employer.replace(" ", "%20")
    return ScrapePostingDetail(
      postingId = postingId,
      role = role,
      employer = employer,
      location = location,
      fitScore = fitScore,
      source = source,
      url = url,
      recruiters = listOf(
        ScrapePostingLink(
          "Recruiting team at $employer",
          "https://www.linkedin.com/search/results/people/?keywords=$organization%20recruiter",
        ),
      ),
      teamPeers = listOf(
        ScrapePostingLink(
          "Mobile engineering team at $employer",
          "https://www.linkedin.com/search/results/people/?keywords=$organization%20mobile%20engineer",
        ),
      ),
      fitAssessment = "Strong alignment with the role's Kotlin, Android, and product engineering requirements.",
      matchingSkills = listOf("Kotlin", "Android", "Jetpack Compose", "Coroutines"),
      description = description,
    )
  }
}
