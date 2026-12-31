package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.Query
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendBootstrap
import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.MassPostingClusterRecord
import dev.fnc314.aijobtracker.records.parser.PortalDetailResponseRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompensationRecord
import dev.fnc314.aijobtracker.records.parser.PostingDatesRecord
import dev.fnc314.aijobtracker.records.parser.PostingEvaluationRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingLocationRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapePortalsRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeQueryRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionCountsRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionRecordBuilder
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecordBuilder
import dev.fnc314.aijobtracker.records.parser.applicationChannelFromPortalSlug
import dev.fnc314.aijobtracker.records.parser.wireKey
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Snapshot of existing URLs, dedup keys, and tracked applications loaded before a scrape run.
 */
public data class KnownScrapeDedupState(
  /** Previously seen normalized posting URLs. */
  public val existingUrls: Set<String> = emptySet(),
  /** Previously seen `<companySlug>--<titleSlug>` dedup keys. */
  public val existingDedupKeys: Set<String> = emptySet(),
  /** Tracked application candidates checked via [PostingSimilarity]. */
  public val existingApplications: List<PostingSimilarity.Candidate> = emptyList(),
)

/**
 * Cached posting record paired with its persistence lifecycle status and application linkage.
 */
public data class CachedPostingEntry(
  /** Canonical posting model. */
  public val posting: ScrapedPostingRecord,
  /** Current lifecycle status. */
  public val status: ScrapedPostingStatus = ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW,
  /** Optional linked application document ID when promoted via `/apply`. */
  public val appliedToId: String = "",
)

/**
 * Persistence contract for cached scrape sessions and discovered job postings.
 */
public interface ScrapeCacheRepository {
  /**
   * Saves or updates a scrape session document keyed by [ScrapeSessionRecord.sessionId].
   *
   * @param session Canonical scrape session record.
   */
  public fun saveSession(session: ScrapeSessionRecord): Unit

  /**
   * Upserts discovered [postings] idempotently under [sessionId], merging `sessionIds` and
   * preserving newer `fitStatus` or `appliedToId` fields.
   *
   * @param sessionId Session identifier to append to `sessionIds`.
   * @param postings Postings discovered or updated in the session.
   * @param statuses Optional status overrides keyed by posting UUID.
   */
  public fun upsertPostings(
    sessionId: String,
    postings: List<ScrapedPostingRecord>,
    statuses: Map<String, ScrapedPostingStatus> = emptyMap(),
  ): Unit

  /**
   * Lists historical scrape sessions ordered newest first.
   *
   * @param limit Maximum sessions to return.
   * @param cursor Optional sessionId pagination cursor (exclusive).
   * @return Ordered list of [ScrapeSessionRecord]s.
   */
  public fun listSessions(limit: Int = DEFAULT_SESSION_LIST_LIMIT, cursor: String? = null): List<ScrapeSessionRecord>

  /**
   * Retrieves a single cached scrape session by [sessionId], or `null` when absent.
   *
   * @param sessionId Target session identifier.
   * @return Matching [ScrapeSessionRecord] or `null`.
   */
  public fun getSession(sessionId: String): ScrapeSessionRecord?

  /**
   * Atomically archives [sessionId] into the retained trash collection and removes it from active history.
   *
   * @param sessionId Session identifier to archive.
   * @return `true` when the active session was moved, or `false` when it does not exist.
   */
  public fun archiveSessionToTrash(sessionId: String): Boolean

  /**
   * Queries cached postings belonging to [sessionId] with optional status, portal, fit band, and
   * `onlyNew` filters.
   *
   * @param sessionId Target session identifier.
   * @param status Optional lifecycle status filter.
   * @param portal Optional portal slug filter.
   * @param fitBand Optional quick-fit band filter (`high`, `medium`, `low`).
   * @param onlyNew When `true`, returns only postings currently in `NEW` state.
   * @return Filtered list of [ScrapedPostingRecord]s.
   */
  public fun listSessionPostings(
    sessionId: String,
    status: String? = null,
    portal: String? = null,
    fitBand: String? = null,
    onlyNew: Boolean = false,
  ): List<ScrapedPostingRecord>

