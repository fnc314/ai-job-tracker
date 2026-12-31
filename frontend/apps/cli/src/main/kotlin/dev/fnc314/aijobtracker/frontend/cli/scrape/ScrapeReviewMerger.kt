package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import dev.fnc314.aijobtracker.records.conventions.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.StatusNormalizer
import kotlinx.serialization.Serializable
import java.net.URI
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * Raw scraped posting document loaded from remote Firestore storage.
 */
internal data class RawFirestorePosting(
  /** Firestore document identifier. */
  internal val docId: String,
  /** Employer company name. */
  internal val company: String,
  /** Job posting title. */
  internal val title: String,
  /** Job posting location text. */
  internal val location: String,
  /** Source portal slug. */
  internal val portal: String,
  /** Original posting URL. */
  internal val url: String,
  /** Normalized deduplication URL. */
  internal val normalizedUrl: String,
  /** Stored triage status token. */
  internal val fitStatus: String,
  /** Optional closure or rejection rationale. */
  internal val rejectionReason: String,
  /** Linked tracker application identifier, if applied. */
  internal val appliedToId: String,
  /** Quick fit band label. */
  internal val fitBand: String,
  /** Numeric fit rating score, if evaluated. */
  internal val fitRating: Int?,
  /** Short fit evaluation verdict. */
  internal val verdict: String,
  /** ISO-8601 timestamp when first scraped. */
  internal val firstScrapedAt: String,
  /** ISO-8601 timestamp when most recently scraped. */
  internal val lastScrapedAt: String,
  /** Total number of times the posting was observed. */
  internal val scrapeCount: Int,
  /** Reported posting publication date. */
  internal val postingDate: String,
  /** Reported application deadline date. */
  internal val applicationDeadline: String,
)

/**
 * Raw posting entry read from the local `seen_jobs.json` cache.
 */
internal data class RawSeenJobEntry(
  /** Map key used in `seen_jobs.json`. */
  internal val key: String,
  /** Employer company name. */
  internal val company: String,
  /** Job posting title. */
  internal val title: String,
  /** Job posting location text. */
  internal val location: String,
  /** Source portal slug. */
  internal val portal: String,
  /** Original posting URL. */
  internal val url: String,
  /** Date or timestamp when the posting was first seen. */
  internal val firstSeen: String,
  /** Recorded fit band label. */
  internal val fit: String,
  /** Local triage status token. */
  internal val status: String,
  /** Recorded numeric rank score, if present. */
  internal val rankScore: Int?,
  /** Recorded rank verdict summary. */
  internal val rankVerdict: String,
  /** Optional closure or dismissal rationale. */
  internal val rejectionReason: String,
  /** Linked tracker application identifier, if applied. */
  internal val appliedToId: String,
)

/**
 * Lightweight tracker application summary used for cross-checking scraped postings.
 */
internal data class RawTrackerApplication(
  /** Canonical application slug identifier. */
  internal val id: String,
  /** Employer company display name. */
  internal val company: String,
  /** Canonical company slug identifier. */
  internal val companyId: String,
  /** Applied role title. */
  internal val role: String,
  /** Current application funnel status. */
  internal val status: String,
  /** Application or last activity date (`YYYY-MM-DD`). */
  internal val date: String,
  /** Associated job posting URL, if recorded. */
  internal val jobUrl: String?,
)

/**
 * Aggregated historical scrape postings, seen entries, and tracked applications used for deduplication.
 */
internal data class ScrapeEligibilityHistory(
  /** Historical postings fetched from Firestore. */
  internal val firestorePostings: List<RawFirestorePosting> = emptyList(),
  /** Historical entries loaded from local `seen_jobs.json`. */
  internal val seenEntries: List<RawSeenJobEntry> = emptyList(),
  /** Existing tracked applications from Firestore. */
  internal val applications: List<RawTrackerApplication> = emptyList(),
  /** Non-fatal warnings encountered while loading history sources. */
  internal val warnings: List<String> = emptyList(),
)

/**
 * Availability classification for an eligible scraped posting.
 */
@Serializable
internal enum class ScrapeAvailability {
  /** Portal explicitly confirmed the posting is open. */
  OPEN,

  /** Portal did not confirm active open status, and no closed/expired signal was present. */
  UNVERIFIED,
}

