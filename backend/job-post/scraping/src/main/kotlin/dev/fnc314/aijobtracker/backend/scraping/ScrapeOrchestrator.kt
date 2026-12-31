package dev.fnc314.aijobtracker.backend.scraping

import dev.fnc314.aijobtracker.backend.ranking.RankResult
import dev.fnc314.aijobtracker.backend.ranking.RankScorer
import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import dev.fnc314.aijobtracker.backend.ranking.WorkMode
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.parser.MassPostingClusterRecord
import dev.fnc314.aijobtracker.records.parser.PostingEvaluationRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingLocationRecord
import dev.fnc314.aijobtracker.records.parser.ScrapePortalsRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeQueryRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionCountsRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.UrlSanitizer
import dev.fnc314.aijobtracker.records.parser.UuidGenerator
import dev.fnc314.aijobtracker.records.parser.applicationChannelFromPortalSlug
import dev.fnc314.aijobtracker.records.parser.wireKey
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant

/**
 * Input configuration for an orchestrated multi-portal scrape run.
 */
public data class ScrapeRequest(
  /** Search terms executed sequentially across requested portals. */
  public val terms: List<String> = emptyList(),
  /** Optional location filter forwarded to portals. */
  public val location: String = "",
  /** Optional portal subset; when null/empty executes all registered portals. */
  public val portals: Set<SkillId.Search>? = null,
  /** Whether remote-only postings should be included in the resulting session. */
  public val includeRemote: Boolean = true,
  /** Optional board/tenant target list forwarded to portals. */
  public val targets: List<String> = emptyList(),
  /** Result cap per portal query. */
  public val limit: Int = PortalSearchQuery.DEFAULT_LIMIT,
  /** Triggering actor wire key (`ACTOR_USER`, `ACTOR_AGENT`, `ACTOR_SCHEDULER`). */
  public val triggeredBy: String = "ACTOR_AGENT",
  /** Active scoring weights for quick-fit evaluation. */
  public val weights: ScoringWeights = ScoringWeights.DEFAULT,
  /** Previously seen normalized URLs used to classify duplicates. */
  public val existingUrls: Set<String> = emptySet(),
  /** Previously seen `<companySlug>--<titleSlug>` dedup keys used to classify duplicates. */
  public val existingDedupKeys: Set<String> = emptySet(),
  /** Tracked applications compared via [PostingSimilarity] for duplicate detection. */
  public val existingApplications: List<PostingSimilarity.Candidate> = emptyList(),
)

/**
 * Output of a deterministic [ScrapeOrchestrator] run, ready for Firestore persistence and UI rendering.
 */
public data class ScrapeExecutionResult(
  /** Session metadata record summarizing portals, counts, and timestamps. */
  public val session: ScrapeSessionRecord,
  /** All normalized, enriched postings discovered during the session. */
  public val postings: List<ScrapedPostingRecord>,
  /** Postings not previously seen in storage or tracked applications. */
  public val newPostings: List<ScrapedPostingRecord>,
  /** Postings matched to previously seen records. */
  public val duplicatePostings: List<ScrapedPostingRecord>,
)

/**
 * Deterministic multi-portal scrape orchestrator performing URL cleaning, duplicate detection,
 * mass-posting clustering, quick-fit scoring, Stage 2 location tiering, and referral link generation.
 */