  /**
   * Lists cached posting entries for [sessionId], including their current status and application link.
   *
   * @param sessionId Target session identifier.
   * @param status Optional lifecycle status filter.
   * @param portal Optional portal slug filter.
   * @param fitBand Optional quick-fit band filter (`high`, `medium`, `low`).
   * @param onlyNew When `true`, returns only postings currently in `NEW` state.
   * @return Filtered posting entries ordered by descending fit score.
   */
  public fun listSessionPostingEntries(
    sessionId: String,
    status: String? = null,
    portal: String? = null,
    fitBand: String? = null,
    onlyNew: Boolean = false,
  ): List<CachedPostingEntry>

  /**
   * Loads a single cached posting by document ID or UUID.
   *
   * @param postingId Posting document ID.
   * @return [CachedPostingEntry], or `null` if not found.
   */
  public fun getPosting(postingId: String): CachedPostingEntry?

  /**
   * Enriches a cached posting with fetched description and requirements from [detail].
   *
   * @param postingId Posting document ID.
   * @param detail Freshly fetched portal detail response.
   * @return Updated [ScrapedPostingRecord], or `null` if the posting does not exist.
   */
  public fun updatePostingDetail(postingId: String, detail: PortalDetailResponseRecord): ScrapedPostingRecord?

  /**
   * Updates cached fit score and qualitative verdict on [postingId].
   *
   * @param postingId Posting document ID.
   * @param evaluation New evaluation summary.
   * @return Updated [ScrapedPostingRecord], or `null` if absent.
   */
  public fun updatePostingEvaluation(postingId: String, evaluation: PostingEvaluationRecord): ScrapedPostingRecord?

  /**
   * Updates the review lifecycle status of [postingId].
   *
   * @param postingId Posting document ID.
   * @param status Target [ScrapedPostingStatus].
   * @param rejectionReason Optional rejection note.
   * @return Updated [ScrapedPostingRecord], or `null` if absent.
   */
  public fun updatePostingStatus(
    postingId: String,
    status: ScrapedPostingStatus,
    rejectionReason: String? = null,
  ): ScrapedPostingRecord?

  /**
   * Marks [postingId] as `APPLIED` and links it to [applicationId].
   *
   * @param postingId Posting document ID.
   * @param applicationId Created or matched tracker application ID.
   * @return Updated [ScrapedPostingRecord], or `null` if absent.
   */
  public fun markPostingApplied(postingId: String, applicationId: String): ScrapedPostingRecord?

  /**
   * Loads previously seen URLs, dedup keys, and tracked application summaries before scraping.
   *
   * @return [KnownScrapeDedupState].
   */
  public fun loadKnownDedupState(): KnownScrapeDedupState

  /**
   * Shared repository defaults.
   */
  public companion object {
    /** Default page size for session history queries. */
    public const val DEFAULT_SESSION_LIST_LIMIT: Int = 20
  }
}

/**
 * Firestore-backed [ScrapeCacheRepository] persisting sessions in `scrape-sessions/{sessionId}`
 * and postings in `scraped-postings/{uuid}` using [ScrapeSessionRecordBuilder] and
 * [ScrapedPostingRecordBuilder].
 */
