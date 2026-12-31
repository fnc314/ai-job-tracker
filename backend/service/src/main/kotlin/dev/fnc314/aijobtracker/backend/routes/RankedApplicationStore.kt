package dev.fnc314.aijobtracker.backend.routes

import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.backend.ranking.RankResult
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.parser.StatusNormalizer
import dev.fnc314.aijobtracker.records.parser.SubmissionImmutableException

private const val STATUS_RANK_RANKED: Int = 4
private const val STATUS_RANK_SUBMITTED: Int = 5
private const val APPLICATION_SCHEMA_VERSION: Int = 9

/**
 * Handles application similarity lookups and Firestore status/rank persistence for the apply pipeline.
 */
internal object RankedApplicationStore {
  /** Queries Firestore applications by company slug and [url] and returns [PostingSimilarity] collisions. */
  internal fun findSimilarApplications(
    company: String,
    role: String,
    url: String?,
  ): List<PostingSimilarity.Match> {
    val apps = BackendService.remoteDatabase.collection("applications")
    val companyId = DocumentIdGenerator.slug(company)
    val docs = buildList {
      if (companyId.isNotEmpty()) {
        addAll(apps.whereEqualTo("companyId", companyId).get().get().documents)
      }
      if (!url.isNullOrBlank()) {
        addAll(apps.whereEqualTo("jobUrl", url).get().get().documents)
      }
    }.distinctBy { it.id }
    val candidates = docs.map { doc ->
      PostingSimilarity.Candidate(
        id = doc.id,
        companyId = doc.getString("companyId").orEmpty(),
        role = doc.getString("role").orEmpty(),
        jobUrl = doc.getString("jobUrl"),
        status = doc.getString("status").orEmpty(),
      )
    }
    return PostingSimilarity.findSimilar(company, role, url, candidates)
  }

  /** Creates or updates a `RANKED` application document in Firestore and appends a `RECALCULATE_FIT` event. */
  internal fun persistRankedApplication(
    applicationId: String,
    company: String,
    role: String,
    url: String?,
    location: String?,
    result: RankResult,
  ) {
    val db = BackendService.remoteDatabase
    val now = Timestamp.now()
    val docRef = db.collection("applications").document(applicationId)
    val snap = docRef.get().get()
    if (!snap.exists()) {
      createNewRankedApplication(db, docRef, applicationId, company, role, url, location, result, now)
    }
    val priorStatus = if (snap.exists()) {
      snap.getString("status").orEmpty()
    } else {
      ""
    }
    val rankable = priorStatus.isBlank() ||
      StatusNormalizer.normalizeStatus(priorStatus) in setOf(StatusNormalizer.UNSPECIFIED_STATUS, "RANKED")
    if (!rankable) {
      docRef.set(mapOf("fitRating" to result.overall, "updatedAt" to now), SetOptions.merge()).get()
      return
    }
    if (snap.exists()) {
      docRef.set(
        mapOf("status" to "RANKED", "fitRating" to result.overall, "updatedAt" to now),
        SetOptions.merge(),
      ).get()
    }
    BackendService.appendEventTransactional(
      applicationId = applicationId,
      eventPayload = mapOf(
        "type" to "RECALCULATE_FIT",
        "actor" to "AGENT",
        "statusTo" to "RANKED",
        "note" to "Evaluated via RankScorer: ${result.overall}/100 (${result.verdict})",
      ),
      idempotencyKey = "rank-$applicationId-${result.overall}",
    )
  }

  private fun createNewRankedApplication(
    db: Firestore,
    docRef: DocumentReference,
    applicationId: String,
    company: String,
    role: String,
    url: String?,
    location: String?,
    result: RankResult,
    now: Timestamp,
  ) {
    val companyId = DocumentIdGenerator.slug(company, "unknown-company")
    val payload = mutableMapOf<String, Any>(
      "id" to applicationId,
      "company" to company,
      "companyId" to companyId,
      "role" to role,
      "status" to "RANKED",
      "statusRank" to STATUS_RANK_RANKED,
      "isOpen" to true,
      "fitRating" to result.overall,
      "schemaVersion" to APPLICATION_SCHEMA_VERSION,
      "emailMessageIds" to emptyList<String>(),
      "createdAt" to now,
      "updatedAt" to now,
    )
    if (!url.isNullOrBlank()) {
      payload["jobUrl"] = url
    }
    if (!location.isNullOrBlank()) {
      val trimmed = location.trim()
      val lower = trimmed.lowercase()
      val roleLocation = when {
        "hybrid" in lower -> "HYBRID"
        "remote" in lower -> "REMOTE"
        "onsite" in lower || "on-site" in lower -> "ONSITE"
        else -> null
      }
      payload["location"] = buildMap<String, Any> {
        put("city", trimmed)
        if (roleLocation != null) {
          put("roleLocation", roleLocation)
        }
      }
    }
    docRef.set(payload, SetOptions.merge()).get()
    db.collection("companies").document(companyId).set(
      mapOf("companyId" to companyId, "name" to company, "updatedAt" to now),
      SetOptions.merge(),
    ).get()
  }

  /** Validates and persists a status transition for [applicationId] along with a `CORRECT_STATUS` event. */
  internal fun transitionApplicationStatus(
    applicationId: String,
    newStatus: String,
    note: String,
    extraFields: Map<String, Any?> = emptyMap(),
  ) {
    val db = BackendService.remoteDatabase
    val appRef = db.collection("applications").document(applicationId)
    val existingStatus = appRef.get().get().takeIf { it.exists() }?.getString("status")
    if (!StatusNormalizer.canTransitionStatus(existingStatus, newStatus)) {
      throw SubmissionImmutableException(
        "Cannot transition '$applicationId' from post-submission status '$existingStatus' back to '$newStatus'.",
      )
    }
    val updateMap = mutableMapOf<String, Any?>(
      "status" to newStatus,
      "updatedAt" to Timestamp.now(),
    )
    updateMap.putAll(extraFields)
    appRef.set(updateMap, SetOptions.merge()).get()

    BackendService.appendEventTransactional(
      applicationId = applicationId,
      eventPayload = mapOf(
        "type" to "CORRECT_STATUS",
        "actor" to "AGENT",
        "statusTo" to newStatus,
        "note" to note,
      ),
    )
  }

  /** Transitions [applicationId] to `SUBMITTED` in Firestore and records a user `APPLY` timeline event. */
  internal fun markApplicationSubmitted(applicationId: String, note: String) {
    val db = BackendService.remoteDatabase
    db.collection("applications").document(applicationId).set(
      mapOf(
        "status" to "SUBMITTED",
        "statusRank" to STATUS_RANK_SUBMITTED,
        "isOpen" to true,
        "updatedAt" to Timestamp.now(),
      ),
      SetOptions.merge(),
    ).get()
    BackendService.appendEventTransactional(
      applicationId = applicationId,
      eventPayload = mapOf(
        "type" to "APPLY",
        "actor" to "USER",
        "statusTo" to "SUBMITTED",
        "note" to note,
      ),
    )
  }
}
