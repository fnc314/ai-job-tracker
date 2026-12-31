package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.BackendRouteErrors
import dev.fnc314.aijobtracker.backend.ai.client.AiRankingRequest
import dev.fnc314.aijobtracker.backend.ai.client.AiRankingResponse
import dev.fnc314.aijobtracker.backend.ranking.RankScorer
import dev.fnc314.aijobtracker.backend.scraping.JobScraperService
import dev.fnc314.aijobtracker.backend.scraping.ScrapeOrchestrator
import dev.fnc314.aijobtracker.backend.scraping.ScrapeRequest
import dev.fnc314.aijobtracker.backend.service.CachedPostingEntry
import dev.fnc314.aijobtracker.backend.service.FirestoreScrapeCacheRepository
import dev.fnc314.aijobtracker.backend.service.ScoringConfigRepository
import dev.fnc314.aijobtracker.backend.service.ScrapeCacheRepository
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery
import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import dev.fnc314.aijobtracker.records.parser.PortalDetailResponseRecord
import dev.fnc314.aijobtracker.records.parser.PostingEvaluationRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolErrorRecord
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import dev.fnc314.aijobtracker.records.parser.wireKey
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/**
 * Request body accepted by `POST /jobs/scrape` and `POST /skills/scrape/run`; `/jobs/scrape` also
 * accepts `?async=true` to return a [ScrapeJobSnapshot] immediately.
 */
@Serializable
public data class ScrapeRunRequest(
  /** Single query string when [terms] is omitted. */
  public val query: String = "",
  /** Multiple query terms executed across selected portals. */
  public val terms: List<String> = emptyList(),
  /** Optional geographic location filter. */
  public val location: String = "",
  /** Optional list of portal slugs or enum names. */
  public val searches: List<String> = emptyList(),
  /** Alias for [searches] preserving existing API callers. */
  public val sources: List<String> = emptyList(),
  /** Whether remote-only postings should be included in the results. */
  public val includeRemote: Boolean = true,
  /** Optional company board or tenant targets. */
  public val targets: List<String> = emptyList(),
  /** Maximum results per portal query. */
  public val limit: Int = PortalSearchQuery.DEFAULT_LIMIT,
  /** Whether to cache session and discovered postings into Firestore (default `true`). */
  public val saveSeen: Boolean = true,
)

/**
 * Canonical JSON response returned by synchronous `POST /jobs/scrape` and `POST /skills/scrape/run`.
 */
@Serializable
public data class ScrapeRunResponse(
  /** Persisted or computed scrape session summary. */
  public val session: ScrapeSessionRecord,
  /** All enriched postings discovered during the scrape session. */
  public val postings: List<ScrapedPostingRecord>,
  /** Count of newly discovered postings not previously seen. */
  public val newPostingsCount: Int,
  /** Count of postings deduplicated against prior history. */
  public val duplicateCount: Int,
)

/**
 * Progress for one portal in an asynchronous scrape job.
 */
@Serializable
public data class ScrapePortalJobProgress(
  /** Portal lifecycle status: PENDING, IN_PROGRESS, COMPLETED, or FAILED. */
  public val status: String,
  /** Number of search terms completed for this portal. */
  public val completedQueries: Int,
  /** Number of search terms scheduled for this portal. */
  public val totalQueries: Int,
  /** Failure reason when one or more portal queries fail. */
  public val error: String? = null,
)

/**
 * Current state of an asynchronous multi-portal scrape, returned by the accepted and polling routes.
 */
@Serializable
public data class ScrapeJobSnapshot(
  /** Unique job identifier used by `GET /scrape/jobs/{jobId}`. */
  public val jobId: String,
  /** Overall lifecycle status: IN_PROGRESS, COMPLETED, or FAILED. */
  public val status: String,
  /** Per-portal progress keyed by canonical portal slug. */
  public val portals: Map<String, ScrapePortalJobProgress>,
  /** Completed scrape session ID, when orchestration succeeds. */
  public val sessionId: String? = null,
  /** Number of postings discovered by the completed session. */
  public val discoveredCount: Int = 0,
  /** Number of newly discovered postings in the completed session. */
  public val newPostingsCount: Int = 0,
  /** Number of postings deduplicated against prior history. */
  public val duplicateCount: Int = 0,
  /** Failure message when the overall job fails. */
  public val error: String? = null,
  /** ISO-8601 timestamp of the most recent job update. */
  public val updatedAt: String,
)