public class ScrapeOrchestrator(private val scraperService: JobScraperService = JobScraperService.create()) {
  /**
   * Executes [request] across registered portals and returns an enriched [ScrapeExecutionResult].
   *
   * @param request Multi-portal search terms, dedup context, and scoring weights.
   * @param onPortalQueryComplete Invoked whenever a portal finishes one query, with an optional
   *   failure reason.
   * @return Enriched [ScrapeExecutionResult].
   */
  public suspend fun execute(
    request: ScrapeRequest,
    onPortalQueryComplete: suspend (SkillId.Search, String?) -> Unit = { _, _ -> },
  ): ScrapeExecutionResult {
    val sessionId = UuidGenerator.newUuid()
    val startedAt = Instant.now().toString()
    val terms = request.terms.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("") }
    val batchSummary = collectAcrossTerms(terms, request, onPortalQueryComplete)
    val enriched = enrichAndCluster(
      sessionId = sessionId,
      rawPostings = batchSummary.postings,
      weights = request.weights,
    )
    val includedPostings = if (request.includeRemote) {
      enriched
    } else {
      enriched.filterNot { it.location.workMode.equals("REMOTE", ignoreCase = true) }
    }
    val classification = classifyDuplicates(
      postings = includedPostings,
      existingUrls = request.existingUrls,
      existingDedupKeys = request.existingDedupKeys,
      existingApplications = request.existingApplications,
    )

    val completedAt = Instant.now().toString()
    val sessionStatus = resolveSessionStatus(batchSummary.succeeded, batchSummary.failed)
    val groupCount = includedPostings.mapNotNull { it.massPosting?.groupId }.distinct().size
    val session = ScrapeSessionRecord(
      sessionId = sessionId,
      triggeredBy = request.triggeredBy,
      status = sessionStatus,
      query = ScrapeQueryRecord(terms = terms.filter { it.isNotEmpty() }, location = request.location),
      portals = ScrapePortalsRecord(
        requested = batchSummary.requested.map { it.slug },
        succeeded = batchSummary.succeeded.map { it.slug },
        failed = batchSummary.failed.mapKeys { (id, _) -> id.slug },
      ),
      counts = ScrapeSessionCountsRecord(
        discovered = includedPostings.size,
        newPostings = classification.newPostings.size,
        duplicates = classification.duplicates.size,
        massPostingGroups = groupCount,
      ),
      postingUuids = includedPostings.map { it.uuid },
      createdAt = startedAt,
      completedAt = completedAt,
    )

