package dev.fnc314.aijobtracker.backend.routes

import com.google.cloud.Timestamp
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.backend.ai.client.AiClientFactory
import dev.fnc314.aijobtracker.backend.ai.client.AiRankingRequest
import dev.fnc314.aijobtracker.backend.ai.client.AiRankingResponse
import dev.fnc314.aijobtracker.backend.ai.client.AiRankingService
import dev.fnc314.aijobtracker.backend.ai.client.ArtifactDraftingService
import dev.fnc314.aijobtracker.backend.compilation.DocumentCompilerService
import dev.fnc314.aijobtracker.backend.ranking.RankResult
import dev.fnc314.aijobtracker.backend.ranking.RankScorer
import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import dev.fnc314.aijobtracker.backend.service.ScoringConfigRepository
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import kotlinx.serialization.Serializable
import java.io.File
import java.time.LocalDate
import java.util.UUID

/**
 * Response payload returned by `POST /applications/apply` for Tier 1 deterministic evaluation.
 */
@Serializable
public data class DeterministicApplyResponse(
  /** Canonical application identifier if generated or supplied. */
  public val applicationId: String,
  /** Normalized target company name. */
  public val company: String,
  /** Target job role title. */
  public val role: String,
  /** Overall deterministic fit score (0..100). */
  public val score: Int,
  /** Qualitative fit verdict from RankScorer. */
  public val verdict: String,
  /** False because this is the Tier 1 deterministic score. */
  public val isAiEvaluated: Boolean = false,
  /** Identified candidate strengths. */
  public val strengths: List<String>,
  /** Identified skill or experience gaps. */
  public val gaps: List<String>,
  /** Identified disqualifiers. */
  public val dealBreakers: List<String>,
  /** Location evaluation summary. */
  public val locationVerdict: String = "",
  /** Full deterministic RankResult breakdown. */
  public val rankResult: RankResult,
  /** Extracted and massaged job description text for downstream AI calibration and drafting. */
  public val postingText: String = "",
  /** True when the record was persisted to Firestore as RANKED. */
  public val persisted: Boolean = false,
  /** True when Gate 0 found similar records and halted before any write; user must resolve. */
  public val blockedForReview: Boolean = false,
  /** Existing applications that collide with this posting. */
  public val similarApplications: List<SimilarApplicationSummary> = emptyList(),
)

/**
 * A pre-existing application that Gate 0 considers identical or similar to an incoming posting.
 *
 * @property applicationId Existing application document identifier.
 * @property role Existing role title on the application record.
 * @property status Current lifecycle status of the existing application.
 * @property score Computed similarity score in `0.0..1.0`.
 * @property reason Human-readable explanation of why the record collided.
 */
@Serializable
public data class SimilarApplicationSummary(
  public val applicationId: String,
  public val role: String,
  public val status: String,
  public val score: Double,
  public val reason: String,
)

/** User decision for a Gate 0 collision. */
public enum class DuplicateResolution {
  /** Treat as the existing record (re-post / URL update); never creates a new document. */
  MERGE,

  /** A distinct opening; creates a new document (suffixing the id if it collides). */
  NEW,

  /** Duplicate; stop without writing. */
  SKIP,
}

/**
 * Immediate HTTP 202 response returned when an asynchronous artifact job is accepted.
 */
@Serializable
public data class ArtifactJobAcceptedResponse(
  /** Unique job identifier used to track progress in `artifact_jobs/{jobId}`. */
  public val jobId: String,
  /** Current application/job lifecycle status (DRAFTING). */
  public val status: String,
  /** Associated application identifier in Firestore. */
  public val applicationId: String,
)

/**
 * Snapshot state of an asynchronous artifact generation job.
 */
@Serializable
public data class ArtifactJobSnapshot(
  /** Unique job identifier. */
  public val jobId: String,
  /** Associated application identifier in Firestore. */
  public val applicationId: String,
  /** Current job status: PENDING, IN_PROGRESS, SUCCESS, or FAILED. */
  public val status: String,
  /** Generated CV artifact identifier when ready. */
  public val cvArtifactId: String? = null,
  /** Path or URL to compiled CV PDF or source when ready. */
  public val cvPdfUrl: String? = null,
  /** Generated cover letter artifact identifier when ready. */
  public val coverLetterArtifactId: String? = null,
  /** Path or URL to compiled cover letter PDF or source when ready. */
  public val coverLetterPdfUrl: String? = null,
  /** Generated fit evaluation outcome artifact identifier when ready. */
  public val outcomeArtifactId: String? = null,
  /** Path or URL to fit evaluation outcome.md when ready. */
  public val outcomeUrl: String? = null,
  /** Error message when job status is FAILED. */
  public val error: String? = null,
  /** ISO-8601 timestamp of the latest update. */
  public val updatedAt: String,
)