/**
 * Current-run scraped posting that passed eligibility filtering, paired with availability metadata.
 */
@Serializable
internal data class ScrapeEligiblePosting(
  /** Underlying scraped posting record. */
  internal val posting: ScrapedPostingRecord,
  /** Resolved availability classification. */
  internal val availability: ScrapeAvailability,
  /** Human-readable rationale describing the availability classification. */
  internal val availabilityEvidence: String,
)

/**
 * Result of filtering current-run postings for eligibility and counting excluded items.
 */
@Serializable
internal data class ScrapeEligibilityResult(
  /** Postings eligible for display and enrichment. */
  internal val eligible: List<ScrapeEligiblePosting>,
  /** Count of postings excluded as duplicates of history, current run, or tracked applications. */
  internal val excludedDuplicates: Int,
  /** Count of postings excluded because the portal reported them closed. */
  internal val excludedClosed: Int,
  /** Count of postings excluded because they expired or passed their deadline. */
  internal val excludedExpired: Int,
)

/**
 * Pure URL normalization, deduplication, merging, and application cross-checking helpers
 * for the unified `/scrape` review snapshot.
 */
public object ScrapeReviewMerger {
  private const val MAX_SAME_COMPANY_APPS: Int = 5
  private const val SYNTHETIC_ID_PREFIX: String = "seen:"
  private const val HASH_HEX_LENGTH: Int = 16
  private const val ISO_DATE_LENGTH: Int = 10
  private const val ISO_YEAR_DASH_INDEX: Int = 4
  private const val ISO_MONTH_DASH_INDEX: Int = 7
  private const val DEFAULT_HTTP_PORT: Int = 80
  private const val DEFAULT_HTTPS_PORT: Int = 443
  private const val MANUAL_REOPEN_MARKER: String = "manual:reopen"

  private val trackingQueryKeys: Set<String> = setOf(
    "utm_source",
    "utm_medium",
    "utm_campaign",
    "utm_term",
    "utm_content",
    "gh_src",
    "t",
    "ref",
    "refid",
    "trk",
    "trackingid",
    "fbclid",
    "gclid",
    "geoid",
    "src",
  )

  private val preAppliedStatuses: Set<String> = setOf(
    StatusNormalizer.UNSPECIFIED_STATUS,
    "RANKED",
    "PULLED",
  )

  /**
   * Normalizes a job posting URL for deduplication while retaining job-identifying query parameters
   * such as `gh_jid` or `id` and hash-router paths (`#/...`).
   *
   * @param raw Raw posting URL.
   * @return Canonical lowercase normalized URL, or empty string when blank.
   */
  public fun normalizeUrl(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) {
      return ""
    }
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed.lowercase(Locale.ROOT).trimEnd('/')
    val scheme = (uri.scheme ?: "https").lowercase(Locale.ROOT)
    val host = (uri.host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
    if (host.isEmpty()) {
      return trimmed.lowercase(Locale.ROOT).trimEnd('/')
    }
    val portPart = if (uri.port > 0 && uri.port != DEFAULT_HTTP_PORT && uri.port != DEFAULT_HTTPS_PORT) {
      ":${uri.port}"
    } else {
      ""
    }
    val path = (uri.rawPath ?: "").trimEnd('/')
    val filteredQuery = filterQueryParams(uri.rawQuery)
    val hashRoute = uri.rawFragment?.takeIf { it.startsWith("/") }?.let { "#$it" }.orEmpty()
    val queryPart = if (filteredQuery.isEmpty()) {
      ""
    } else {
      "?$filteredQuery"
    }
    return "$scheme://$host$portPart$path$queryPart$hashRoute"
  }

  /** Delegates current-run posting eligibility filtering against [history] as of [today]. */
  internal fun filterEligibleCurrentRun(
    postings: List<ScrapedPostingRecord>,
    history: ScrapeEligibilityHistory,
    today: LocalDate = LocalDate.now(ZoneOffset.UTC),
  ): ScrapeEligibilityResult = ScrapeCurrentRunEligibility.filterEligibleCurrentRun(postings, history, today)

