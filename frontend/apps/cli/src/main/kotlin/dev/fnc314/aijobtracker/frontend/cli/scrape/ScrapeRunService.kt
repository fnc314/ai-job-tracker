package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import dev.fnc314.aijobtracker.backend.routes.ScrapeRunRequest
import dev.fnc314.aijobtracker.backend.routes.ScrapeRunResponse
import dev.fnc314.aijobtracker.backend.scraping.JobScraperService
import dev.fnc314.aijobtracker.backend.scraping.ScrapeOrchestrator
import dev.fnc314.aijobtracker.backend.scraping.ScrapeRequest
import dev.fnc314.aijobtracker.records.conventions.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.PortalHealthReportRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant

/**
 * Result of probing scrape portal health along with any skipped disabled portals.
 */
@Serializable
internal data class ScrapeHealthOutcome(
  /** Health reports returned by each probed portal. */
  internal val reports: List<PortalHealthReportRecord>,
  /** Portal slugs skipped because they are disabled in skill configuration. */
  internal val disabledPortals: List<String>,
)

private class BackendClientException(message: String) : IOException(message)

/** Resolved configuration and deduplication history prepared for a CLI scrape run. */
private data class PreparedScrapeRun(
  /** Normalized execution mode (`auto`, `local`, or `remote`). */
  internal val mode: String,
  /** Normalized non-blank query terms for the run. */
  internal val terms: List<String>,
  /** Enabled search portals selected for execution. */
  internal val portals: List<SkillId.Search>,
  /** Disabled portal slugs excluded from this run. */
  internal val disabledPortals: List<String>,
  /** Historical postings, seen jobs, and tracked applications for deduplication. */
  internal val history: ScrapeEligibilityHistory,
)

/** Outcome of executing local or remote portal searches together with any warnings. */
private data class SearchExecution(
  /** Aggregated scrape session response from local or remote execution. */
  internal val response: ScrapeRunResponse,
  /** Non-fatal warnings recorded during search execution or fallback. */
  internal val warnings: List<String> = emptyList(),
)

/**
 * Orchestrates CLI scrape execution across remote backend or local portals, eligibility filtering,
 * Hunter company enrichment, and current-run report persistence.
 */