/**
 * Canonical JSON envelope for `GET /scrape/sessions`.
 */
@Serializable
public data class ScrapeSessionListResponse(
  /** Ordered scrape session summaries. */
  public val sessions: List<ScrapeSessionRecord>,
  /** Session ID cursor for fetching the next page, or `null` when exhausted. */
  public val nextCursor: String? = null,
)

/**
 * Canonical JSON envelope for `GET /scrape/sessions/{sessionId}`.
 */
@Serializable
public data class ScrapeSessionDetailResponse(
  /** Cached session metadata. */
  public val session: ScrapeSessionRecord,
  /** Cached postings filtered by optional query parameters. */
  public val postings: List<ScrapedPostingRecord>,
  /** Current posting lifecycle statuses keyed by posting UUID or document identifier. */
  public val postingStatuses: Map<String, String> = emptyMap(),
)

/**
 * Response returned when archiving a scrape session to trash.
 */
@Serializable
private data class ScrapeSessionArchiveResponse(
  /** Archived scrape session identifier. */
  internal val sessionId: String,
  /** Always `true` when the session was moved to trash. */
  internal val archived: Boolean = true,
  /** Number of days the archived session is retained before purge. */
  internal val retentionDays: Int = 30,
)

/**
 * Optional request body for `POST /scrape/postings/{postingId}/rank`.
 */
@Serializable
public data class ScrapePostingRankRequest(
  /** When `true`, also invokes Tier 2 AI semantic ranking refinement. */
  public val useAi: Boolean = false,
)

/**
 * Response returned by `POST /scrape/postings/{postingId}/rank`.
 */
@Serializable
public data class ScrapePostingRankResponse(
  /** Updated cached posting record reflecting new score and verdict. */
  public val posting: ScrapedPostingRecord,
  /** Tier 1 deterministic `RankScorer` score (`0..100`). */
  public val deterministicScore: Int,
  /** Qualitative verdict band assigned after evaluation. */
  public val verdict: String,
  /** Optional Tier 2 AI evaluation payload when requested. */
  public val aiEvaluation: AiRankingResponse? = null,
)

/**
 * Optional request body for `POST /scrape/postings/{postingId}/apply`.
 */
@Serializable
public data class ScrapePostingApplyRequest(
  /** Whether to persist the promoted `applications/{id}` record to Firestore. */
  public val persist: Boolean = true,
  /** Optional override for the hiring company display name. */
  public val companyOverride: String? = null,
  /** Optional override for the target job title. */
  public val roleOverride: String? = null,
)

/**
 * Response returned by `POST /scrape/postings/{postingId}/apply`.
 */
@Serializable
public data class ScrapePostingApplyResponse(
  /** Canonical tracker application ID (`<company>--<role>-<YYYY-MM-DD>` or merged ID). */
  public val applicationId: String,
  /** Clickable external URL to complete application submission. */
  public val canonicalApplyUrl: String,
  /** Full deterministic evaluation produced during promotion. */
  public val deterministicEvaluation: DeterministicApplyResponse,
  /** Whether the tracker application document was written to Firestore. */
  public val persisted: Boolean,
)

/**
 * Request body for `PATCH /scrape/postings/{postingId}/status`.
 */
@Serializable
public data class ScrapePostingStatusPatchRequest(
  /** Target lifecycle status (`NEW`, `REVIEWED`, `REJECTED`, `APPLIED`, `IGNORED`). */
  public val status: String,
  /** Optional rejection or dismissal rationale (e.g. `"No longer accepting applications"`). */
  public val rejectionReason: String? = null,
  /** Optional tracker application ID to link when marking status as `APPLIED`. */
  public val appliedToId: String? = null,
)

private const val DEFAULT_SESSION_LIMIT: Int = 20
private const val HIGH_FIT_THRESHOLD: Int = 70
private const val MEDIUM_FIT_THRESHOLD: Int = 45

/**
 * Registers scraping orchestration, cached session inspection, and Compose role-triage endpoints
 * (`/jobs/scrape`, `/skills/scrape/run`, `/scrape/sessions`, `/scrape/jobs/{jobId}`, and
 * `/scrape/postings/{id}/...`). Scraping remains synchronous by default; `POST /jobs/scrape?async=true`
 * starts a background job and `GET /scrape/jobs/{jobId}` returns its current snapshot.
 *
 * @param scraperService Registry-driven portal scraping service.
 * @param cacheRepository Persistence repository for scrape sessions and cached postings.
 * @param scoringConfigRepository Dynamic scoring weights repository.
 */