  /**
   * Computes a deterministic synthetic identifier for a `seen_jobs.json` posting not yet stored in Firestore.
   *
   * @param normalizedUrl Canonical normalized URL or fallback key.
   * @return Deterministic `seen:<hex>` identifier.
   */
  public fun syntheticSeenId(normalizedUrl: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(normalizedUrl.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString(separator = "") { "%02x".format(it) }.take(HASH_HEX_LENGTH)
    return "$SYNTHETIC_ID_PREFIX$hex"
  }

  /**
   * Normalizes an ISO timestamp or date string into a `YYYY-MM-DD` calendar date.
   *
   * @param value Raw timestamp or date string.
   * @return Leading `YYYY-MM-DD` portion when present, or empty string.
   */
  public fun extractDatePrefix(value: String?): String {
    val trimmed = value?.trim().orEmpty()
    val hasIsoDashes = trimmed.length >= ISO_DATE_LENGTH &&
      trimmed[ISO_YEAR_DASH_INDEX] == '-' &&
      trimmed[ISO_MONTH_DASH_INDEX] == '-'
    return if (hasIsoDashes) {
      trimmed.substring(0, ISO_DATE_LENGTH)
    } else {
      ""
    }
  }

  private val appliedStatusTokens: Set<String> = setOf(
    ScrapedPostingStatus.SCRAPED_POSTING_STATUS_APPLIED.name,
    "APPLIED",
  )

  private val closedStatusTokens: Set<String> = setOf(
    ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REJECTED.name,
    "REJECTED",
    "CLOSED",
  )

  private val closedSeenTokens: Set<String> = setOf("expired", "closed", "pulled")

  private val ignoredStatusTokens: Set<String> = setOf(
    ScrapedPostingStatus.SCRAPED_POSTING_STATUS_IGNORED.name,
    "IGNORED",
  )

  private val reviewedStatusTokens: Set<String> = setOf(
    ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REVIEWED.name,
    "REVIEWED",
  )

  private val reviewedSeenTokens: Set<String> = setOf("ranked", "evaluated")

  /**
   * Maps raw Firestore `fitStatus`, `rejectionReason`, and optional `seen_jobs.json` status
   * into one of the five canonical review statuses (`NEW`, `REVIEWED`, `APPLIED`, `CLOSED`, `IGNORED`).
   *
   * @param rawFitStatus Firestore `fitStatus` string.
   * @param rejectionReason Optional rejection/closure note.
   * @param seenStatus Optional `seen_jobs.json` status string.
   * @return Canonical display status.
   */
  public fun resolveCanonicalStatus(
    rawFitStatus: String,
    rejectionReason: String = "",
    seenStatus: String = "",
  ): String {
    val normalizedFs = rawFitStatus.trim().uppercase(Locale.ROOT)
    val normalizedSeen = seenStatus.trim().lowercase(Locale.ROOT)
    val lowerReason = rejectionReason.trim().lowercase(Locale.ROOT)

    return when {
      normalizedFs in appliedStatusTokens || normalizedSeen == "applied" -> {
        ScrapeReviewPosting.STATUS_APPLIED
      }

      normalizedFs in closedStatusTokens || normalizedSeen in closedSeenTokens -> {
        ScrapeReviewPosting.STATUS_CLOSED
      }

      normalizedFs in ignoredStatusTokens -> {
        if (isClosedReason(lowerReason)) {
          ScrapeReviewPosting.STATUS_CLOSED
        } else {
          ScrapeReviewPosting.STATUS_IGNORED
        }
      }

      normalizedSeen == "skipped" -> {
        ScrapeReviewPosting.STATUS_IGNORED
      }

      normalizedFs in reviewedStatusTokens || normalizedSeen in reviewedSeenTokens -> {
        ScrapeReviewPosting.STATUS_REVIEWED
      }

      else -> {
        ScrapeReviewPosting.STATUS_NEW
      }
    }
  }

  /**
   * Merges [firestorePostings] and [seenEntries], cross-checks against [applications], and returns a snapshot.
   */
  internal fun merge(
    firestorePostings: List<RawFirestorePosting>,
    seenEntries: List<RawSeenJobEntry>,
    applications: List<RawTrackerApplication>,
    generatedAt: Instant = Instant.now(),
  ): ScrapeReviewSnapshot {
    val byKey = linkedMapOf<String, MutableMergedPosting>()

    for (fs in firestorePostings) {
      val normUrl = normalizeUrl(fs.url.ifBlank { fs.normalizedUrl })
      val key = normUrl.ifBlank { dedupKey(fs.company, fs.title).ifBlank { fs.docId } }
      byKey[key] = MutableMergedPosting.fromFirestore(fs, normUrl)
    }

    for (seen in seenEntries) {
      val normUrl = normalizeUrl(seen.url.ifBlank { seen.key })
      val key = normUrl.ifBlank { dedupKey(seen.company, seen.title).ifBlank { seen.key } }
      val existing = byKey[key]
      if (existing != null) {
        existing.mergeSeen(seen)
      } else {
        byKey[key] = MutableMergedPosting.fromSeen(seen, normUrl)
      }
    }

    val candidates = applications.map { app ->
      PostingSimilarity.Candidate(
        id = app.id,
        companyId = app.companyId.ifBlank { DocumentIdGenerator.slug(app.company) },
        role = app.role,
        jobUrl = app.jobUrl,
        status = StatusNormalizer.normalizeStatus(app.status),
      )
    }
    val appsById = applications.associateBy { it.id }
    val appsByCompanySlug = applications.groupBy { app ->
      app.companyId.ifBlank { DocumentIdGenerator.slug(app.company) }
    }
    val appsByNormalizedUrl = applications
      .mapNotNull { app -> normalizeUrl(app.jobUrl).takeIf { it.isNotBlank() }?.let { it to app } }
      .toMap()

    val postings = byKey.values
      .map { merged ->
        buildFinalPosting(merged, candidates, appsById, appsByCompanySlug, appsByNormalizedUrl)
      }
      .sortedWith(
        compareByDescending<ScrapeReviewPosting> { it.lastScrapedAt.ifBlank { it.firstScrapedAt } }
          .thenByDescending { it.fitRating ?: -1 }
          .thenBy { it.company.lowercase(Locale.ROOT) }
          .thenBy { it.title.lowercase(Locale.ROOT) },
      )

    return buildSnapshot(postings, applications.size, generatedAt)
  }

  /** Recomputes snapshot summary metadata for an updated list of [postings]. */
  internal fun rebuildMeta(
    postings: List<ScrapeReviewPosting>,
    applicationsCheckedCount: Int,
    generatedAt: Instant = Instant.now(),
  ): ScrapeReviewSnapshot = buildSnapshot(postings, applicationsCheckedCount, generatedAt)

  private fun buildSnapshot(
    postings: List<ScrapeReviewPosting>,
    applicationsCheckedCount: Int,
    generatedAt: Instant,
  ): ScrapeReviewSnapshot {
    val active = postings.count {
      it.status == ScrapeReviewPosting.STATUS_NEW || it.status == ScrapeReviewPosting.STATUS_REVIEWED
    }
    val applied = postings.count { it.status == ScrapeReviewPosting.STATUS_APPLIED }
    val closed = postings.count { it.status == ScrapeReviewPosting.STATUS_CLOSED }
    val ignored = postings.count { it.status == ScrapeReviewPosting.STATUS_IGNORED }
    val autoMatched = postings.count { it.autoMatchedApplication }
    val timestamps = postings.mapNotNull { it.lastScrapedAt.ifBlank { it.firstScrapedAt }.takeIf(String::isNotBlank) }
    val portals = postings.mapNotNull { it.portal.takeIf(String::isNotBlank) }.distinct().sorted()
    val dates = postings.mapNotNull { it.scrapedDate.takeIf(String::isNotBlank) }.distinct().sortedDescending()

    return ScrapeReviewSnapshot(
      meta = ScrapeReviewMeta(
        generatedAt = generatedAt.toString(),
        totalCount = postings.size,
        activeCount = active,
        appliedCount = applied,
        closedCount = closed,
        ignoredCount = ignored,
        autoMatchedCount = autoMatched,
        newestScrapeAt = timestamps.maxOrNull().orEmpty(),
        oldestScrapeAt = timestamps.minOrNull().orEmpty(),
        applicationsCheckedCount = applicationsCheckedCount,
        portals = portals,
        scrapedDates = dates,
      ),
      postings = postings,
    )
  }

  /** Resolved review status and application link details after cross-checking matches. */
  private data class ResolvedMatchState(
    /** Resolved canonical review status after application cross-checking. */
    internal val status: String,
    /** Linked tracker application identifier, if matched or explicitly recorded. */
    internal val appliedToId: String,
    /** Effective closure or rejection reason for display. */
    internal val rejectionReason: String,
    /** Whether status was updated automatically via application matching. */
    internal val autoMatched: Boolean,
  )

  private fun resolveMatchState(
    merged: MutableMergedPosting,
    matchedApp: ScrapeReviewMatchedApp?,
  ): ResolvedMatchState {
    var status = resolveCanonicalStatus(merged.rawFitStatus, merged.rejectionReason, merged.seenStatus)
    var appliedToId = merged.appliedToId
    var rejectionReason = merged.rejectionReason
    var autoMatched = false
    val manuallyReopened = merged.rejectionReason.equals(MANUAL_REOPEN_MARKER, ignoreCase = true)

    if (matchedApp != null && !manuallyReopened) {
      val appStatus = StatusNormalizer.normalizeStatus(matchedApp.status)
      val isActionable = status == ScrapeReviewPosting.STATUS_NEW || status == ScrapeReviewPosting.STATUS_REVIEWED
      if (isActionable && appStatus == "PULLED") {
        status = ScrapeReviewPosting.STATUS_CLOSED
        if (rejectionReason.isBlank()) {
          rejectionReason = "Matched PULLED application (${matchedApp.id})"
        }
        autoMatched = true
      } else if (isActionable && appStatus !in preAppliedStatuses) {
        status = ScrapeReviewPosting.STATUS_APPLIED
        if (appliedToId.isBlank()) {
          appliedToId = matchedApp.id
        }
        autoMatched = true
      } else if (status == ScrapeReviewPosting.STATUS_APPLIED && appliedToId.isBlank()) {
        appliedToId = matchedApp.id
      }
    }

    val cleanReason = if (manuallyReopened) {
      ""
    } else {
      rejectionReason
    }
    return ResolvedMatchState(status, appliedToId, cleanReason, autoMatched)
  }

  private fun buildFinalPosting(
    merged: MutableMergedPosting,
    candidates: List<PostingSimilarity.Candidate>,
    appsById: Map<String, RawTrackerApplication>,
    appsByCompanySlug: Map<String, List<RawTrackerApplication>>,
    appsByNormalizedUrl: Map<String, RawTrackerApplication>,
  ): ScrapeReviewPosting {
    val matchedApp = findBestApplicationMatch(merged, candidates, appsById, appsByNormalizedUrl)
    val state = resolveMatchState(merged, matchedApp)
    val sameCompany = sameCompanyMatches(merged.company, appsByCompanySlug)
    val lastScraped = merged.lastScrapedAt.ifBlank { merged.firstScrapedAt }
    val firstScraped = merged.firstScrapedAt.ifBlank { lastScraped }
    val scrapedDate = extractDatePrefix(lastScraped).ifBlank { extractDatePrefix(firstScraped) }
    val fallbackKey = merged.normalizedUrl.ifBlank { merged.url }.ifBlank { merged.seenKey.orEmpty() }
    val resolvedId = merged.firestoreId ?: syntheticSeenId(fallbackKey)

    return ScrapeReviewPosting(
      id = resolvedId,
      remoteId = merged.firestoreId,
      seenKey = merged.seenKey,
      company = merged.company,
      title = merged.title,
      location = merged.location,
      portal = merged.portal,
      url = merged.url,
      normalizedUrl = merged.normalizedUrl,
      status = state.status,
      rawFitStatus = merged.rawFitStatus,
      rejectionReason = state.rejectionReason,
      appliedToId = state.appliedToId,
      fitBand = merged.fitBand,
      fitRating = merged.fitRating,
      verdict = merged.verdict,
      firstScrapedAt = firstScraped,
      lastScrapedAt = lastScraped,
      scrapedDate = scrapedDate,
      scrapeCount = merged.scrapeCount.coerceAtLeast(1),
      postingDate = merged.postingDate,
      applicationDeadline = merged.applicationDeadline,
      autoMatchedApplication = state.autoMatched,
      matchedApplication = matchedApp,
      sameCompanyApplications = sameCompany,
      sources = merged.sources.toList(),
    )
  }

  private fun sameCompanyMatches(
    company: String,
    appsByCompanySlug: Map<String, List<RawTrackerApplication>>,
  ): List<ScrapeReviewMatchedApp> {
    val companySlug = DocumentIdGenerator.slug(company)
    return appsByCompanySlug[companySlug]
      .orEmpty()
      .sortedByDescending { it.date }
      .take(MAX_SAME_COMPANY_APPS)
      .map { app ->
        ScrapeReviewMatchedApp(
          id = app.id,
          company = app.company,
          role = app.role,
          status = StatusNormalizer.normalizeStatus(app.status),
          date = app.date,
          reason = "same company",
          score = 0.0,
        )
      }
  }

  private fun findBestApplicationMatch(
    merged: MutableMergedPosting,
    candidates: List<PostingSimilarity.Candidate>,
    appsById: Map<String, RawTrackerApplication>,
    appsByNormalizedUrl: Map<String, RawTrackerApplication>,
  ): ScrapeReviewMatchedApp? {
    if (merged.appliedToId.isNotBlank()) {
      appsById[merged.appliedToId]?.let { app ->
        return app.toMatched("linked application ID", 1.0)
      }
    }

    if (merged.normalizedUrl.isNotBlank()) {
      appsByNormalizedUrl[merged.normalizedUrl]?.let { app ->
        return app.toMatched("exact posting URL", 1.0)
      }
    }

    val similar = PostingSimilarity.findSimilar(
      company = merged.company,
      role = merged.title,
      url = null,
      existing = candidates,
    ).firstOrNull() ?: return null

    val app = appsById[similar.candidate.id] ?: return null
    return app.toMatched(similar.reason, similar.score)
  }

  private fun RawTrackerApplication.toMatched(reason: String, score: Double): ScrapeReviewMatchedApp =
    ScrapeReviewMatchedApp(
      id = id,
      company = company,
      role = role,
      status = StatusNormalizer.normalizeStatus(status),
      date = date,
      reason = reason,
      score = score,
    )

  private fun filterQueryParams(rawQuery: String?): String {
    if (rawQuery.isNullOrBlank()) {
      return ""
    }
    return rawQuery
      .split("&")
      .filter { it.isNotBlank() }
      .mapNotNull { pair ->
        val key = pair.substringBefore('=').lowercase(Locale.ROOT)
        if (key in trackingQueryKeys || key.startsWith("utm_")) {
          null
        } else {
          pair
        }
      }
      .sorted()
      .joinToString("&")
  }

  /** Computes a slug-based `company--title` deduplication key, or empty string if either part is blank. */
  internal fun dedupKey(company: String, title: String): String {
    val c = DocumentIdGenerator.slug(company)
    val t = DocumentIdGenerator.slug(title)
    return if (c.isBlank() || t.isBlank()) {
      ""
    } else {
      "$c--$t"
    }
  }

  private fun isClosedReason(lowerReason: String): Boolean = lowerReason.contains("closed") ||
    lowerReason.contains("expired") ||
    lowerReason.contains("pulled") ||
    lowerReason.contains("no longer") ||
    lowerReason.contains("filled")

  /** Mutable accumulator merging Firestore and local seen-job fields for one posting. */
  private class MutableMergedPosting(
    /** Remote Firestore document ID when backed by Firestore. */
    internal var firestoreId: String?,
    /** Local key when sourced from `seen_jobs.json`. */
    internal var seenKey: String?,
    /** Employer company name. */
    internal var company: String,
    /** Job posting title. */
    internal var title: String,
    /** Job posting location text. */
    internal var location: String,
    /** Source portal slug. */
    internal var portal: String,
    /** Original posting URL. */
    internal var url: String,
    /** Canonical normalized posting URL. */
    internal var normalizedUrl: String,
    /** Raw Firestore `fitStatus` token. */
    internal var rawFitStatus: String,
    /** Raw `seen_jobs.json` status token. */
    internal var seenStatus: String,
    /** Closure or rejection rationale. */
    internal var rejectionReason: String,
    /** Linked tracker application identifier. */
    internal var appliedToId: String,
    /** Fit band label. */
    internal var fitBand: String,
    /** Numeric fit rating score, if available. */
    internal var fitRating: Int?,
    /** Short fit evaluation verdict. */
    internal var verdict: String,
    /** Earliest scrape timestamp in ISO-8601 format. */
    internal var firstScrapedAt: String,
    /** Latest scrape timestamp in ISO-8601 format. */
    internal var lastScrapedAt: String,
    /** Total number of times the posting was observed. */
    internal var scrapeCount: Int,
    /** Reported posting publication date. */
    internal var postingDate: String,
    /** Reported application deadline date. */
    internal var applicationDeadline: String,
    /** Mutable set of data source identifiers contributing to this posting. */
    internal val sources: MutableSet<String>,
  ) {
    /** Merges missing fields and timestamp bounds from a matching [seen] entry into this posting. */
    internal fun mergeSeen(seen: RawSeenJobEntry) {
      sources.add("seen_jobs")
      seenKey = seenKey ?: seen.key
      company = company.ifBlank { seen.company }
      title = title.ifBlank { seen.title }
      location = location.ifBlank { seen.location }
      portal = portal.ifBlank { seen.portal }
      url = url.ifBlank { seen.url }
      seenStatus = seenStatus.ifBlank { seen.status }
      fitBand = fitBand.ifBlank { seen.fit }
      fitRating = fitRating ?: seen.rankScore
      verdict = verdict.ifBlank { seen.rankVerdict }
      rejectionReason = rejectionReason.ifBlank { seen.rejectionReason }
      appliedToId = appliedToId.ifBlank { seen.appliedToId }
      mergeSeenTimestamp(seen.firstSeen.toIsoTimestampIfDate())
    }

    private fun mergeSeenTimestamp(seenIso: String) {
      if (seenIso.isBlank()) {
        return
      }
      if (firstScrapedAt.isBlank() || seenIso < firstScrapedAt) {
        firstScrapedAt = seenIso
      }
      if (lastScrapedAt.isBlank() || seenIso > lastScrapedAt) {
        lastScrapedAt = seenIso
      }
    }

    /** Factory methods constructing [MutableMergedPosting] instances from raw source records. */
    internal companion object {
      /** Creates a [MutableMergedPosting] initialized from a Firestore posting [fs] and [normUrl]. */
      internal fun fromFirestore(fs: RawFirestorePosting, normUrl: String): MutableMergedPosting = MutableMergedPosting(
        firestoreId = fs.docId,
        seenKey = null,
        company = fs.company,
        title = fs.title,
        location = fs.location,
        portal = fs.portal,
        url = fs.url,
        normalizedUrl = normUrl,
        rawFitStatus = fs.fitStatus,
        seenStatus = "",
        rejectionReason = fs.rejectionReason,
        appliedToId = fs.appliedToId,
        fitBand = fs.fitBand,
        fitRating = fs.fitRating,
        verdict = fs.verdict,
        firstScrapedAt = fs.firstScrapedAt,
        lastScrapedAt = fs.lastScrapedAt,
        scrapeCount = fs.scrapeCount,
        postingDate = fs.postingDate,
        applicationDeadline = fs.applicationDeadline,
        sources = linkedSetOf("firestore"),
      )

      /** Creates a [MutableMergedPosting] initialized from a `seen_jobs.json` entry [seen] and [normUrl]. */
      internal fun fromSeen(seen: RawSeenJobEntry, normUrl: String): MutableMergedPosting {
        val seenIso = seen.firstSeen.toIsoTimestampIfDate()
        return MutableMergedPosting(
          firestoreId = null,
          seenKey = seen.key,
          company = seen.company,
          title = seen.title,
          location = seen.location,
          portal = seen.portal,
          url = seen.url.ifBlank { seen.key },
          normalizedUrl = normUrl,
          rawFitStatus = "",
          seenStatus = seen.status,
          rejectionReason = seen.rejectionReason,
          appliedToId = seen.appliedToId,
          fitBand = seen.fit,
          fitRating = seen.rankScore,
          verdict = seen.rankVerdict,
          firstScrapedAt = seenIso,
          lastScrapedAt = seenIso,
          scrapeCount = 1,
          postingDate = "",
          applicationDeadline = "",
          sources = linkedSetOf("seen_jobs"),
        )
      }

      private fun String.toIsoTimestampIfDate(): String {
        val trimmed = trim()
        val isIsoDate = trimmed.length == ISO_DATE_LENGTH &&
          trimmed[ISO_YEAR_DASH_INDEX] == '-' &&
          trimmed[ISO_MONTH_DASH_INDEX] == '-'
        return if (isIsoDate) {
          "${trimmed}T00:00:00Z"
        } else {
          trimmed
        }
      }
    }
  }
}