/**
 * Structured metadata and massaged posting content extracted from a job posting URL or raw text.
 */
public data class ParsedPostingData(
  /** Extracted employer name, if discovered. */
  public val company: String? = null,
  /** Extracted job title / role, if discovered. */
  public val role: String? = null,
  /** Extracted job location string, if discovered. */
  public val location: String? = null,
  /** Extracted company LinkedIn profile URL, if discovered. */
  public val companyLinkedinUrl: String? = null,
  /** Extracted company website URL hint for Hunter.io enrichment, if discovered. */
  public val companyWebsite: String? = null,
  /** Cleaned, normalized posting text ready for ranking, AI calibration, and artifact drafting. */
  public val postingText: String = "",
)

/**
 * Centralized pipeline coordinator shared by Ktor HTTP routes and CLI commands for
 * URL scraping, Hunter.io company enrichment, deterministic + AI fit ranking, and artifact generation.
 */
public object ApplyPipelineCoordinator {
  /** Root directory where generated CV, cover letter, and outcome artifacts are written. */
  internal var artifactsRootDir: File = File("job-applications")

  /** Lookup strategy returning the current application status by ID for immutability checks. */
  internal var applicationStatusLookup: (String) -> String? = ArtifactJobRunner::fetchApplicationStatus

  /** Repository supplying dynamic scoring weights for deterministic and AI evaluation. */
  internal var scoringConfigRepository: ScoringConfigRepository = ScoringConfigRepository()

  /** Verifies that [applicationId] is not locked in a post-submission status before writing artifacts. */
  internal fun assertMutableForSubmissionArtifacts(applicationId: String, persistToRemote: Boolean): Unit =
    ArtifactJobRunner.assertMutableForSubmissionArtifacts(applicationId, persistToRemote)

  /** Resolves [rawUrl] to the most fetch-friendly URL (e.g., LinkedIn guest job posting endpoint). */
  internal fun resolveFetchUrl(rawUrl: String): String = PostingHtmlParser.resolveFetchUrl(rawUrl)

  /**
   * Resolves clean posting text from raw text or by fetching & parsing a remote URL.
   */
  public fun fetchPostingTextIfUrl(url: String?, rawText: String?): String =
    fetchAndParsePosting(url, rawText).postingText

  /**
   * Visits a job posting URL (or parses raw text) and extracts structured company, role, location,
   * social/website links, and clean posting copy.
   */
  public fun fetchAndParsePosting(url: String?, rawText: String?): ParsedPostingData =
    PostingHtmlParser.fetchAndParsePosting(url, rawText)

  /** Extracts structured company, role, location, and clean body copy from raw [html] and [originalUrl]. */
  internal fun parsePostingHtml(html: String, originalUrl: String): ParsedPostingData =
    PostingHtmlParser.parsePostingHtml(html, originalUrl)

  /**
   * Runs deterministic Tier 1 fit evaluation from a URL or raw posting text, performing
   * centralized HTML parsing, Hunter.io company enrichment, and Firestore persistence.
   */
  public fun evaluateDeterministic(
    url: String?,
    rawText: String?,
    companyOverride: String?,
    roleOverride: String?,
    providedApplicationId: String?,
    persistToRemote: Boolean,
    resolution: DuplicateResolution? = null,
  ): DeterministicApplyResponse {
    val parsed = fetchAndParsePosting(url, rawText)
    val initialEval = RankScorer.evaluate(parsed.postingText)
    val initialCompany = companyOverride?.takeIf { it.isNotBlank() }
      ?: parsed.company?.takeIf { it.isNotBlank() }
      ?: initialEval.company.ifBlank { "Target Company" }
    val role = roleOverride?.takeIf { it.isNotBlank() }
      ?: parsed.role?.takeIf { it.isNotBlank() }
      ?: initialEval.role.ifBlank { "Software Engineer" }

    val enrichedCompanyData = enrichCompanyIfNeeded(persistToRemote, initialCompany, parsed)
    val company = companyOverride?.takeIf { it.isNotBlank() }
      ?: (enrichedCompanyData["name"] as? String)?.takeIf { it.isNotBlank() }
      ?: initialCompany

    val activeWeights = runCatching { scoringConfigRepository.getScoringConfig().weights }.getOrDefault(
      ScoringWeights.DEFAULT,
    )
    val evaluated = RankScorer.evaluate(buildScoringInput(company, role, parsed, enrichedCompanyData), activeWeights)
    val proposedId = providedApplicationId?.takeIf { it.isNotBlank() } ?: DocumentIdGenerator.documentId(company, role)
    val gateResult = resolveGateZeroCollision(
      company = company,
      role = role,
      url = url,
      proposedId = proposedId,
      providedApplicationId = providedApplicationId,
      persistToRemote = persistToRemote,
      resolution = resolution,
    )
    val persisted = persistIfAllowed(
      persistToRemote,
      gateResult.blocked,
      gateResult.applicationId,
      company,
      role,
      url,
      parsed.location,
      evaluated,
    )
    return buildDeterministicResponse(
      gateResult.applicationId,
      company,
      role,
      evaluated,
      parsed.postingText,
      persisted,
      gateResult,
    )
  }