public fun Route.scrapingRoutes(
  scraperService: JobScraperService = JobScraperService.create(),
  cacheRepository: ScrapeCacheRepository = FirestoreScrapeCacheRepository(),
  scoringConfigRepository: ScoringConfigRepository = ScoringConfigRepository(),
) {
  scrapingRoutes(scraperService, cacheRepository, scoringConfigRepository, ScrapeJobRunner())
}

/**
 * Registers scraping routes with an explicit [scrapeJobRunner] for testability and lifecycle control.
 */
internal fun Route.scrapingRoutes(
  scraperService: JobScraperService,
  cacheRepository: ScrapeCacheRepository,
  scoringConfigRepository: ScoringConfigRepository,
  scrapeJobRunner: ScrapeJobRunner,
) {
  val orchestrator = ScrapeOrchestrator(scraperService)

  post("/jobs/scrape") {
    handleRunScrape(
      call,
      orchestrator,
      scraperService,
      cacheRepository,
      scoringConfigRepository,
      scrapeJobRunner,
      allowAsync = true,
    )
  }
  post("/skills/scrape/run") {
    handleRunScrape(
      call,
      orchestrator,
      scraperService,
      cacheRepository,
      scoringConfigRepository,
      scrapeJobRunner,
      allowAsync = false,
    )
  }
  get("/scrape/jobs/{jobId}") {
    val jobId = call.parameters["jobId"].orEmpty()
    val snapshot = scrapeJobRunner.getJobSnapshot(jobId)
    if (snapshot == null) {
      call.respondNotFound("Scrape job '$jobId' not found.")
    } else {
      call.respondText(SkillToolJson.encodeToString(snapshot), ContentType.Application.Json)
    }
  }
  get("/scrape/sessions") {
    handleListSessions(call, cacheRepository)
  }
  get("/scrape/sessions/{sessionId}") {
    handleGetSession(call, cacheRepository)
  }
  delete("/scrape/sessions/{sessionId}") {
    handleArchiveSession(call, cacheRepository)
  }
  get("/scrape/postings/{postingId}") {
    handleGetPosting(call, cacheRepository)
  }
  post("/scrape/postings/{postingId}/detail") {
    handlePostingDetail(call, scraperService, cacheRepository)
  }
  post("/scrape/postings/{postingId}/rank") {
    handlePostingRank(call, cacheRepository, scoringConfigRepository)
  }
  post("/scrape/postings/{postingId}/apply") {
    handlePostingApply(call, cacheRepository)
  }
  patch("/scrape/postings/{postingId}/status") {
    handlePatchPostingStatus(call, cacheRepository)
  }
}

private suspend fun handleRunScrape(
  call: ApplicationCall,
  orchestrator: ScrapeOrchestrator,
  scraperService: JobScraperService,
  cacheRepository: ScrapeCacheRepository,
  scoringConfigRepository: ScoringConfigRepository,
  scrapeJobRunner: ScrapeJobRunner,
  allowAsync: Boolean,
) {
  BackendRouteErrors.executeRoute(call) {
    val body = call.receiveText()
    val request = if (body.isBlank()) {
      ScrapeRunRequest()
    } else {
      SkillToolJson.decodeFromString(ScrapeRunRequest.serializer(), body)
    }

    val rawPortals = request.searches.ifEmpty { request.sources }
    val resolvedPortals = resolveRequestedPortals(call, rawPortals)
    if (resolvedPortals == null && rawPortals.any { it.isNotBlank() }) {
      return@executeRoute
    }
    val asyncRequested = allowAsync && call.request.queryParameters["async"].equals("true", ignoreCase = true)
    if (asyncRequested) {
      val requestedPortals = resolvedPortals?.toList() ?: scraperService.registry.registeredIds().toList()
      val snapshot = scrapeJobRunner.startScrapeJob(
        request = request,
        portals = resolvedPortals,
        requestedPortals = requestedPortals,
        orchestrator = orchestrator,
        cacheRepository = cacheRepository,
        scoringConfigRepository = scoringConfigRepository,
      )
      call.respondText(
        SkillToolJson.encodeToString(snapshot),
        ContentType.Application.Json,
        status = HttpStatusCode.Accepted,
      )
      return@executeRoute
    }
    val payload = executeSynchronousScrape(
      request,
      resolvedPortals,
      orchestrator,
      cacheRepository,
      scoringConfigRepository,
    )
    call.respondText(SkillToolJson.encodeToString(payload), ContentType.Application.Json)
  }
}