    return ScrapeExecutionResult(
      session = session,
      postings = includedPostings,
      newPostings = classification.newPostings,
      duplicatePostings = classification.duplicates,
    )
  }

  private suspend fun collectAcrossTerms(
    terms: List<String>,
    request: ScrapeRequest,
    onPortalQueryComplete: suspend (SkillId.Search, String?) -> Unit,
  ): ScrapeBatchResult {
    val requestedSet = LinkedHashSet<SkillId.Search>()
    val succeededSet = LinkedHashSet<SkillId.Search>()
    val failedMap = linkedMapOf<SkillId.Search, String>()
    val collected = mutableListOf<ScrapedPostingRecord>()
    val seenUrls = LinkedHashSet<String>()

    for (term in terms) {
      val batch = scraperService.searchAll(
        query = PortalSearchQuery(
          query = term,
          location = request.location,
          targets = request.targets,
          limit = request.limit,
        ),
        portals = request.portals,
        onPortalComplete = onPortalQueryComplete,
      )
      requestedSet.addAll(batch.requested)
      succeededSet.addAll(batch.succeeded)
      batch.failed.forEach { (id, reason) -> failedMap.putIfAbsent(id, reason) }
      for (posting in batch.postings) {
        val cleaned = UrlSanitizer.cleanUrl(posting.links.canonicalApply.ifBlank { posting.links.source }).orEmpty()
        if (cleaned.isBlank() || seenUrls.add(cleaned)) {
          collected.add(posting)
        }
      }
    }

    val finalSucceeded = succeededSet.filterNot { it in failedMap.keys }
    return ScrapeBatchResult(
      requested = requestedSet.toList(),
      succeeded = finalSucceeded,
      failed = failedMap,
      postings = collected,
    )
  }

  private fun enrichAndCluster(
    sessionId: String,
    rawPostings: List<ScrapedPostingRecord>,
    weights: ScoringWeights,
  ): List<ScrapedPostingRecord> {
    val normalized = rawPostings.map { enrichSinglePosting(sessionId, it, weights) }
    val clusterMap = normalized
      .groupBy { it.dedupKey }
      .filterValues { group -> group.size > 1 }
      .mapValues { (groupKey, group) ->
        MassPostingClusterRecord(
          groupId = groupKey,
          locations = group.mapNotNull { it.location.raw.takeIf(String::isNotBlank) }.distinct(),
        )
      }

    return normalized.map { posting ->
      val cluster = clusterMap[posting.dedupKey]
      if (cluster != null) {
        posting.copy(massPosting = cluster)
      } else {
        posting
      }
    }
  }

  private fun enrichSinglePosting(
    sessionId: String,
    posting: ScrapedPostingRecord,
    weights: ScoringWeights,
  ): ScrapedPostingRecord {
    val companySlug = posting.company.slug.ifBlank { DocumentIdGenerator.slug(posting.company.name) }
    val titleSlug = posting.role.slug.ifBlank { DocumentIdGenerator.roleSlug(posting.company.name, posting.role.title) }
    val dedupKey = posting.dedupKey.ifBlank { "$companySlug--$titleSlug" }
    val primaryUrl = posting.links.canonicalApply.ifBlank { posting.links.source }
    val normalizedUrl = posting.links.normalized.ifBlank { UrlSanitizer.cleanUrl(primaryUrl).orEmpty() }
    val uuid = posting.uuid.ifBlank { deterministicDocId(normalizedUrl.ifBlank { "$dedupKey:${posting.id}" }) }

    val channel = posting.source.channel.ifBlank {
      applicationChannelFromPortalSlug(posting.source.portal).wireKey
    }
    val scoringText = buildList {
      if (posting.role.title.isNotBlank()) {
        add("Title: ${posting.role.title}")
      }
      if (posting.company.name.isNotBlank()) {
        add("Company: ${posting.company.name}")
      }
      if (posting.location.raw.isNotBlank()) {
        add("Location: ${posting.location.raw}")
      }
      if (posting.description.isNotBlank()) {
        add(posting.description)
      }
    }.joinToString(separator = "\n")
    val rankResult = RankScorer.evaluate(scoringText, weights)
    val evaluation = PostingEvaluationRecord(
      quickFitBand = resolveQuickFitBand(rankResult.overall),
      fitRating = rankResult.overall,
      verdict = rankResult.verdict,
    )
    val locationRecord = buildLocationRecord(posting.location.raw, rankResult)
    val linksRecord = PostingLinksRecord(
      source = posting.links.source.ifBlank { primaryUrl },
      normalized = normalizedUrl,
      canonicalApply = primaryUrl.ifBlank { normalizedUrl },
      recruiterSearch = posting.links.recruiterSearch.ifBlank {
        linkedInPeopleSearchUrl("${posting.company.name} technical recruiter mobile android")
      },
      peerSearch = posting.links.peerSearch.ifBlank {
        linkedInPeopleSearchUrl("${posting.company.name} staff principal android engineer")
      },
    )

    return posting.copy(
      uuid = uuid,
      dedupKey = dedupKey,
      source = posting.source.copy(channel = channel),
      company = posting.company.copy(slug = companySlug),
      role = posting.role.copy(slug = titleSlug),
      location = locationRecord,
      links = linksRecord,
      evaluation = evaluation,
      sessionIds = (posting.sessionIds + sessionId).distinct(),
    )
  }

  private fun buildLocationRecord(rawLocation: String, rankResult: RankResult): PostingLocationRecord {
    val lower = rawLocation.lowercase()
    val detectedWorkMode = rankResult.location?.workMode
    val workMode = when {
      detectedWorkMode == WorkMode.REMOTE_FULL || "remote" in lower -> "REMOTE"
      detectedWorkMode == WorkMode.HYBRID || "hybrid" in lower -> "HYBRID"
      lower.isNotBlank() && "unspecified" !in lower -> "ONSITE"
      else -> ""
    }
    val locVerdict = rankResult.location?.status.orEmpty().ifBlank { rankResult.locationVerdict }
    val tier = when {
      workMode == "REMOTE" || "remote" in locVerdict.lowercase() -> "REMOTE"
      "pittsburgh" in lower -> "PITTSBURGH"
      "new york" in lower || "nyc" in lower || "washington" in lower -> "SUPER_COMMUTE"
      else -> "OTHER"
    }
    return PostingLocationRecord(raw = rawLocation, tier = tier, workMode = workMode)
  }

  private fun classifyDuplicates(
    postings: List<ScrapedPostingRecord>,
    existingUrls: Set<String>,
    existingDedupKeys: Set<String>,
    existingApplications: List<PostingSimilarity.Candidate>,
  ): DuplicateClassification {
    val cleanExistingUrls = existingUrls.mapNotNull { UrlSanitizer.cleanUrl(it)?.takeIf(String::isNotBlank) }.toSet()
    val newList = mutableListOf<ScrapedPostingRecord>()
    val dupList = mutableListOf<ScrapedPostingRecord>()
    val seenSessionDedup = LinkedHashSet<String>()

    for (posting in postings) {
      val cleanUrl = posting.links.normalized
      val isUrlDup = cleanUrl.isNotBlank() && cleanUrl in cleanExistingUrls
      val isKeyDup = posting.dedupKey.isNotBlank() &&
        (posting.dedupKey in existingDedupKeys || !seenSessionDedup.add(posting.dedupKey))
      val isAppSimilar = existingApplications.isNotEmpty() && PostingSimilarity.findSimilar(
        company = posting.company.name,
        role = posting.role.title,
        url = cleanUrl,
        existing = existingApplications,
      ).isNotEmpty()

      if (isUrlDup || isKeyDup || isAppSimilar) {
        dupList.add(posting)
      } else {
        newList.add(posting)
      }
    }
    return DuplicateClassification(newPostings = newList, duplicates = dupList)
  }

  private fun resolveQuickFitBand(score: Int): String = when {
    score >= STRONG_BAND_THRESHOLD -> "high"
    score >= STRETCH_BAND_THRESHOLD -> "medium"
    else -> "low"
  }

  private fun resolveSessionStatus(succeeded: List<SkillId.Search>, failed: Map<SkillId.Search, String>): String =
    when {
      failed.isEmpty() -> "SCRAPE_COMPLETED"
      succeeded.isNotEmpty() -> "SCRAPE_PARTIAL_FAILURE"
      else -> "SCRAPE_FAILED"
    }

  /** Partitioned scrape results separating unseen postings from detected duplicates. */
  private data class DuplicateClassification(
    /** Postings not previously seen in storage or tracked applications. */
    internal val newPostings: List<ScrapedPostingRecord>,
    /** Postings matched to previously seen URLs, dedup keys, or tracked applications. */
    internal val duplicates: List<ScrapedPostingRecord>,
  )

  /**
   * Deterministic URL hashing and referral search helpers shared with backend cache importers.
   */
  public companion object {
    private const val DOC_ID_HEX_LENGTH: Int = 40
    private const val STRONG_BAND_THRESHOLD: Int = 70
    private const val STRETCH_BAND_THRESHOLD: Int = 45

    /**
     * Computes a stable 40-character SHA-256 prefix from [seed] for idempotent Firestore doc IDs.
     *
     * @param seed Cleaned URL or canonical dedup string.
     * @return Lowercase hex identifier of length 40.
     */
    public fun deterministicDocId(seed: String): String = MessageDigest.getInstance("SHA-256")
      .digest(seed.toByteArray(StandardCharsets.UTF_8))
      .joinToString(separator = "") { "%02x".format(it) }
      .take(DOC_ID_HEX_LENGTH)

    /**
     * Generates a pre-encoded LinkedIn People search URL for recruiter or peer discovery.
     *
     * @param keywords Space-separated search keywords.
     * @return Canonical LinkedIn search URL.
     */
    public fun linkedInPeopleSearchUrl(keywords: String): String {
      val encoded = URLEncoder.encode(keywords.trim(), StandardCharsets.UTF_8)
      return "https://www.linkedin.com/search/results/people/?keywords=$encoded"
    }
  }
}