  private fun enrichCompanyIfNeeded(
    persistToRemote: Boolean,
    initialCompany: String,
    parsed: ParsedPostingData,
  ): Map<String, Any?> {
    if (!persistToRemote || initialCompany == "Target Company") {
      return emptyMap()
    }
    return runCatching {
      BackendService.ensureCompanyEnriched(
        companyName = initialCompany,
        websiteHint = parsed.companyWebsite,
        linkedinUrlHint = parsed.companyLinkedinUrl,
      )
    }.getOrDefault(emptyMap())
  }

  private fun buildScoringInput(
    company: String,
    role: String,
    parsed: ParsedPostingData,
    enrichedCompanyData: Map<String, Any?>,
  ): String {
    val hunterSectorContext = listOfNotNull(
      enrichedCompanyData["sector"] as? String,
      enrichedCompanyData["subIndustry"] as? String,
      (enrichedCompanyData["metadata"] as? Map<*, *>)?.get("hunterIndustry") as? String,
    ).distinct().joinToString(" ")

    return buildString {
      if (role != "Software Engineer" || company != "Target Company") {
        appendLine("$role at $company")
      }
      if (!parsed.location.isNullOrBlank()) {
        appendLine("Location: ${parsed.location}")
      }
      if (hunterSectorContext.isNotBlank()) {
        appendLine("Company Sector: $hunterSectorContext")
      }
      if (parsed.postingText.isNotBlank()) {
        append(parsed.postingText)
      }
    }.trim()
  }

  private fun resolveGateZeroCollision(
    company: String,
    role: String,
    url: String?,
    proposedId: String,
    providedApplicationId: String?,
    persistToRemote: Boolean,
    resolution: DuplicateResolution?,
  ): GateZeroResult {
    val similar = if (persistToRemote && providedApplicationId.isNullOrBlank()) {
      runCatching { RankedApplicationStore.findSimilarApplications(company, role, url) }.getOrDefault(emptyList())
    } else {
      emptyList()
    }
    if (similar.isEmpty()) {
      return GateZeroResult(applicationId = proposedId, blocked = false, similar = emptyList())
    }

    return when (resolution) {
      null, DuplicateResolution.SKIP -> {
        GateZeroResult(applicationId = proposedId, blocked = true, similar = similar)
      }

      DuplicateResolution.MERGE -> {
        GateZeroResult(
          applicationId = similar.first().candidate.id,
          blocked = false,
          similar = similar,
        )
      }

      DuplicateResolution.NEW -> {
        val nextId = if (similar.any {
            it.candidate.id == proposedId
          }
        ) {
          "$proposedId--${LocalDate.now()}"
        } else {
          proposedId
        }
        GateZeroResult(applicationId = nextId, blocked = false, similar = similar)
      }
    }
  }

  private fun persistIfAllowed(
    persistToRemote: Boolean,
    blocked: Boolean,
    applicationId: String,
    company: String,
    role: String,
    url: String?,
    location: String?,
    evaluated: RankResult,
  ): Boolean {
    if (!persistToRemote || blocked) {
      return false
    }
    return runCatching {
      RankedApplicationStore.persistRankedApplication(
        applicationId = applicationId,
        company = company,
        role = role,
        url = url,
        location = location,
        result = evaluated,
      )
    }.isSuccess
  }