internal class ScrapeRunService(
  private val projectRoot: File,
  private val companyMetadataEnricher: HunterCompanyMetadataEnricher = HunterCompanyMetadataEnricher.configured(),
) {
  private val httpClient: HttpClient = HttpClient.newBuilder()
    .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
    .build()

  /**
   * Executes a scrape run, filters eligible current-run postings, enriches company metadata,
   * and writes `reports/scrape-review.json`.
   */
  internal suspend fun run(
    mode: String,
    terms: List<String>,
    requestedPortals: List<String>,
    location: String,
    limit: Int,
    priority: String,
    saveSeen: Boolean,
  ): ScrapeRunReport {
    val prepared = prepareRun(mode, terms, requestedPortals, limit)
    val execution = executeSearch(prepared, location, limit, saveSeen)
    val eligibility = ScrapeReviewMerger.filterEligibleCurrentRun(execution.response.postings, prepared.history)
    val prioritizedEligibility = applyPriority(eligibility, priority)
    val enrichment = withContext(Dispatchers.IO) {
      companyMetadataEnricher.enrich(prioritizedEligibility.eligible)
    }
    val report = createReport(prepared, execution, eligibility, enrichment)
    withContext(Dispatchers.IO) {
      ScrapeRunReportWriter.write(report, File(projectRoot, DEFAULT_REPORT_PATH))
    }
    return report
  }

  private suspend fun prepareRun(
    mode: String,
    terms: List<String>,
    requestedPortals: List<String>,
    limit: Int,
  ): PreparedScrapeRun {
    require(limit in MIN_LIMIT..MAX_LIMIT) { "Limit must be between $MIN_LIMIT and $MAX_LIMIT." }
    val normalizedMode = mode.trim().lowercase()
    require(normalizedMode in EXECUTION_MODES) { "Mode must be one of: ${EXECUTION_MODES.joinToString()}" }
    val selectedPortals = resolvePortals(requestedPortals)
    val disabledPortals = if (requestedPortals.isEmpty()) {
      selectedPortals.filter(
        ::isDisabled,
      ).map { it.slug }
    } else {
      emptyList()
    }
    val enabledPortals = selectedPortals.filterNot { it.slug in disabledPortals }
    require(enabledPortals.isNotEmpty()) { "No enabled search portals are available for this run." }
    val normalizedTerms = terms.map(String::trim).filter(String::isNotBlank).ifEmpty { DEFAULT_SCRAPE_QUERY_TERMS }
    require(normalizedTerms.size <= MAX_QUERY_COUNT) {
      "At most $MAX_QUERY_COUNT search queries are allowed per run."
    }
    val history = withContext(Dispatchers.IO) {
      ScrapeReviewService(projectRoot).loadEligibilityHistory()
    }
    return PreparedScrapeRun(normalizedMode, normalizedTerms, enabledPortals, disabledPortals, history)
  }

  private suspend fun executeSearch(
    prepared: PreparedScrapeRun,
    location: String,
    limit: Int,
    saveSeen: Boolean,
  ): SearchExecution {
    if (prepared.mode == MODE_LOCAL) {
      return SearchExecution(executeLocal(prepared, location, limit))
    }
    val remoteUrl = System.getenv(BACKEND_URL_ENV).orEmpty().trim().trimEnd('/')
    if (remoteUrl.isEmpty()) {
      if (prepared.mode == MODE_REMOTE) {
        throwRemoteFailure("$BACKEND_URL_ENV is not set for --mode remote.")
      }
      return SearchExecution(
        response = executeLocal(prepared, location, limit),
        warnings = listOf("$BACKEND_URL_ENV is not set; used the local Kotlin portal pipeline."),
      )
    }
    return try {
      SearchExecution(
        response = withContext(Dispatchers.IO) {
          executeRemote(remoteUrl, prepared, location, limit, saveSeen)
        },
      )
    } catch (interrupted: InterruptedException) {
      Thread.currentThread().interrupt()
      throwInterrupted(interrupted)
    } catch (clientError: BackendClientException) {
      throwRemoteFailure(clientError.message ?: "Backend rejected the scrape request.", clientError)
    } catch (exception: IOException) {
      fallbackOrFail(prepared, location, limit, exception)
    } catch (exception: SerializationException) {
      fallbackOrFail(prepared, location, limit, exception)
    }
  }

  private suspend fun fallbackOrFail(
    prepared: PreparedScrapeRun,
    location: String,
    limit: Int,
    exception: Exception,
  ): SearchExecution {
    val details = exception.message ?: exception.javaClass.simpleName
    if (prepared.mode == MODE_REMOTE) {
      throwRemoteFailure("Remote scrape failed: $details", exception)
    }
    return SearchExecution(
      response = executeLocal(prepared, location, limit),
      warnings = listOf("Remote backend unavailable; used local portal search instead ($details)."),
    )
  }

  private fun throwRemoteFailure(message: String, cause: Throwable? = null): Nothing =
    throw IllegalStateException(message, cause)

  private fun throwInterrupted(interrupted: InterruptedException): Nothing =
    throw CancellationException("Remote scrape was interrupted.").apply { initCause(interrupted) }

  private fun applyPriority(eligibility: ScrapeEligibilityResult, priority: String): ScrapeEligibilityResult {
    val threshold = when (priority.trim().lowercase()) {
      "all" -> PRIORITY_ALL
      "high" -> HIGH_PRIORITY_THRESHOLD
      "medium" -> MEDIUM_PRIORITY_THRESHOLD
      else -> throw IllegalArgumentException("Priority must be one of: all, high, medium.")
    }
    if (threshold == PRIORITY_ALL) {
      return eligibility
    }
    return eligibility.copy(
      eligible = eligibility.eligible.filter { eligible ->
        (eligible.posting.evaluation?.fitRating ?: NO_FIT_RATING) >= threshold
      },
    )
  }

  private fun createReport(
    prepared: PreparedScrapeRun,
    execution: SearchExecution,
    eligibility: ScrapeEligibilityResult,
    enrichment: HunterEnrichmentResult,
  ): ScrapeRunReport = ScrapeRunReport(
    meta = ScrapeRunReportMeta(
      generatedAt = Instant.now().toString(),
      totalCount = enrichment.postings.size,
      openCount = enrichment.postings.count { it.availability == ScrapeAvailability.OPEN },
      unverifiedCount = enrichment.postings.count { it.availability == ScrapeAvailability.UNVERIFIED },
      excludedDuplicates = eligibility.excludedDuplicates,
      excludedClosed = eligibility.excludedClosed,
      excludedExpired = eligibility.excludedExpired,
    ),
    session = execution.response.session,
    postings = enrichment.postings,
    disabledPortals = prepared.disabledPortals,
    warnings = prepared.history.warnings + execution.warnings + enrichment.warnings,
  )

  /** Probes portal availability for [requestedPortals] (or all enabled portals when empty). */
  internal suspend fun checkHealth(requestedPortals: List<String>): ScrapeHealthOutcome {
    val selectedPortals = resolvePortals(requestedPortals)
    val disabledPortals = if (requestedPortals.isEmpty()) {
      selectedPortals.filter(::isDisabled).map { it.slug }
    } else {
      emptyList()
    }
    val enabledPortals = selectedPortals.filterNot { it.slug in disabledPortals }
    if (enabledPortals.isEmpty()) {
      return ScrapeHealthOutcome(emptyList(), disabledPortals)
    }
    val reports = JobScraperService.create().checkHealth(enabledPortals.toSet())
    return ScrapeHealthOutcome(reports, disabledPortals)
  }

  private suspend fun executeLocal(
    prepared: PreparedScrapeRun,
    location: String,
    limit: Int,
  ): ScrapeRunResponse {
    val history = prepared.history
    val existingUrls = (
      history.firestorePostings.map { it.url.ifBlank { it.normalizedUrl } } +
        history.seenEntries.map { it.url.ifBlank { it.key } }
      )
      .map(ScrapeReviewMerger::normalizeUrl)
      .filter(String::isNotBlank)
      .toSet()
    val existingDedupKeys = (
      history.firestorePostings.map { ScrapeReviewMerger.dedupKey(it.company, it.title) } +
        history.seenEntries.map { ScrapeReviewMerger.dedupKey(it.company, it.title) }
      )
      .filter(String::isNotBlank)
      .toSet()
    val existingApplications = history.applications.map { application ->
      PostingSimilarity.Candidate(
        id = application.id,
        companyId = application.companyId.ifBlank { DocumentIdGenerator.slug(application.company) },
        role = application.role,
        jobUrl = application.jobUrl,
        status = application.status,
      )
    }
    val execution = ScrapeOrchestrator(JobScraperService.create()).execute(
      ScrapeRequest(
        terms = prepared.terms,
        location = location,
        portals = prepared.portals.toSet(),
        limit = limit,
        weights = ScoringWeights.DEFAULT,
        existingUrls = existingUrls,
        existingDedupKeys = existingDedupKeys,
        existingApplications = existingApplications,
      ),
    )
    return ScrapeRunResponse(
      session = execution.session,
      postings = execution.postings,
      newPostingsCount = execution.newPostings.size,
      duplicateCount = execution.duplicatePostings.size,
    )
  }

  private fun executeRemote(
    backendUrl: String,
    prepared: PreparedScrapeRun,
    location: String,
    limit: Int,
    saveSeen: Boolean,
  ): ScrapeRunResponse {
    val payload = ScrapeRunRequest(
      terms = prepared.terms,
      location = location,
      searches = prepared.portals.map { it.slug },
      limit = limit,
      saveSeen = saveSeen,
    )
    val requestBuilder = HttpRequest.newBuilder(URI.create("$backendUrl/skills/scrape/run"))
      .timeout(Duration.ofMinutes(REMOTE_TIMEOUT_MINUTES))
      .header("Content-Type", "application/json")
      .header("Accept", "application/json")
      .POST(HttpRequest.BodyPublishers.ofString(SkillToolJson.encodeToString(payload)))
    System.getenv(API_KEY_ENV)?.takeIf(String::isNotBlank)?.let { requestBuilder.header("X-Api-Key", it) }
    val response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString())
    if (response.statusCode() !in HTTP_SUCCESS_RANGE) {
      val message = "Backend returned HTTP ${response.statusCode()}: ${response.body().take(MAX_ERROR_LENGTH)}"
      if (response.statusCode() in HTTP_CLIENT_ERROR_RANGE) {
        throw BackendClientException(message)
      }
      throw IOException(message)
    }
    return SkillToolJson.decodeFromString(response.body())
  }

  private fun resolvePortals(requestedPortals: List<String>): List<SkillId.Search> {
    if (requestedPortals.isEmpty()) {
      return SkillId.Search.entries
    }
    return requestedPortals.map { raw ->
      SkillId.Search.fromSlugOrNull(raw)
        ?: throw IllegalArgumentException("Unknown portal '$raw'.")
    }.distinct()
  }

  private fun isDisabled(portal: SkillId.Search): Boolean {
    val skillFile = File(projectRoot, ".agents/skills/${portal.slug}/SKILL.md")
    if (!skillFile.isFile) {
      return false
    }
    return DISABLED_PORTAL_PATTERN.containsMatchIn(skillFile.readText())
  }

  private companion object {
    private const val API_KEY_ENV = "JOB_TRACKER_API_KEY"
    private const val BACKEND_URL_ENV = "JOB_TRACKER_BACKEND_URL"
    private const val CONNECT_TIMEOUT_SECONDS = 5L
    private const val DEFAULT_REPORT_PATH = "reports/scrape-review.json"
    private const val HIGH_PRIORITY_THRESHOLD = 70
    private const val MAX_ERROR_LENGTH = 500
    private const val MAX_LIMIT = 20
    private val MAX_QUERY_COUNT = DEFAULT_SCRAPE_QUERY_TERMS.size
    private const val MEDIUM_PRIORITY_THRESHOLD = 45
    private const val MIN_LIMIT = 1
    private const val MODE_LOCAL = "local"
    private const val MODE_REMOTE = "remote"
    private const val NO_FIT_RATING = -1
    private const val PRIORITY_ALL = 0
    private const val REMOTE_TIMEOUT_MINUTES = 3L
    private val EXECUTION_MODES = setOf("auto", MODE_LOCAL, MODE_REMOTE)
    private val HTTP_SUCCESS_RANGE = 200..299
    private val HTTP_CLIENT_ERROR_RANGE = 400..499
    private val DISABLED_PORTAL_PATTERN = Regex("(?m)^enabled:\\s*false\\b")
  }
}