private suspend fun handleListSessions(call: ApplicationCall, cacheRepository: ScrapeCacheRepository) {
  BackendRouteErrors.executeRoute(call) {
    val limit = call.request.queryParameters["limit"]?.toIntOrNull()?.coerceAtLeast(1) ?: DEFAULT_SESSION_LIMIT
    val cursor = call.request.queryParameters["cursor"]?.takeIf { it.isNotBlank() }
    val sessions = cacheRepository.listSessions(limit = limit, cursor = cursor)
    val nextCursor = if (sessions.size >= limit) {
      sessions.lastOrNull()?.sessionId
    } else {
      null
    }
    call.respondText(
      SkillToolJson.encodeToString(ScrapeSessionListResponse(sessions = sessions, nextCursor = nextCursor)),
      ContentType.Application.Json,
    )
  }
}

private suspend fun handleGetSession(call: ApplicationCall, cacheRepository: ScrapeCacheRepository) {
  BackendRouteErrors.executeRoute(call) {
    val sessionId = call.parameters["sessionId"].orEmpty()
    val session = cacheRepository.getSession(sessionId)
    if (session == null) {
      call.respondNotFound("Scrape session '$sessionId' not found.")
      return@executeRoute
    }
    val params = call.request.queryParameters
    val postingEntries = cacheRepository.listSessionPostingEntries(
      sessionId = sessionId,
      status = params["status"],
      portal = params["portal"],
      fitBand = params["fitBand"],
      onlyNew = params["onlyNew"].equals("true", ignoreCase = true),
    )
    call.respondText(
      SkillToolJson.encodeToString(
        ScrapeSessionDetailResponse(
          session = session,
          postings = postingEntries.map { it.posting },
          postingStatuses = postingEntries.associate { entry ->
            (entry.posting.uuid.ifBlank { entry.posting.id }) to entry.status.name
          },
        ),
      ),
      ContentType.Application.Json,
    )
  }
}

private suspend fun handleArchiveSession(call: ApplicationCall, cacheRepository: ScrapeCacheRepository) {
  BackendRouteErrors.executeRoute(call) {
    val sessionId = call.parameters["sessionId"].orEmpty()
    if (!cacheRepository.archiveSessionToTrash(sessionId)) {
      call.respondNotFound("Scrape session '$sessionId' not found.")
      return@executeRoute
    }
    call.respondText(
      SkillToolJson.encodeToString(ScrapeSessionArchiveResponse(sessionId = sessionId)),
      ContentType.Application.Json,
    )
  }
}

private suspend fun handleGetPosting(call: ApplicationCall, cacheRepository: ScrapeCacheRepository) {
  BackendRouteErrors.executeRoute(call) {
    val postingId = call.parameters["postingId"].orEmpty()
    val entry = cacheRepository.getPosting(postingId)
    if (entry == null) {
      call.respondNotFound("Scraped posting '$postingId' not found.")
      return@executeRoute
    }
    call.respondText(SkillToolJson.encodeToString(entry.posting), ContentType.Application.Json)
  }
}

private suspend fun handlePostingDetail(
  call: ApplicationCall,
  scraperService: JobScraperService,
  cacheRepository: ScrapeCacheRepository,
) {
  BackendRouteErrors.executeRoute(call) {
    val postingId = call.parameters["postingId"].orEmpty()
    val entry = cacheRepository.getPosting(postingId)
    if (entry == null) {
      call.respondNotFound("Scraped posting '$postingId' not found.")
      return@executeRoute
    }
    if (entry.posting.description.isNotBlank()) {
      call.respondText(
        SkillToolJson.encodeToString(PortalDetailResponseRecord(posting = entry.posting)),
        ContentType.Application.Json,
      )
      return@executeRoute
    }
    val detailResponse = fetchLivePostingDetail(scraperService, entry)
    val updated = cacheRepository.updatePostingDetail(postingId, detailResponse) ?: detailResponse.posting
    call.respondText(
      SkillToolJson.encodeToString(detailResponse.copy(posting = updated)),
      ContentType.Application.Json,
    )
  }
}

