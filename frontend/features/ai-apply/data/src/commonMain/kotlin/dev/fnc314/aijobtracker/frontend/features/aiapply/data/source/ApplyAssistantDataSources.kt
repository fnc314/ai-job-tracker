package dev.fnc314.aijobtracker.frontend.features.aiapply.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.model.ApplyArtifactJobState
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.model.ApplyEvaluationResult
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.model.ApplySessionState
import kotlinx.coroutines.flow.Flow

/** Local data source for persisting and observing AI apply assistant sessions. */
internal interface LocalApplyAssistantDataSource {
  /** Observes the most recently updated apply session. */
  fun observeLatestSession(): Flow<ApplySessionState?>

  /** Returns the most recently updated apply session, or `null` if none exists. */
  suspend fun getLatestSession(): ApplySessionState?

  /** Returns the apply session matching [sessionId], or `null` if not found. */
  suspend fun getSession(sessionId: String): ApplySessionState?

  /** Persists [session] and its associated messages locally. */
  suspend fun saveSession(session: ApplySessionState)

  /** Clears all locally cached apply sessions and messages. */
  suspend fun clearSessions()
}

/** Network data source for deterministic evaluation, AI ranking refinement, and artifact jobs. */
internal interface NetworkApplyAssistantDataSource {
  /** Evaluates a job posting deterministically from [url], [text], [company], and [role]. */
  suspend fun evaluateDeterministic(
    url: String?,
    text: String?,
    company: String?,
    role: String?,
  ): NetworkDeterministicResult

  /** Refines a deterministic evaluation using AI ranking for the given posting context. */
  suspend fun refineWithAi(
    applicationId: String,
    postingText: String,
    company: String,
    role: String,
    deterministicScore: Int,
    strengths: List<String>,
    gaps: List<String>,
    dealBreakers: List<String>,
  ): NetworkAiRankingResult

  /** Starts an asynchronous tailored CV and cover letter artifact generation job. */
  suspend fun startArtifactJob(
    applicationId: String,
    company: String,
    role: String,
    postingText: String,
  ): ApplyArtifactJobState

  /** Fetches the current state of the artifact job identified by [jobId], if available. */
  suspend fun getArtifactJob(jobId: String): ApplyArtifactJobState?
}

/** Remote Firestore data source for observing artifact jobs and syncing application status. */
internal interface RemoteApplyAssistantDataSource {
  /** Observes remote updates for the artifact generation job identified by [jobId]. */
  fun observeArtifactJob(jobId: String): Flow<ApplyArtifactJobState?>

  /** Synchronizes application metadata, status, and optional draft artifact records remotely. */
  suspend fun syncApplicationStatus(
    applicationId: String,
    company: String,
    role: String,
    status: TrackerStatus,
    fitRating: Int?,
    jobUrl: String?,
    note: String,
    evaluation: ApplyEvaluationResult? = null,
    artifactJob: ApplyArtifactJobState? = null,
  )
}

/** Deterministic job posting evaluation response returned by the network data source. */
internal data class NetworkDeterministicResult(
  /** Canonical application document identifier. */
  internal val applicationId: String,
  /** Resolved company name. */
  internal val company: String,
  /** Resolved target role title. */
  internal val role: String,
  /** Deterministic fit score on a 0–100 scale. */
  internal val score: Int,
  /** Categorical fit verdict label. */
  internal val verdict: String,
  /** Matched candidate strengths identified in the posting. */
  internal val strengths: List<String>,
  /** Identified skill or experience gaps. */
  internal val gaps: List<String>,
  /** Detected deal-breakers in the posting. */
  internal val dealBreakers: List<String>,
  /** Extracted plain-text posting content. */
  internal val extractedText: String = "",
  /** Whether the backend already persisted the application record. */
  internal val persisted: Boolean = false,
  /** Whether the posting was blocked for manual review instead of auto-persisting. */
  internal val blockedForReview: Boolean = false,
)

/** AI-refined ranking response returned by the network data source. */
internal data class NetworkAiRankingResult(
  /** Refined fit score on a 0–100 scale. */
  internal val score: Int,
  /** Refined categorical fit verdict label. */
  internal val verdict: String,
  /** Narrative rationale explaining the AI calibration. */
  internal val aiRationale: String,
  /** Refined list of candidate strengths. */
  internal val strengths: List<String>,
  /** Refined list of skill or experience gaps. */
  internal val gaps: List<String>,
  /** Refined list of deal-breakers. */
  internal val dealBreakers: List<String>,
)
