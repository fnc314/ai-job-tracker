package dev.fnc314.aijobtracker.backend.routes

import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import dev.fnc314.aijobtracker.backend.scraping.ScrapeExecutionResult
import dev.fnc314.aijobtracker.backend.scraping.ScrapeOrchestrator
import dev.fnc314.aijobtracker.backend.scraping.ScrapeRequest
import dev.fnc314.aijobtracker.backend.service.KnownScrapeDedupState
import dev.fnc314.aijobtracker.backend.service.NotificationDispatchService
import dev.fnc314.aijobtracker.backend.service.ScoringConfigRepository
import dev.fnc314.aijobtracker.backend.service.ScrapeCacheRepository
import dev.fnc314.aijobtracker.records.TopLevelDestination
import dev.fnc314.aijobtracker.records.TrackerNotificationPayload
import dev.fnc314.aijobtracker.records.parser.SkillId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Owns asynchronous scrape execution and publishes immutable progress snapshots to memory and Firestore.
 */
internal class ScrapeJobRunner(
  private val backgroundScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
  private val snapshotWriter: (ScrapeJobSnapshot) -> Unit = ::writeScrapeJobDocument,
  private val snapshotReader: (String) -> ScrapeJobSnapshot? = ::readScrapeJobDocument,
  private val completionNotifier: (ScrapeJobSnapshot) -> Unit = ::dispatchScrapeCompletion,
) {
  private val jobs = ConcurrentHashMap<String, ScrapeJobSnapshot>()
  private val snapshotLock = Any()

  /** Launches an asynchronous multi-portal scrape job and returns its initial `IN_PROGRESS` snapshot. */
  internal fun startScrapeJob(
    request: ScrapeRunRequest,
    portals: Set<SkillId.Search>?,
    requestedPortals: List<SkillId.Search>,
    orchestrator: ScrapeOrchestrator,
    cacheRepository: ScrapeCacheRepository,
    scoringConfigRepository: ScoringConfigRepository,
  ): ScrapeJobSnapshot {
    val terms = request.terms.ifEmpty {
      listOfNotNull(request.query.takeIf { it.isNotBlank() })
    }.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("") }
    val initialSnapshot = ScrapeJobSnapshot(
      jobId = "job_scrape_${UUID.randomUUID()}",
      status = "IN_PROGRESS",
      portals = requestedPortals.associate { portal ->
        portal.slug to ScrapePortalJobProgress(
          status = "PENDING",
          completedQueries = 0,
          totalQueries = terms.size,
        )
      },
      updatedAt = Instant.now().toString(),
    )

    synchronized(snapshotLock) {
      jobs[initialSnapshot.jobId] = initialSnapshot
    }

    backgroundScope.launch {
      persistSnapshot(initialSnapshot)
      executeScrapeJob(
        jobId = initialSnapshot.jobId,
        request = request,
        terms = terms,
        portals = portals,
        orchestrator = orchestrator,
        cacheRepository = cacheRepository,
        scoringConfigRepository = scoringConfigRepository,
      )
    }
    return initialSnapshot
  }

  /** Returns the latest in-memory or Firestore-persisted [ScrapeJobSnapshot] for [jobId], if present. */
  internal fun getJobSnapshot(jobId: String): ScrapeJobSnapshot? {
    jobs[jobId]?.let { return it }
    return try {
      snapshotReader(jobId)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      null
    }
  }

  private suspend fun executeScrapeJob(
    jobId: String,
    request: ScrapeRunRequest,
    terms: List<String>,
    portals: Set<SkillId.Search>?,
    orchestrator: ScrapeOrchestrator,
    cacheRepository: ScrapeCacheRepository,
    scoringConfigRepository: ScoringConfigRepository,
  ) {
    try {
      val result = executeScrape(
        jobId,
        request,
        terms,
        portals,
        orchestrator,
        cacheRepository,
        scoringConfigRepository,
      )
      saveScrapeResult(request.saveSeen, result, cacheRepository)
      completeScrapeJob(jobId, result)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (error: IllegalStateException) {
      failScrapeJob(jobId, error)
    } catch (error: IllegalArgumentException) {
      failScrapeJob(jobId, error)
    } catch (error: java.io.IOException) {
      failScrapeJob(jobId, error)
    }
  }

  private suspend fun executeScrape(
    jobId: String,
    request: ScrapeRunRequest,
    terms: List<String>,
    portals: Set<SkillId.Search>?,
    orchestrator: ScrapeOrchestrator,
    cacheRepository: ScrapeCacheRepository,
    scoringConfigRepository: ScoringConfigRepository,
  ): ScrapeExecutionResult {
    val dedupState = loadKnownDedupState(cacheRepository)
    val weights = loadScoringWeights(scoringConfigRepository)
    return orchestrator.execute(
      request = ScrapeRequest(
        terms = terms,
        location = request.location,
        portals = portals,
        includeRemote = request.includeRemote,
        targets = request.targets,
        limit = request.limit,
        weights = weights,
        existingUrls = dedupState.existingUrls,
        existingDedupKeys = dedupState.existingDedupKeys,
        existingApplications = dedupState.existingApplications,
      ),
      onPortalQueryComplete = { portalId, error ->
        recordPortalQueryComplete(jobId, portalId, terms.size, error)
      },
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

  private suspend fun saveScrapeResult(
    saveSeen: Boolean,
    result: ScrapeExecutionResult,
    cacheRepository: ScrapeCacheRepository,
  ) {
    if (saveSeen) {
      cacheRepository.saveSession(result.session)
      cacheRepository.upsertPostings(result.session.sessionId, result.postings)
    }
  }

  private fun completeScrapeJob(jobId: String, result: ScrapeExecutionResult) {
    val completedSnapshot = updateSnapshot(jobId) { current ->
      current.copy(
        status = "COMPLETED",
        portals = current.portals.mapValues { (portal, progress) ->
          val failure = result.session.portals.failed[portal]
          val succeeded = portal in result.session.portals.succeeded
          progress.copy(
            status = if (failure != null || !succeeded) {
              "FAILED"
            } else {
              "COMPLETED"
            },
            completedQueries = progress.totalQueries,
            error = failure ?: if (succeeded) {
              null
            } else {
              "Portal did not complete."
            },
          )
        },
        sessionId = result.session.sessionId,
        discoveredCount = result.postings.size,
        newPostingsCount = result.newPostings.size,
        duplicateCount = result.duplicatePostings.size,
        updatedAt = Instant.now().toString(),
      )
    }
    completedSnapshot?.let(::notifyScrapeCompletion)
  }

  private fun notifyScrapeCompletion(snapshot: ScrapeJobSnapshot) {
    try {
      completionNotifier(snapshot)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      // A notification outage must not turn a successfully completed scrape into a failed job.
    }
  }

  private fun failScrapeJob(jobId: String, error: Exception) {
    updateSnapshot(jobId) { current ->
      current.copy(
        status = "FAILED",
        portals = current.portals.mapValues { (_, progress) ->
          if (progress.status == "PENDING" || progress.status == "IN_PROGRESS") {
            progress.copy(status = "FAILED", error = progress.error ?: error.message)
          } else {
            progress
          }
        },
        error = error.message ?: "Scrape job failed.",
        updatedAt = Instant.now().toString(),
      )
    }
  }

  private fun recordPortalQueryComplete(
    jobId: String,
    portalId: SkillId.Search,
    totalQueries: Int,
    error: String?,
  ) {
    updateSnapshot(jobId) { current ->
      val previous = current.portals[portalId.slug]
        ?: ScrapePortalJobProgress(status = "PENDING", completedQueries = 0, totalQueries = totalQueries)
      val completedQueries = (previous.completedQueries + 1).coerceAtMost(totalQueries)
      val portalError = previous.error ?: error
      current.copy(
        portals = current.portals + (
          portalId.slug to previous.copy(
            status = when {
              completedQueries < totalQueries -> "IN_PROGRESS"
              portalError != null -> "FAILED"
              else -> "COMPLETED"
            },
            completedQueries = completedQueries,
            totalQueries = totalQueries,
            error = portalError,
          )
          ),
        updatedAt = Instant.now().toString(),
      )
    }
  }

  private fun updateSnapshot(jobId: String, transform: (ScrapeJobSnapshot) -> ScrapeJobSnapshot): ScrapeJobSnapshot? =
    synchronized(snapshotLock) {
      val current = jobs[jobId] ?: return@synchronized null
      transform(current).also { updated ->
        jobs[jobId] = updated
        persistSnapshot(updated)
      }
    }

  private fun persistSnapshot(snapshot: ScrapeJobSnapshot) {
    try {
      snapshotWriter(snapshot)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      // Persistence failures must not stop portal execution or make the in-memory snapshot unavailable.
    }
  }
}

private const val SCRAPE_JOBS_COLLECTION: String = "scrape-jobs"

private fun writeScrapeJobDocument(snapshot: ScrapeJobSnapshot) {
  val portalProgress = snapshot.portals.mapValues { (_, progress) ->
    mapOf(
      "status" to progress.status,
      "completedQueries" to progress.completedQueries,
      "totalQueries" to progress.totalQueries,
      "error" to progress.error,
    )
  }
  val data = mapOf(
    "jobId" to snapshot.jobId,
    "status" to snapshot.status,
    "portals" to portalProgress,
    "sessionId" to snapshot.sessionId,
    "discoveredCount" to snapshot.discoveredCount,
    "newPostingsCount" to snapshot.newPostingsCount,
    "duplicateCount" to snapshot.duplicateCount,
    "error" to snapshot.error,
    "updatedAt" to snapshot.updatedAt,
  )
  BackendService.remoteDatabase.collection(SCRAPE_JOBS_COLLECTION)
    .document(snapshot.jobId)
    .set(data, SetOptions.merge())
    .get()
}

private fun readScrapeJobDocument(jobId: String): ScrapeJobSnapshot? {
  val document = BackendService.remoteDatabase.collection(SCRAPE_JOBS_COLLECTION).document(jobId).get().get()
  return if (!document.exists()) {
    null
  } else {
    document.data?.toScrapeJobSnapshot(jobId)
  }
}

private fun dispatchScrapeCompletion(snapshot: ScrapeJobSnapshot) {
  val payload = TrackerNotificationPayload.newBuilder()
    .setDestination(TopLevelDestination.TOP_LEVEL_DESTINATION_SCRAPE)
    .setRoute("scrape")
    .setProposalId(snapshot.jobId)
    .setTitle("Job scrape completed")
    .setBody("${snapshot.discoveredCount} posting(s) found across ${snapshot.portals.size} portal(s).")
    .setDispatchedAt(
      com.google.protobuf.Timestamp.newBuilder()
        .setSeconds(Instant.now().epochSecond)
        .build(),
    )
    .build()
  NotificationDispatchService.dispatch(payload)
}

private fun Map<String, Any?>.toScrapeJobSnapshot(jobId: String): ScrapeJobSnapshot {
  val portalProgress = (this["portals"] as? Map<*, *>).orEmpty().mapNotNull { (key, value) ->
    val portal = key as? String ?: return@mapNotNull null
    val fields = value as? Map<*, *> ?: return@mapNotNull null
    portal to ScrapePortalJobProgress(
      status = fields["status"] as? String ?: "PENDING",
      completedQueries = (fields["completedQueries"] as? Number)?.toInt() ?: 0,
      totalQueries = (fields["totalQueries"] as? Number)?.toInt() ?: 0,
      error = fields["error"] as? String,
    )
  }.toMap()
  return ScrapeJobSnapshot(
    jobId = this["jobId"] as? String ?: jobId,
    status = this["status"] as? String ?: "IN_PROGRESS",
    portals = portalProgress,
    sessionId = this["sessionId"] as? String,
    discoveredCount = (this["discoveredCount"] as? Number)?.toInt() ?: 0,
    newPostingsCount = (this["newPostingsCount"] as? Number)?.toInt() ?: 0,
    duplicateCount = (this["duplicateCount"] as? Number)?.toInt() ?: 0,
    error = this["error"] as? String,
    updatedAt = this["updatedAt"] as? String ?: Instant.now().toString(),
  )
}
