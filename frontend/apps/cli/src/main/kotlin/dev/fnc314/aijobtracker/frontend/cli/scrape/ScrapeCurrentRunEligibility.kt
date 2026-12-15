package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.records.conventions.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.StatusNormalizer
import java.time.LocalDate
import java.time.ZoneOffset

internal object ScrapeCurrentRunEligibility {
  private const val OPEN_AVAILABILITY_STATUS = "OPEN"
  private const val ISO_DATE_LENGTH = 10
  private val CLOSED_AVAILABILITY_STATUSES = setOf("CLOSED")
  private val EXPIRED_AVAILABILITY_STATUSES = setOf("EXPIRED")

  private data class DedupContext(
    val historyUrls: Set<String>,
    val historyKeys: Set<String>,
    val trackedApplications: List<PostingSimilarity.Candidate>,
    val runUrls: MutableSet<String> = mutableSetOf(),
    val runKeys: MutableSet<String> = mutableSetOf(),
  )

  private sealed interface Classification {
    data class Eligible(val posting: ScrapeEligiblePosting) : Classification
    data object Duplicate : Classification
    data object Closed : Classification
    data object Expired : Classification
  }

  fun filterEligibleCurrentRun(
    postings: List<ScrapedPostingRecord>,
    history: ScrapeEligibilityHistory,
    today: LocalDate = LocalDate.now(ZoneOffset.UTC),
  ): ScrapeEligibilityResult {
    val context = createDedupContext(history)
    val classifications = postings.map { posting -> classifyPosting(posting, context, today) }
    val eligible = classifications.filterIsInstance<Classification.Eligible>().map { it.posting }
    val verified = eligible.filter { it.availability == ScrapeAvailability.OPEN }
    val unverified = eligible.filter { it.availability == ScrapeAvailability.UNVERIFIED }
    return ScrapeEligibilityResult(
      eligible = verified + unverified,
      excludedDuplicates = classifications.count { it == Classification.Duplicate },
      excludedClosed = classifications.count { it == Classification.Closed },
      excludedExpired = classifications.count { it == Classification.Expired },
    )
  }

  private fun createDedupContext(history: ScrapeEligibilityHistory): DedupContext {
    val historyUrls = (
      history.firestorePostings.map { it.url.ifBlank { it.normalizedUrl } } +
        history.seenEntries.map { it.url.ifBlank { it.key } }
      )
      .map(ScrapeReviewMerger::normalizeUrl)
      .filter(String::isNotBlank)
      .toSet()
    val historyKeys = (
      history.firestorePostings.map { ScrapeReviewMerger.dedupKey(it.company, it.title) } +
        history.seenEntries.map { ScrapeReviewMerger.dedupKey(it.company, it.title) }
      )
      .filter(String::isNotBlank)
      .toSet()
    val trackedApplications = history.applications.map { application ->
      PostingSimilarity.Candidate(
        id = application.id,
        companyId = application.companyId.ifBlank { DocumentIdGenerator.slug(application.company) },
        role = application.role,
        jobUrl = application.jobUrl,
        status = StatusNormalizer.normalizeStatus(application.status),
      )
    }
    return DedupContext(historyUrls, historyKeys, trackedApplications)
  }

  private fun classifyPosting(
    posting: ScrapedPostingRecord,
    context: DedupContext,
    today: LocalDate,
  ): Classification {
    if (isDuplicate(posting, context)) return Classification.Duplicate
    val availabilityStatus = posting.availability?.status?.trim()?.uppercase().orEmpty()
    if (availabilityStatus in CLOSED_AVAILABILITY_STATUSES) return Classification.Closed
    val deadline = parseDeadline(posting.dates.deadline)
    if (availabilityStatus in EXPIRED_AVAILABILITY_STATUSES || deadline?.isBefore(today) == true) {
      return Classification.Expired
    }
    val availability = if (availabilityStatus == OPEN_AVAILABILITY_STATUS) {
      ScrapeAvailability.OPEN
    } else {
      ScrapeAvailability.UNVERIFIED
    }
    return Classification.Eligible(
      ScrapeEligiblePosting(
        posting = posting,
        availability = availability,
        availabilityEvidence = availabilityEvidence(posting, availability, deadline),
      ),
    )
  }

  private fun isDuplicate(posting: ScrapedPostingRecord, context: DedupContext): Boolean {
    val url = ScrapeReviewMerger.normalizeUrl(
      posting.links.canonicalApply.ifBlank { posting.links.normalized.ifBlank { posting.links.source } },
    )
    val key = ScrapeReviewMerger.dedupKey(posting.company.name, posting.role.title)
    val duplicateUrl = url.isNotBlank() && (url in context.historyUrls || !context.runUrls.add(url))
    val duplicateKey = key.isNotBlank() && (key in context.historyKeys || !context.runKeys.add(key))
    val trackedApplication = PostingSimilarity.findSimilar(
      company = posting.company.name,
      role = posting.role.title,
      url = url.takeIf(String::isNotBlank),
      existing = context.trackedApplications,
    ).isNotEmpty()
    return duplicateUrl || duplicateKey || trackedApplication
  }

  private fun parseDeadline(raw: String): LocalDate? = raw.trim().take(ISO_DATE_LENGTH)
    .let { deadline -> runCatching { LocalDate.parse(deadline) }.getOrNull() }

  private fun availabilityEvidence(
    posting: ScrapedPostingRecord,
    availability: ScrapeAvailability,
    deadline: LocalDate?,
  ): String {
    posting.availability?.evidence?.takeIf(String::isNotBlank)?.let { return it }
    return when (availability) {
      ScrapeAvailability.OPEN -> if (deadline != null) {
        "Portal explicitly reported the posting as open with application deadline $deadline."
      } else {
        "Portal explicitly reported the posting as open."
      }

      ScrapeAvailability.UNVERIFIED -> if (deadline != null) {
        "Portal returned application deadline $deadline but did not confirm active status."
      } else {
        "No current availability signal or application deadline was returned."
      }
    }
  }
}