private suspend fun fetchLivePostingDetail(
  scraperService: JobScraperService,
  entry: CachedPostingEntry,
): PortalDetailResponseRecord {
  val url = entry.posting.links.canonicalApply.ifBlank { entry.posting.links.source }
  val portalId = SkillId.Search.fromSlugOrNull(entry.posting.source.portal)
  if (portalId != null) {
    val descriptor = scraperService.registry.descriptor(portalId)
    if (descriptor?.supportsDetail == true && descriptor.detailProvider != null) {
      val live = runCatching {
        scraperService.detail(portalId, url.ifBlank { entry.posting.source.board }, entry.posting.id)
      }.getOrNull()
      if (live != null) {
        return live
      }
    }
  }
  val parsed = runCatching { ApplyPipelineCoordinator.fetchAndParsePosting(url, null) }.getOrNull()
  val enriched = entry.posting.copy(description = parsed?.postingText.orEmpty())
  return PortalDetailResponseRecord(posting = enriched)
}

private suspend fun handlePostingRank(
  call: ApplicationCall,
  cacheRepository: ScrapeCacheRepository,
  scoringConfigRepository: ScoringConfigRepository,
) {
  BackendRouteErrors.executeRoute(call) {
    val postingId = call.parameters["postingId"].orEmpty()
    val entry = cacheRepository.getPosting(postingId)
    if (entry == null) {
      call.respondNotFound("Scraped posting '$postingId' not found.")
      return@executeRoute
    }
    val body = call.receiveText()
    val rankReq = if (body.isBlank()) {
      ScrapePostingRankRequest()
    } else {
      SkillToolJson.decodeFromString(ScrapePostingRankRequest.serializer(), body)
    }

    val p = entry.posting
    val text = listOfNotNull(
      p.role.title.takeIf { it.isNotBlank() }?.let { "Title: $it" },
      p.company.name.takeIf { it.isNotBlank() }?.let { "Company: $it" },
      p.location.raw.takeIf { it.isNotBlank() }?.let { "Location: $it" },
      p.description.takeIf { it.isNotBlank() },
    ).joinToString(separator = "\n")
    val weights = runCatching { scoringConfigRepository.getScoringConfig().weights }
      .getOrDefault(dev.fnc314.aijobtracker.backend.ranking.ScoringWeights.DEFAULT)
    val rankResult = RankScorer.evaluate(text, weights)
    val aiResponse = if (rankReq.useAi) {
      evaluateAiRanking(p, text, rankResult, weights, entry.appliedToId)
    } else {
      null
    }

    val finalScore = aiResponse?.score ?: rankResult.overall
    val finalVerdict = aiResponse?.verdict ?: rankResult.verdict
    val evalRecord = PostingEvaluationRecord(
      quickFitBand = when {
        finalScore >= HIGH_FIT_THRESHOLD -> "high"
        finalScore >= MEDIUM_FIT_THRESHOLD -> "medium"
        else -> "low"
      },
      fitRating = finalScore,
      verdict = finalVerdict,
    )
    val updated = cacheRepository.updatePostingEvaluation(postingId, evalRecord) ?: p.copy(evaluation = evalRecord)
    call.respondText(
      SkillToolJson.encodeToString(
        ScrapePostingRankResponse(
          posting = updated,
          deterministicScore = rankResult.overall,
          verdict = finalVerdict,
          aiEvaluation = aiResponse,
        ),
      ),
      ContentType.Application.Json,
    )
  }
}

private suspend fun evaluateAiRanking(
  posting: ScrapedPostingRecord,
  text: String,
  rankResult: dev.fnc314.aijobtracker.backend.ranking.RankResult,
  weights: dev.fnc314.aijobtracker.backend.ranking.ScoringWeights,
  appliedToId: String,
): AiRankingResponse = ApplyPipelineCoordinator.evaluateWithAi(
  request = AiRankingRequest(
    postingText = text,
    company = posting.company.name,
    title = posting.role.title,
    deterministicScore = rankResult.overall,
    strengths = rankResult.strengths,
    gaps = rankResult.gaps,
    dealBreakers = rankResult.dealBreakers,
    scoringWeights = weights,
  ),
  applicationId = appliedToId.takeIf { it.isNotBlank() },
)