public class FirestoreScrapeCacheRepository(
  private val databaseProvider: () -> Firestore? = { runCatching { BackendBootstrap.remoteDatabase }.getOrNull() },
) : ScrapeCacheRepository {
  /** Persists the session record when a remote Firestore database is configured. */
  public override fun saveSession(session: ScrapeSessionRecord) {
    val db = databaseProvider() ?: return
    val proto = ScrapeSessionRecordBuilder.toProto(session)
    val remoteMap = ScrapeSessionRecordBuilder.toRemoteMap(proto)
    db.collection(SESSIONS_COLLECTION)
      .document(session.sessionId)
      .set(remoteMap, SetOptions.merge())
      .get()
  }

  /** Upserts postings while preserving existing lifecycle state and application links. */
  public override fun upsertPostings(
    sessionId: String,
    postings: List<ScrapedPostingRecord>,
    statuses: Map<String, ScrapedPostingStatus>,
  ) {
    val db = databaseProvider() ?: return
    val coll = db.collection(POSTINGS_COLLECTION)
    for (posting in postings) {
      val docId = posting.uuid.ifBlank { posting.id }
      val docRef = coll.document(docId)
      val existing = docRef.get().get()
      val proto = ScrapedPostingRecordBuilder.toProto(posting.copy(uuid = docId))
      val mutableMap = ScrapedPostingRecordBuilder.toRemoteMap(proto).toMutableMap()

      if (existing.exists()) {
        mutableMap.remove("firstScrapedAt")
        mutableMap.remove("createdAt")
        val existingAppliedId = existing.getString("appliedToId").orEmpty()
        if (existingAppliedId.isNotBlank()) {
          mutableMap["appliedToId"] = existingAppliedId
        }
        val existingStatus = existing.getString("fitStatus").orEmpty()
        if (existingStatus.isNotBlank() &&
          existingStatus != ScrapedPostingStatus.SCRAPED_POSTING_STATUS_UNSPECIFIED.name
        ) {
          mutableMap["fitStatus"] = existingStatus
        } else {
          val desired = statuses[docId] ?: ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW
          mutableMap["fitStatus"] = desired.name
        }
        mutableMap["scrapeCount"] = FieldValue.increment(1L)
        mutableMap["sessionIds"] = FieldValue.arrayUnion(sessionId)
      } else {
        val desired = statuses[docId] ?: ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW
        mutableMap["fitStatus"] = desired.name
        mutableMap["sessionIds"] = listOf(sessionId)
      }
      docRef.set(mutableMap, SetOptions.merge()).get()
    }
  }

  /** Returns newest cached sessions after applying the optional exclusive cursor. */
  public override fun listSessions(limit: Int, cursor: String?): List<ScrapeSessionRecord> {
    val db = databaseProvider() ?: return emptyList()
    val docs = db.collection(SESSIONS_COLLECTION)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit((limit * 2).coerceAtLeast(limit))
      .get()
      .get()
      .documents
    val decoded = docs.mapNotNull(::snapshotToSession)
    val startIdx = cursor?.let { c ->
      val idx = decoded.indexOfFirst { it.sessionId == c }
      if (idx >= 0) {
        idx + 1
      } else {
        0
      }
    } ?: 0
    return decoded.drop(startIdx).take(limit)
  }

  /** Returns the cached session matching [sessionId], or `null` when it is absent. */
  public override fun getSession(sessionId: String): ScrapeSessionRecord? {
    val db = databaseProvider() ?: return null
    val doc = db.collection(SESSIONS_COLLECTION).document(sessionId).get().get()
    return if (doc.exists()) {
      snapshotToSession(doc)
    } else {
      null
    }
  }

  /** Moves an active session to the retained trash collection, returning `false` if unavailable. */
  public override fun archiveSessionToTrash(sessionId: String): Boolean {
    val db = databaseProvider() ?: return false
    val sessionRef = db.collection(SESSIONS_COLLECTION).document(sessionId)
    val trashRef = db.collection(TRASH_ROOT_COLLECTION)
      .document(TRASH_ROOT_DOCUMENT)
      .collection(TRASH_SESSIONS_COLLECTION)
      .document(sessionId)

    return db.runTransaction { transaction ->
      val session = transaction.get(sessionRef).get()
      if (!session.exists()) {
        return@runTransaction false
      }

      val deletedAt = Timestamp.now()
      val purgeAfter = Timestamp.ofTimeSecondsAndNanos(
        deletedAt.seconds + TRASH_RETENTION_SECONDS,
        deletedAt.nanos,
      )
      val archivedData = session.data.orEmpty().toMutableMap().apply {
        put("deletedAt", deletedAt)
        put("purgeAfter", purgeAfter)
      }
      transaction.set(trashRef, archivedData)
      transaction.delete(sessionRef)
      true
    }.get()
  }

  /** Returns session postings filtered by lifecycle state, portal, fit band, and new-only status. */
  public override fun listSessionPostings(
    sessionId: String,
    status: String?,
    portal: String?,
    fitBand: String?,
    onlyNew: Boolean,
  ): List<ScrapedPostingRecord> = listSessionPostingEntries(
    sessionId = sessionId,
    status = status,
    portal = portal,
    fitBand = fitBand,
    onlyNew = onlyNew,
  ).map { it.posting }

  /** Returns filtered cached posting entries ordered by descending fit score. */
  public override fun listSessionPostingEntries(
    sessionId: String,
    status: String?,
    portal: String?,
    fitBand: String?,
    onlyNew: Boolean,
  ): List<CachedPostingEntry> {
    val db = databaseProvider() ?: return emptyList()
    val docs = db.collection(POSTINGS_COLLECTION)
      .whereArrayContains("sessionIds", sessionId)
      .get()
      .get()
      .documents
    return docs.mapNotNull { snapshotToCachedPosting(it) }
      .filter { entry -> matchesPostingFilters(entry, status, portal, fitBand, onlyNew) }
      .sortedByDescending { it.posting.evaluation?.fitRating ?: 0 }
  }

  /** Retrieves a cached posting and its metadata by posting identifier. */
  public override fun getPosting(postingId: String): CachedPostingEntry? {
    val db = databaseProvider() ?: return null
    val doc = db.collection(POSTINGS_COLLECTION).document(postingId).get().get()
    return if (doc.exists()) {
      snapshotToCachedPosting(doc)
    } else {
      null
    }
  }

  /** Updates cached long-form detail fields and returns the resulting posting when it exists. */
  public override fun updatePostingDetail(
    postingId: String,
    detail: PortalDetailResponseRecord,
  ): ScrapedPostingRecord? {
    val db = databaseProvider() ?: return null
    val docRef = db.collection(POSTINGS_COLLECTION).document(postingId)
    if (!docRef.get().get().exists()) {
      return null
    }
    val updates = mapOf(
      "description" to detail.posting.description,
      "keyRequirements" to detail.posting.keyRequirements,
      "updatedAt" to Instant.now().epochSecond,
    )
    docRef.set(updates, SetOptions.merge()).get()
    return getPosting(postingId)?.posting
  }

  /** Updates the deterministic evaluation and promotes a new posting to reviewed. */
  public override fun updatePostingEvaluation(
    postingId: String,
    evaluation: PostingEvaluationRecord,
  ): ScrapedPostingRecord? {
    val db = databaseProvider() ?: return null
    val docRef = db.collection(POSTINGS_COLLECTION).document(postingId)
    val snap = docRef.get().get()
    if (!snap.exists()) {
      return null
    }
    val currentStatus = snap.getString("fitStatus").orEmpty()
    val nextStatus = if (currentStatus == ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW.name) {
      ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REVIEWED.name
    } else {
      currentStatus
    }
    val updates = mapOf(
      "fitRating" to evaluation.fitRating,
      "fitStatus" to nextStatus,
      "evaluation" to mapOf(
        "quickFitBand" to evaluation.quickFitBand,
        "verdict" to evaluation.verdict,
      ),
      "updatedAt" to Instant.now().epochSecond,
    )
    docRef.set(updates, SetOptions.merge()).get()
    return getPosting(postingId)?.posting
  }

  /** Updates a posting lifecycle status and optional rejection reason. */
  public override fun updatePostingStatus(
    postingId: String,
    status: ScrapedPostingStatus,
    rejectionReason: String?,
  ): ScrapedPostingRecord? {
    val db = databaseProvider() ?: return null
    val docRef = db.collection(POSTINGS_COLLECTION).document(postingId)
    if (!docRef.get().get().exists()) {
      return null
    }
    val updates = buildMap<String, Any?> {
      put("fitStatus", status.name)
      if (!rejectionReason.isNullOrBlank()) {
        put("rejectionReason", rejectionReason)
      }
      put("updatedAt", Instant.now().epochSecond)
    }
    docRef.set(updates, SetOptions.merge()).get()
    return getPosting(postingId)?.posting
  }

  /** Marks a posting as applied and links it to [applicationId]. */
  public override fun markPostingApplied(postingId: String, applicationId: String): ScrapedPostingRecord? {
    val db = databaseProvider() ?: return null
    val docRef = db.collection(POSTINGS_COLLECTION).document(postingId)
    if (!docRef.get().get().exists()) {
      return null
    }
    val updates = mapOf(
      "fitStatus" to ScrapedPostingStatus.SCRAPED_POSTING_STATUS_APPLIED.name,
      "appliedToId" to applicationId,
      "updatedAt" to Instant.now().epochSecond,
    )
    docRef.set(updates, SetOptions.merge()).get()
    return getPosting(postingId)?.posting
  }

  /** Loads previously seen posting URLs, dedup keys, and tracked application candidates. */
  public override fun loadKnownDedupState(): KnownScrapeDedupState {
    val db = databaseProvider() ?: return KnownScrapeDedupState()
    val postingDocs = db.collection(POSTINGS_COLLECTION).limit(DEDUP_SCAN_LIMIT).get().get().documents
    val urls = LinkedHashSet<String>()
    val dedupKeys = LinkedHashSet<String>()
    for (doc in postingDocs) {
      doc.getString("normalizedUrl")?.takeIf { it.isNotBlank() }?.let { urls.add(it) }
      doc.getString("url")?.takeIf { it.isNotBlank() }?.let { urls.add(it) }
      doc.getString("dedupKey")?.takeIf { it.isNotBlank() }?.let { dedupKeys.add(it) }
    }
    val appDocs = db.collection(APPLICATIONS_COLLECTION).limit(DEDUP_SCAN_LIMIT).get().get().documents
    val apps = appDocs.mapNotNull { doc ->
      val companyId = doc.getString("companyId").orEmpty()
      val role = doc.getString("role").orEmpty()
      if (companyId.isBlank() && role.isBlank()) {
        null
      } else {
        PostingSimilarity.Candidate(
          id = doc.id,
          companyId = companyId,
          role = role,
          jobUrl = doc.getString("jobUrl"),
          status = doc.getString("status").orEmpty(),
        )
      }
    }
    return KnownScrapeDedupState(existingUrls = urls, existingDedupKeys = dedupKeys, existingApplications = apps)
  }

  private companion object {
    private const val SESSIONS_COLLECTION: String = "scrape-sessions"
    private const val POSTINGS_COLLECTION: String = "scraped-postings"
    private const val TRASH_ROOT_COLLECTION: String = "scrapes"
    private const val TRASH_ROOT_DOCUMENT: String = "trash"
    private const val TRASH_SESSIONS_COLLECTION: String = "sessions"
    private const val TRASH_RETENTION_SECONDS: Long = 30L * 24L * 60L * 60L
    private const val APPLICATIONS_COLLECTION: String = "applications"
    private const val DEDUP_SCAN_LIMIT: Int = 500
  }
}