  private fun buildDeterministicResponse(
    applicationId: String,
    company: String,
    role: String,
    evaluated: RankResult,
    postingText: String,
    persisted: Boolean,
    gateResult: GateZeroResult,
  ): DeterministicApplyResponse = DeterministicApplyResponse(
    applicationId = applicationId,
    company = company,
    role = role,
    score = evaluated.overall,
    verdict = evaluated.verdict,
    isAiEvaluated = false,
    strengths = evaluated.strengths,
    gaps = evaluated.gaps,
    dealBreakers = evaluated.dealBreakers,
    locationVerdict = evaluated.locationVerdict,
    rankResult = evaluated.copy(company = company, role = role),
    postingText = postingText,
    persisted = persisted,
    blockedForReview = gateResult.blocked,
    similarApplications = gateResult.similar.map {
      SimilarApplicationSummary(
        applicationId = it.candidate.id,
        role = it.candidate.role,
        status = it.candidate.status,
        score = it.score,
        reason = it.reason,
      )
    },
  )

  /**
   * Runs Tier 2 AI semantic ranking calibration and updates Firestore fit metadata.
   */
  public suspend fun evaluateWithAi(
    request: AiRankingRequest,
    applicationId: String?,
    aiRankingService: AiRankingService = AiClientFactory.createAiRankingService(),
  ): AiRankingResponse {
    val aiResponse = aiRankingService(request).getOrThrow()
    if (!applicationId.isNullOrBlank()) {
      val _ = runCatching {
        val db = BackendService.remoteDatabase
        db.collection("applications").document(applicationId).set(
          mapOf(
            "fitRating" to aiResponse.score,
            "fitEvaluation" to mapOf(
              "score" to aiResponse.score,
              "verdict" to aiResponse.verdict,
              "aiRationale" to aiResponse.aiRationale,
              "isAiEvaluated" to true,
            ),
            "updatedAt" to Timestamp.now(),
          ),
          SetOptions.merge(),
        ).get()
      }
    }
    return aiResponse
  }

  /**
   * Starts asynchronous tailored CV, cover letter, and outcome artifact drafting.
   */
  public fun startArtifactGenerationJob(
    applicationId: String,
    company: String,
    role: String,
    postingText: String,
    draftingService: ArtifactDraftingService = AiClientFactory.createArtifactDraftingService(),
    compilerService: DocumentCompilerService = DocumentCompilerService(),
    persistToRemote: Boolean = true,
    outputRootDir: File = artifactsRootDir,
  ): ArtifactJobAcceptedResponse = ArtifactJobRunner.startArtifactGenerationJob(
    applicationId = applicationId,
    company = company,
    role = role,
    postingText = postingText,
    draftingService = draftingService,
    compilerService = compilerService,
    persistToRemote = persistToRemote,
    outputRootDir = outputRootDir,
  )

  /**
   * Executes tailored CV, cover letter, and outcome artifact generation synchronously and optionally persists to Firestore.
   */
  public suspend fun executeArtifactJob(
    jobId: String = "job_art_${UUID.randomUUID()}",
    applicationId: String,
    company: String,
    role: String,
    postingText: String,
    draftingService: ArtifactDraftingService = AiClientFactory.createArtifactDraftingService(),
    compilerService: DocumentCompilerService = DocumentCompilerService(),
    persistToRemote: Boolean = true,
    outputRootDir: File = artifactsRootDir,
  ): ArtifactJobSnapshot = ArtifactJobRunner.executeArtifactJob(
    ArtifactJobRunner.ArtifactExecutionParams(
      jobId = jobId,
      applicationId = applicationId,
      company = company,
      role = role,
      postingText = postingText,
      draftingService = draftingService,
      compilerService = compilerService,
      persistToRemote = persistToRemote,
      outputRootDir = outputRootDir,
    ),
  )

  /**
   * Retrieves the live or persisted snapshot for a background artifact drafting job.
   */
  public fun getJobSnapshot(jobId: String): ArtifactJobSnapshot? = ArtifactJobRunner.getJobSnapshot(jobId)

  /**
   * Transitions the application status to `SUBMITTED` and appends an `APPLY` event.
   */
  public fun markApplicationSubmitted(
    applicationId: String,
    note: String = "Application submitted via apply pipeline",
  ): Unit = RankedApplicationStore.markApplicationSubmitted(applicationId, note)

  /** Gate 0 duplicate check outcome carrying the resolved ID, block status, and matches. */
  private data class GateZeroResult(
    /** Resolved application identifier after applying duplicate resolution rules. */
    internal val applicationId: String,
    /** Whether persistence is halted pending explicit user duplicate resolution. */
    internal val blocked: Boolean,
    /** Existing similar applications discovered by Gate 0 matching. */
    internal val similar: List<PostingSimilarity.Match>,
  )
}