private suspend fun handlePostingApply(call: ApplicationCall, cacheRepository: ScrapeCacheRepository) {
  BackendRouteErrors.executeRoute(call) {
    val postingId = call.parameters["postingId"].orEmpty()
    val entry = cacheRepository.getPosting(postingId)
    if (entry == null) {
      call.respondNotFound("Scraped posting '$postingId' not found.")
      return@executeRoute
    }
    val body = call.receiveText()
    val applyReq = if (body.isBlank()) {
      ScrapePostingApplyRequest()
    } else {
      SkillToolJson.decodeFromString(ScrapePostingApplyRequest.serializer(), body)
    }

    val p = entry.posting
    val canonicalUrl = p.links.canonicalApply.ifBlank { p.links.source }
    val eval = ApplyPipelineCoordinator.evaluateDeterministic(
      url = canonicalUrl.takeIf { it.isNotBlank() },
      rawText = p.description.takeIf { it.isNotBlank() } ?: "${p.role.title} at ${p.company.name}\n${p.location.raw}",
      companyOverride = applyReq.companyOverride ?: p.company.name,
      roleOverride = applyReq.roleOverride ?: p.role.title,
      providedApplicationId = entry.appliedToId.takeIf { it.isNotBlank() },
      persistToRemote = applyReq.persist,
      resolution = DuplicateResolution.MERGE,
    )
    cacheRepository.markPostingApplied(postingId, eval.applicationId)
    call.respondText(
      SkillToolJson.encodeToString(
        ScrapePostingApplyResponse(
          applicationId = eval.applicationId,
          canonicalApplyUrl = canonicalUrl,
          deterministicEvaluation = eval,
          persisted = eval.persisted,
        ),
      ),
      ContentType.Application.Json,
    )
  }
}

private suspend fun handlePatchPostingStatus(call: ApplicationCall, cacheRepository: ScrapeCacheRepository) {
  BackendRouteErrors.executeRoute(call) {
    val postingId = call.parameters["postingId"].orEmpty()
    val body = call.receiveText()
    val req = SkillToolJson.decodeFromString(ScrapePostingStatusPatchRequest.serializer(), body)
    val status = ScrapedPostingStatus.entries.firstOrNull { entry ->
      entry != ScrapedPostingStatus.UNRECOGNIZED &&
        entry != ScrapedPostingStatus.SCRAPED_POSTING_STATUS_UNSPECIFIED &&
        (entry.name.equals(req.status, ignoreCase = true) || entry.wireKey.equals(req.status, ignoreCase = true))
    }
    if (status == null) {
      val err = SkillToolErrorRecord(
        error = "Unknown posting status '${req.status}'. Expected NEW, REVIEWED, REJECTED, APPLIED, or IGNORED.",
        code = "INVALID_STATUS",
      )
      call.respondText(SkillToolJson.encodeToString(err), ContentType.Application.Json, HttpStatusCode.BadRequest)
      return@executeRoute
    }
    val updated = if (
      status == ScrapedPostingStatus.SCRAPED_POSTING_STATUS_APPLIED &&
      !req.appliedToId.isNullOrBlank()
    ) {
      cacheRepository.markPostingApplied(postingId, req.appliedToId.trim())
    } else {
      cacheRepository.updatePostingStatus(postingId, status, req.rejectionReason)
    }
    if (updated == null) {
      call.respondNotFound("Scraped posting '$postingId' not found.")
      return@executeRoute
    }
    call.respondText(SkillToolJson.encodeToString(updated), ContentType.Application.Json)
  }
}

private suspend fun resolveRequestedPortals(call: ApplicationCall, rawPortals: List<String>): Set<SkillId.Search>? {
  val cleaned = rawPortals.map { it.trim() }.filter { it.isNotEmpty() }
  if (cleaned.isEmpty()) {
    return null
  }
  val resolved = LinkedHashSet<SkillId.Search>()
  for (raw in cleaned) {
    val parsed = SkillId.Search.fromSlugOrNull(raw)
    if (parsed == null) {
      val err = SkillToolErrorRecord(
        error = "Unknown portal identifier '$raw'.",
        code = "UNKNOWN_PORTAL",
      )
      call.respondText(SkillToolJson.encodeToString(err), ContentType.Application.Json, HttpStatusCode.BadRequest)
      return null
    }
    resolved.add(parsed)
  }
  return resolved
}

private suspend fun ApplicationCall.respondNotFound(message: String) {
  val err = SkillToolErrorRecord(error = message, code = "NOT_FOUND")
  respondText(SkillToolJson.encodeToString(err), ContentType.Application.Json, HttpStatusCode.NotFound)
}