private fun snapshotToSession(doc: DocumentSnapshot): ScrapeSessionRecord? {
  val queryMap = (doc.get("query") as? Map<*, *>).orEmpty()
  val portalsMap = (doc.get("portals") as? Map<*, *>).orEmpty()
  val countsMap = (doc.get("counts") as? Map<*, *>).orEmpty()
  val createdSec = (doc.get("createdAt") as? Number)?.toLong() ?: 0L
  val completedSec = (doc.get("completedAt") as? Number)?.toLong() ?: createdSec
  return ScrapeSessionRecord(
    sessionId = doc.getString("sessionId")?.ifBlank { doc.id } ?: doc.id,
    triggeredBy = doc.getString("triggeredBy").orEmpty().ifBlank { "ACTOR_AGENT" },
    status = doc.getString("status").orEmpty().ifBlank { "SCRAPE_COMPLETED" },
    query = ScrapeQueryRecord(
      terms = (queryMap["terms"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
      location = queryMap["location"]?.toString().orEmpty(),
    ),
    portals = ScrapePortalsRecord(
      requested = (portalsMap["requested"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
      succeeded = (portalsMap["succeeded"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
      failed = (portalsMap["failed"] as? Map<*, *>)?.entries?.associate { (k, v) ->
        k.toString() to v.toString()
      }.orEmpty(),
    ),
    counts = ScrapeSessionCountsRecord(
      discovered = (countsMap["discovered"] as? Number)?.toInt() ?: 0,
      newPostings = (countsMap["newPostings"] as? Number)?.toInt() ?: 0,
      duplicates = (countsMap["duplicates"] as? Number)?.toInt() ?: 0,
      massPostingGroups = (countsMap["massPostingGroups"] as? Number)?.toInt() ?: 0,
    ),
    postingUuids = (doc.get("postingUuids") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
    createdAt = if (createdSec > 0L) {
      Instant.ofEpochSecond(createdSec).toString()
    } else {
      ""
    },
    completedAt = if (completedSec > 0L) {
      Instant.ofEpochSecond(completedSec).toString()
    } else {
      ""
    },
  )
}

private fun snapshotToCachedPosting(doc: DocumentSnapshot): CachedPostingEntry {
  val portalSlug = doc.getString("portal").orEmpty()
  val fitRating = (doc.get("fitRating") as? Number)?.toInt() ?: 0
  val posting = ScrapedPostingRecord(
    id = doc.getString("jobId").orEmpty().ifBlank { doc.id },
    uuid = doc.getString("uuid").orEmpty().ifBlank { doc.id },
    dedupKey = doc.getString("dedupKey").orEmpty(),
    source = PostingSourceRecord(
      portal = portalSlug,
      channel = applicationChannelFromPortalSlug(portalSlug).wireKey,
    ),
    company = PostingCompanyRecord(
      name = doc.getString("company").orEmpty(),
      slug = doc.getString("companySlug").orEmpty(),
    ),
    role = PostingRoleRecord(
      title = doc.getString("title").orEmpty(),
      slug = doc.getString("titleSlug").orEmpty(),
    ),
    location = snapshotLocation(doc),
    links = snapshotLinks(doc),
    dates = PostingDatesRecord(
      posted = doc.getString("postingDate").orEmpty(),
      deadline = doc.getString("applicationDeadline").orEmpty(),
    ),
    description = doc.getString("description").orEmpty(),
    keyRequirements = (doc.get("keyRequirements") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
    compensation = snapshotCompensation(doc),
    massPosting = snapshotMassPosting(doc),
    evaluation = snapshotEvaluation(doc, fitRating),
    sessionIds = (doc.get("sessionIds") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
  )
  return CachedPostingEntry(
    posting = posting,
    status = parseStatus(doc.getString("fitStatus")),
    appliedToId = doc.getString("appliedToId").orEmpty(),
  )
}

private fun snapshotLocation(doc: DocumentSnapshot): PostingLocationRecord {
  val locMap = doc.get("locationDetails") as? Map<*, *>
  return PostingLocationRecord(
    raw = doc.getString("location").orEmpty(),
    tier = locMap?.get("tier")?.toString().orEmpty(),
    workMode = locMap?.get("workMode")?.toString().orEmpty(),
  )
}

private fun snapshotLinks(doc: DocumentSnapshot): PostingLinksRecord {
  val linksMap = doc.get("links") as? Map<*, *>
  val url = doc.getString("url").orEmpty()
  return PostingLinksRecord(
    source = url,
    normalized = doc.getString("normalizedUrl").orEmpty().ifBlank { url },
    canonicalApply = linksMap?.get("canonicalApply")?.toString().orEmpty().ifBlank { url },
    recruiterSearch = linksMap?.get("recruiterSearch")?.toString().orEmpty(),
    peerSearch = linksMap?.get("peerSearch")?.toString().orEmpty(),
  )
}

private fun snapshotCompensation(doc: DocumentSnapshot): PostingCompensationRecord? {
  val compMap = doc.get("compensation") as? Map<*, *>
  return compMap?.get("rawText")?.toString()?.takeIf { it.isNotBlank() }?.let(::PostingCompensationRecord)
}

private fun snapshotMassPosting(doc: DocumentSnapshot): MassPostingClusterRecord? {
  val massMap = doc.get("massPosting") as? Map<*, *>
  return massMap?.get("groupId")?.toString()?.takeIf { it.isNotBlank() }?.let { groupId ->
    MassPostingClusterRecord(
      groupId = groupId,
      locations = (massMap["locations"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
    )
  }
}

private fun snapshotEvaluation(doc: DocumentSnapshot, fitRating: Int): PostingEvaluationRecord? {
  val evalMap = doc.get("evaluation") as? Map<*, *>
  return if (fitRating > 0 || evalMap != null) {
    PostingEvaluationRecord(
      quickFitBand = evalMap?.get("quickFitBand")?.toString().orEmpty(),
      fitRating = fitRating,
      verdict = evalMap?.get("verdict")?.toString().orEmpty(),
    )
  } else {
    null
  }
}

private fun parseStatus(raw: String?): ScrapedPostingStatus = ScrapedPostingStatus.entries.firstOrNull { entry ->
  entry.name.equals(raw, ignoreCase = true) || entry.wireKey.equals(raw, ignoreCase = true)
} ?: ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW

/**
 * In-memory [ScrapeCacheRepository] implementation for offline integration tests.
 */
public class InMemoryScrapeCacheRepository : ScrapeCacheRepository {
  private val sessions = ConcurrentHashMap<String, ScrapeSessionRecord>()
  private val postings = ConcurrentHashMap<String, CachedPostingEntry>()

  /** Stores a session in the in-memory cache, replacing an existing record with the same ID. */
  public override fun saveSession(session: ScrapeSessionRecord) {
    sessions[session.sessionId] = session
  }

  /** Upserts posting entries in memory, merging session links and preserving existing status. */
  public override fun upsertPostings(
    sessionId: String,
    postings: List<ScrapedPostingRecord>,
    statuses: Map<String, ScrapedPostingStatus>,
  ) {
    for (posting in postings) {
      val docId = posting.uuid.ifBlank { posting.id }
      val current = this.postings[docId]
      val mergedSessions = ((current?.posting?.sessionIds ?: emptyList()) + posting.sessionIds + sessionId).distinct()
      val mergedPosting = posting.copy(uuid = docId, sessionIds = mergedSessions)
      val nextStatus = current?.status ?: statuses[docId] ?: ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW
      this.postings[docId] = CachedPostingEntry(
        posting = mergedPosting,
        status = nextStatus,
        appliedToId = current?.appliedToId.orEmpty(),
      )
    }
  }

  /** Returns newest in-memory sessions after applying the optional exclusive cursor. */
  public override fun listSessions(limit: Int, cursor: String?): List<ScrapeSessionRecord> {
    val ordered = sessions.values.sortedByDescending { it.createdAt }
    val startIdx = cursor?.let { c ->
      val idx = ordered.indexOfFirst { it.sessionId == c }
      if (idx >= 0) {
        idx + 1
      } else {
        0
      }
    } ?: 0
    return ordered.drop(startIdx).take(limit)
  }

  /** Returns the in-memory session matching [sessionId], or `null` when it is absent. */
  public override fun getSession(sessionId: String): ScrapeSessionRecord? = sessions[sessionId]

  /** Removes the active in-memory session and reports whether it existed. */
  public override fun archiveSessionToTrash(sessionId: String): Boolean = sessions.remove(sessionId) != null

  /** Returns in-memory postings filtered by lifecycle state, portal, fit band, and new-only status. */
  public override fun listSessionPostings(
    sessionId: String,
    status: String?,
    portal: String?,
    fitBand: String?,
    onlyNew: Boolean,
  ): List<ScrapedPostingRecord> = listSessionPostingEntries(
    sessionId = sessionId,
    status = status,
    portal = portal,
    fitBand = fitBand,
    onlyNew = onlyNew,
  ).map { it.posting }

  /** Returns filtered cached posting entries ordered by descending fit score. */
  public override fun listSessionPostingEntries(
    sessionId: String,
    status: String?,
    portal: String?,
    fitBand: String?,
    onlyNew: Boolean,
  ): List<CachedPostingEntry> = postings.values
    .filter { sessionId in it.posting.sessionIds }
    .filter { matchesPostingFilters(it, status, portal, fitBand, onlyNew) }
    .sortedByDescending { it.posting.evaluation?.fitRating ?: 0 }

  /** Retrieves an in-memory posting and its metadata by posting identifier. */
  public override fun getPosting(postingId: String): CachedPostingEntry? = postings[postingId]

  /** Updates cached long-form detail fields and returns the resulting posting when it exists. */
  public override fun updatePostingDetail(
    postingId: String,
    detail: PortalDetailResponseRecord,
  ): ScrapedPostingRecord? {
    val current = postings[postingId] ?: return null
    val updated = current.posting.copy(
      description = detail.posting.description,
      keyRequirements = detail.posting.keyRequirements,
    )
    postings[postingId] = current.copy(posting = updated)
    return updated
  }

  /** Updates the deterministic evaluation and promotes a new posting to reviewed. */
  public override fun updatePostingEvaluation(
    postingId: String,
    evaluation: PostingEvaluationRecord,
  ): ScrapedPostingRecord? {
    val current = postings[postingId] ?: return null
    val updated = current.posting.copy(evaluation = evaluation)
    val nextStatus = if (current.status == ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW) {
      ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REVIEWED
    } else {
      current.status
    }
    postings[postingId] = current.copy(posting = updated, status = nextStatus)
    return updated
  }

  /** Updates a posting lifecycle status and optional rejection reason. */
  public override fun updatePostingStatus(
    postingId: String,
    status: ScrapedPostingStatus,
    rejectionReason: String?,
  ): ScrapedPostingRecord? {
    val current = postings[postingId] ?: return null
    postings[postingId] = current.copy(status = status)
    return current.posting
  }

  /** Marks a posting as applied and links it to [applicationId]. */
  public override fun markPostingApplied(postingId: String, applicationId: String): ScrapedPostingRecord? {
    val current = postings[postingId] ?: return null
    postings[postingId] = current.copy(
      status = ScrapedPostingStatus.SCRAPED_POSTING_STATUS_APPLIED,
      appliedToId = applicationId,
    )
    return current.posting
  }

  /** Loads the in-memory posting URLs and dedup keys for a scrape preflight. */
  public override fun loadKnownDedupState(): KnownScrapeDedupState = KnownScrapeDedupState(
    existingUrls = postings.values.mapNotNull { it.posting.links.normalized.takeIf(String::isNotBlank) }.toSet(),
    existingDedupKeys = postings.values.mapNotNull { it.posting.dedupKey.takeIf(String::isNotBlank) }.toSet(),
  )
}

private fun matchesPostingFilters(
  entry: CachedPostingEntry,
  status: String?,
  portal: String?,
  fitBand: String?,
  onlyNew: Boolean,
): Boolean {
  if (onlyNew && entry.status != ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW) {
    return false
  }
  if (!status.isNullOrBlank()) {
    val matchesStatus = entry.status.name.equals(status, ignoreCase = true) ||
      entry.status.wireKey.equals(status, ignoreCase = true)
    if (!matchesStatus) {
      return false
    }
  }
  if (!portal.isNullOrBlank() && !entry.posting.source.portal.equals(portal, ignoreCase = true)) {
    return false
  }
  if (!fitBand.isNullOrBlank()) {
    val band = entry.posting.evaluation?.quickFitBand.orEmpty()
    if (!band.equals(fitBand, ignoreCase = true)) {
      return false
    }
  }
  return true
}
