package dev.fnc314.aijobtracker.frontend.cli.scrape

import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import dev.fnc314.aijobtracker.records.conventions.DocumentIdGenerator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.Locale
import java.util.UUID

internal interface ScrapeReviewRemoteStore {
  fun fetchPostings(): List<RawFirestorePosting>
  fun fetchApplications(): List<RawTrackerApplication>
  fun persistPostingUpdate(
    posting: ScrapeReviewPosting,
    targetStatus: ScrapedPostingStatus,
    rejectionReason: String?,
    appliedToId: String?,
    clearRejectionReason: Boolean,
  ): String
}

internal class FirestoreScrapeReviewRemoteStore(
  private val firestoreProvider: () -> Firestore = { RemoteDataSourceProvider.remote },
) : ScrapeReviewRemoteStore {
  override fun fetchPostings(): List<RawFirestorePosting> {
    val db = firestoreProvider()
    val docs = db.collection(POSTINGS_COLLECTION).get().get().documents
    return docs.map(::docToRawPosting)
  }

  override fun fetchApplications(): List<RawTrackerApplication> {
    val db = firestoreProvider()
    val docs = db.collection(APPLICATIONS_COLLECTION).get().get().documents
    return docs.map(::docToRawApplication)
  }

  override fun persistPostingUpdate(
    posting: ScrapeReviewPosting,
    targetStatus: ScrapedPostingStatus,
    rejectionReason: String?,
    appliedToId: String?,
    clearRejectionReason: Boolean,
  ): String {
    RemoteDataSourceProvider.assertWritesAllowed("update scraped posting status")
    val db = firestoreProvider()
    val docId = posting.firestoreId?.takeIf { it.isNotBlank() }
      ?: UUID.nameUUIDFromBytes(
        posting.normalizedUrl.ifBlank { posting.url.ifBlank { posting.id } }.toByteArray(Charsets.UTF_8),
      ).toString()

    val docRef = db.collection(POSTINGS_COLLECTION).document(docId)
    val now = Timestamp.now()
    val payload = linkedMapOf<String, Any>(
      "uuid" to docId,
      "fitStatus" to targetStatus.name,
      "updatedAt" to now,
    )

    if (posting.firestoreId.isNullOrBlank()) {
      populateMinimalFields(payload, posting, now)
    }

    if (clearRejectionReason) {
      payload["rejectionReason"] = FieldValue.delete()
    } else if (!rejectionReason.isNullOrBlank()) {
      payload["rejectionReason"] = rejectionReason
    }

    if (!appliedToId.isNullOrBlank()) {
      payload["appliedToId"] = appliedToId
    } else if (targetStatus == ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW) {
      payload["appliedToId"] = FieldValue.delete()
    }

    docRef.set(payload, SetOptions.merge()).get()
    return docId
  }

  private fun populateMinimalFields(
    payload: MutableMap<String, Any>,
    posting: ScrapeReviewPosting,
    now: Timestamp,
  ) {
    payload["company"] = posting.company
    payload["title"] = posting.title
    payload["companySlug"] = DocumentIdGenerator.slug(posting.company)
    payload["titleSlug"] = DocumentIdGenerator.slug(posting.title)
    payload["dedupKey"] = "${DocumentIdGenerator.slug(posting.company)}--${DocumentIdGenerator.slug(posting.title)}"
    payload["location"] = posting.location
    payload["portal"] = posting.portal
    payload["url"] = posting.url
    payload["normalizedUrl"] = posting.normalizedUrl
    payload["scrapeCount"] = posting.scrapeCount.coerceAtLeast(1)
    payload["firstScrapedAt"] = parseTimestampOrDefault(posting.firstScrapedAt, now)
    payload["lastScrapedAt"] = parseTimestampOrDefault(posting.lastScrapedAt, now)
    payload["createdAt"] = now
    if (posting.fitRating != null) {
      payload["fitRating"] = posting.fitRating
    }
    if (posting.fitBand.isNotBlank() || posting.verdict.isNotBlank()) {
      payload["evaluation"] = mapOf(
        "quickFitBand" to posting.fitBand,
        "verdict" to posting.verdict,
      )
    }
  }

  private fun parseTimestampOrDefault(iso: String, fallback: Timestamp): Timestamp {
    if (iso.isBlank()) return fallback
    val parsed = runCatching { Instant.parse(iso) }.getOrNull() ?: return fallback
    return Timestamp.ofTimeSecondsAndNanos(parsed.epochSecond, parsed.nano)
  }

  private fun docToRawPosting(doc: DocumentSnapshot): RawFirestorePosting {
    val evalMap = doc.get("evaluation") as? Map<*, *>
    val linksMap = doc.get("links") as? Map<*, *>
    val rawUrl = doc.safeString("url")
      .ifBlank { linksMap?.get("canonicalApply")?.toString().orEmpty() }
      .ifBlank { doc.safeString("normalizedUrl") }
    val rawFitRating = (doc.get("fitRating") as? Number)?.toInt()?.takeIf { it > 0 }
    val scrapeCount = (doc.get("scrapeCount") as? Number)?.toInt() ?: 1
    return RawFirestorePosting(
      docId = doc.id,
      company = doc.safeString("company"),
      title = doc.safeString("title"),
      location = doc.safeString("location"),
      portal = doc.safeString("portal"),
      url = rawUrl,
      normalizedUrl = doc.safeString("normalizedUrl"),
      fitStatus = doc.safeString("fitStatus"),
      rejectionReason = doc.safeString("rejectionReason"),
      appliedToId = doc.safeString("appliedToId"),
      fitBand = evalMap?.get("quickFitBand")?.toString().orEmpty(),
      fitRating = rawFitRating,
      verdict = evalMap?.get("verdict")?.toString().orEmpty(),
      firstScrapedAt = formatFirestoreInstant(doc.get("firstScrapedAt")),
      lastScrapedAt = formatFirestoreInstant(doc.get("lastScrapedAt")),
      scrapeCount = scrapeCount,
      postingDate = formatFirestoreInstant(doc.get("postingDate")),
      applicationDeadline = formatFirestoreInstant(doc.get("applicationDeadline")),
    )
  }

  private fun docToRawApplication(doc: DocumentSnapshot): RawTrackerApplication {
    val date = formatFirestoreInstant(doc.get("appliedDate"))
      .ifBlank { formatFirestoreInstant(doc.get("date")) }
      .ifBlank { formatFirestoreInstant(doc.get("updatedAt")) }
    val jobUrl = doc.safeString("jobUrl").ifBlank { doc.safeString("source") }.takeIf { it.isNotBlank() }
    return RawTrackerApplication(
      id = doc.id,
      company = doc.safeString("company"),
      companyId = doc.safeString("companyId"),
      role = doc.safeString("role"),
      status = doc.safeString("status"),
      date = date.take(ISO_DATE_LENGTH),
      jobUrl = jobUrl,
    )
  }

  private fun DocumentSnapshot.safeString(field: String): String = when (val value = get(field)) {
    null -> ""
    is String -> value.trim()
    else -> value.toString().trim()
  }

  private fun formatFirestoreInstant(raw: Any?): String = when (raw) {
    null -> {
      ""
    }

    is Timestamp -> {
      Instant.ofEpochSecond(raw.seconds, raw.nanos.toLong()).toString()
    }

    is Number -> {
      val value = raw.toLong()
      if (value > MILLIS_THRESHOLD) {
        Instant.ofEpochMilli(value).toString()
      } else if (value > 0L) {
        Instant.ofEpochSecond(value).toString()
      } else {
        ""
      }
    }

    is String -> {
      raw.trim()
    }

    else -> {
      raw.toString().trim()
    }
  }

  private companion object {
    private const val POSTINGS_COLLECTION: String = "scraped-postings"
    private const val APPLICATIONS_COLLECTION: String = "applications"
    private const val ISO_DATE_LENGTH: Int = 10
    private const val MILLIS_THRESHOLD: Long = 100_000_000_000L
  }
}

/**
 * Coordinates loading, merging, updating, and rendering the unified `/scrape` review HTML page
 * and JSON snapshot (`reports/scrape-review.html` + `reports/scrape-review.json`).
 */
public class ScrapeReviewService internal constructor(
  private val projectRoot: File,
  private val remoteStore: ScrapeReviewRemoteStore,
  private val seenJobsFile: File = File(projectRoot, DEFAULT_SEEN_JOBS_PATH),
  private val htmlTemplateProvider: () -> String = { loadDefaultHtmlTemplate() },
) {
  /**
   * Creates a service connected to Firestore and the local `job-scraper/seen_jobs.json` file.
   *
   * @param projectRoot Root directory of the `ai-job-tracker` workspace.
   */
  public constructor(projectRoot: File) : this(
    projectRoot = projectRoot,
    remoteStore = FirestoreScrapeReviewRemoteStore(),
  )

  private val json: Json = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true
  }

  private val compactJson: Json = Json {
    prettyPrint = false
    encodeDefaults = true
    ignoreUnknownKeys = true
  }

  /**
   * Builds a fresh merged snapshot from Firestore `scraped-postings`, Firestore `applications`,
   * and local `job-scraper/seen_jobs.json`.
   *
   * @param syncMatched When `true`, persists auto-matched `APPLIED` / `CLOSED` statuses back to Firestore and `seen_jobs.json`.
   * @return Fresh [ScrapeReviewSnapshot].
   */
  public fun buildSnapshot(syncMatched: Boolean = false): ScrapeReviewSnapshot {
    val firestorePostings = remoteStore.fetchPostings()
    val applications = remoteStore.fetchApplications()
    val seenEntries = readSeenJobs()
    val snapshot = ScrapeReviewMerger.merge(
      firestorePostings = firestorePostings,
      seenEntries = seenEntries,
      applications = applications,
    )
    if (!syncMatched) return snapshot

    val autoMatchedPostings = snapshot.postings.filter { it.autoMatchedApplication }
    if (autoMatchedPostings.isEmpty()) return snapshot

    val updatedById = linkedMapOf<String, ScrapeReviewPosting>()
    for (posting in autoMatchedPostings) {
      val targetStatus = if (posting.status == ScrapeReviewPosting.STATUS_CLOSED) {
        ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REJECTED
      } else {
        ScrapedPostingStatus.SCRAPED_POSTING_STATUS_APPLIED
      }
      val docId = remoteStore.persistPostingUpdate(
        posting = posting,
        targetStatus = targetStatus,
        rejectionReason = posting.rejectionReason.takeIf { it.isNotBlank() },
        appliedToId = posting.appliedToId.takeIf { it.isNotBlank() },
        clearRejectionReason = false,
      )
      val seenStatus = if (posting.status == ScrapeReviewPosting.STATUS_CLOSED) "expired" else "applied"
      updateSeenJobsFile(
        posting = posting,
        newStatus = seenStatus,
        reason = posting.rejectionReason.takeIf { it.isNotBlank() },
        appliedToId = posting.appliedToId.takeIf { it.isNotBlank() },
      )
      updatedById[posting.id] = posting.copy(
        id = docId,
        firestoreId = docId,
        rawFitStatus = targetStatus.name,
        sources = (posting.sources + "firestore").distinct(),
      )
    }

    val updatedPostings = snapshot.postings.map { updatedById[it.id] ?: it }
    return ScrapeReviewMerger.rebuildMeta(updatedPostings, snapshot.meta.applicationsCheckedCount)
  }

  /**
   * Writes [snapshot] atomically to [jsonFile] and renders [htmlFile] with embedded bootstrap data.
   *
   * @param snapshot Snapshot to serialize.
   * @param jsonFile Destination JSON file (e.g. `reports/scrape-review.json`).
   * @param htmlFile Destination HTML file (e.g. `reports/scrape-review.html`).
   */
  public fun writeReportFiles(
    snapshot: ScrapeReviewSnapshot,
    jsonFile: File = defaultJsonFile(projectRoot),
    htmlFile: File = defaultHtmlFile(projectRoot),
  ) {
    val prettyPayload = json.encodeToString(snapshot)
    atomicWrite(jsonFile, prettyPayload)

    val bootstrapJson = escapeJsonForHtmlScript(compactJson.encodeToString(snapshot))
    val template = htmlTemplateProvider()
    val rendered = template
      .replace(BOOTSTRAP_PLACEHOLDER, bootstrapJson)
      .replace(JSON_FILENAME_PLACEHOLDER, jsonFile.name)
    atomicWrite(htmlFile, rendered)
  }

  /**
   * Reads the existing snapshot from [jsonFile], or rebuilds from Firestore + `seen_jobs.json` when absent.
   *
   * @param jsonFile Path to `reports/scrape-review.json`.
   * @return Current [ScrapeReviewSnapshot].
   */
  public fun loadOrBuildSnapshot(jsonFile: File = defaultJsonFile(projectRoot)): ScrapeReviewSnapshot {
    if (jsonFile.exists()) {
      val parsed = runCatching {
        json.decodeFromString(ScrapeReviewSnapshot.serializer(), jsonFile.readText())
      }.getOrNull()
      if (parsed != null) return parsed
    }
    return buildSnapshot()
  }

  /**
   * Applies one or more posting status mutations to Firestore, `job-scraper/seen_jobs.json`,
   * and immediately updates [jsonFile] and [htmlFile].
   *
   * @param items Mutations to apply.
   * @param jsonFile Path to `reports/scrape-review.json`.
   * @param htmlFile Path to `reports/scrape-review.html`.
   * @param rewriteFiles When `true`, rewrites [jsonFile] and [htmlFile] after applying updates.
   * @return [ScrapeReviewUpdateResponse] containing per-item outcomes and the updated snapshot.
   */
  public fun updatePostings(
    items: List<ScrapeReviewUpdateItem>,
    jsonFile: File = defaultJsonFile(projectRoot),
    htmlFile: File = defaultHtmlFile(projectRoot),
    rewriteFiles: Boolean = true,
  ): ScrapeReviewUpdateResponse {
    val snapshot = loadOrBuildSnapshot(jsonFile)
    val postings = snapshot.postings.toMutableList()
    val results = mutableListOf<ScrapeReviewUpdateResult>()

    for (item in items) {
      results.add(applySingleUpdate(item, postings))
    }

    val updatedSnapshot = ScrapeReviewMerger.rebuildMeta(postings, snapshot.meta.applicationsCheckedCount)
    if (rewriteFiles) {
      writeReportFiles(updatedSnapshot, jsonFile, htmlFile)
    }
    return ScrapeReviewUpdateResponse(results = results, snapshot = updatedSnapshot)
  }

  private fun applySingleUpdate(
    item: ScrapeReviewUpdateItem,
    postings: MutableList<ScrapeReviewPosting>,
  ): ScrapeReviewUpdateResult {
    val action = parseAction(item.action)
      ?: return ScrapeReviewUpdateResult(
        updated = false,
        postingId = item.id ?: item.url.orEmpty(),
        status = "",
        message = "Unknown action '${item.action}'. Expected closed, applied, ignored, or reopen.",
      )

    val index = findPostingIndex(postings, item.id, item.url)
    if (index < 0) {
      return ScrapeReviewUpdateResult(
        updated = false,
        postingId = item.id ?: item.url.orEmpty(),
        status = "",
        message = "No matching scraped posting found for '${item.id ?: item.url}'.",
      )
    }

    val current = postings[index]
    val transition = resolveTransition(action, item, current)

    val firestoreDocId = remoteStore.persistPostingUpdate(
      posting = current,
      targetStatus = transition.firestoreStatus,
      rejectionReason = transition.firestoreReason,
      appliedToId = transition.appliedToId.takeIf { it.isNotBlank() },
      clearRejectionReason = transition.clearFirestoreReason,
    )

    val seenUpdated = updateSeenJobsFile(
      posting = current,
      newStatus = transition.seenStatus,
      reason = transition.displayReason.takeIf { it.isNotBlank() },
      appliedToId = transition.appliedToId.takeIf { it.isNotBlank() },
    )

    postings[index] = current.copy(
      id = firestoreDocId,
      firestoreId = firestoreDocId,
      status = transition.displayStatus,
      rawFitStatus = transition.firestoreStatus.name,
      rejectionReason = transition.displayReason,
      appliedToId = transition.appliedToId,
      autoMatchedApplication = false,
      sources = (current.sources + "firestore").distinct(),
    )

    return ScrapeReviewUpdateResult(
      updated = true,
      postingId = firestoreDocId,
      status = transition.displayStatus,
      firestoreUpdated = true,
      seenJobsUpdated = seenUpdated,
      message = "Updated ${current.company} — ${current.title} to ${transition.displayStatus}",
    )
  }

  private data class StatusTransition(
    val displayStatus: String,
    val firestoreStatus: ScrapedPostingStatus,
    val seenStatus: String,
    val displayReason: String,
    val firestoreReason: String?,
    val clearFirestoreReason: Boolean,
    val appliedToId: String,
  )

  private fun resolveTransition(
    action: ScrapeReviewAction,
    item: ScrapeReviewUpdateItem,
    current: ScrapeReviewPosting,
  ): StatusTransition = when (action) {
    ScrapeReviewAction.CLOSED -> {
      val reason = item.reason?.trim()?.takeIf { it.isNotEmpty() }
        ?: ScrapeReviewPosting.DEFAULT_CLOSED_REASON
      StatusTransition(
        displayStatus = ScrapeReviewPosting.STATUS_CLOSED,
        firestoreStatus = ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REJECTED,
        seenStatus = "expired",
        displayReason = reason,
        firestoreReason = reason,
        clearFirestoreReason = false,
        appliedToId = current.appliedToId,
      )
    }

    ScrapeReviewAction.APPLIED -> {
      val linkedId = item.applicationId?.trim().orEmpty().ifBlank { current.appliedToId }
      StatusTransition(
        displayStatus = ScrapeReviewPosting.STATUS_APPLIED,
        firestoreStatus = ScrapedPostingStatus.SCRAPED_POSTING_STATUS_APPLIED,
        seenStatus = "applied",
        displayReason = "",
        firestoreReason = null,
        clearFirestoreReason = true,
        appliedToId = linkedId,
      )
    }

    ScrapeReviewAction.IGNORED -> {
      val reason = item.reason?.trim().orEmpty()
      StatusTransition(
        displayStatus = ScrapeReviewPosting.STATUS_IGNORED,
        firestoreStatus = ScrapedPostingStatus.SCRAPED_POSTING_STATUS_IGNORED,
        seenStatus = "skipped",
        displayReason = reason,
        firestoreReason = reason.takeIf { it.isNotBlank() },
        clearFirestoreReason = reason.isBlank(),
        appliedToId = current.appliedToId,
      )
    }

    ScrapeReviewAction.REOPEN -> {
      val reopenMarker = current.matchedApplication?.let { MANUAL_REOPEN_MARKER }
      StatusTransition(
        displayStatus = ScrapeReviewPosting.STATUS_NEW,
        firestoreStatus = ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW,
        seenStatus = "new",
        displayReason = "",
        firestoreReason = reopenMarker,
        clearFirestoreReason = reopenMarker == null,
        appliedToId = "",
      )
    }
  }

  private fun findPostingIndex(
    postings: List<ScrapeReviewPosting>,
    id: String?,
    url: String?,
  ): Int {
    val cleanId = id?.trim().orEmpty()
    if (cleanId.isNotEmpty()) {
      val byId = postings.indexOfFirst {
        it.id.equals(cleanId, ignoreCase = true) ||
          it.firestoreId?.equals(cleanId, ignoreCase = true) == true
      }
      if (byId >= 0) return byId
    }

    val rawUrl = url?.trim().orEmpty().ifBlank { cleanId }
    if (rawUrl.isEmpty()) return -1
    val normTarget = ScrapeReviewMerger.normalizeUrl(rawUrl)
    return postings.indexOfFirst { posting ->
      posting.url.equals(rawUrl, ignoreCase = true) ||
        (normTarget.isNotBlank() && posting.normalizedUrl.equals(normTarget, ignoreCase = true)) ||
        posting.seenKey?.equals(rawUrl, ignoreCase = true) == true
    }
  }

  private fun parseAction(raw: String): ScrapeReviewAction? = when (raw.trim().lowercase(Locale.ROOT)) {
    "closed", "close", "expired", "pulled", "rejected" -> ScrapeReviewAction.CLOSED
    "applied", "submitted" -> ScrapeReviewAction.APPLIED
    "ignored", "ignore", "skipped", "skip" -> ScrapeReviewAction.IGNORED
    "reopen", "new", "active" -> ScrapeReviewAction.REOPEN
    else -> null
  }

  private fun readSeenJobs(): List<RawSeenJobEntry> {
    if (!seenJobsFile.exists()) return emptyList()
    val root = runCatching { json.parseToJsonElement(seenJobsFile.readText()).jsonObject }.getOrNull()
      ?: return emptyList()
    val seenObj = root["seen"]?.jsonObject ?: return emptyList()
    return seenObj.entries.mapNotNull { (key, element) ->
      val obj = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
      RawSeenJobEntry(
        key = key,
        company = obj.str("company"),
        title = obj.str("title"),
        location = obj.str("location"),
        portal = obj.str("portal"),
        url = obj.str("url").ifBlank { key },
        firstSeen = obj.str("first_seen"),
        fit = obj.str("fit"),
        status = obj.str("status"),
        rankScore = obj["rank_score"]?.jsonPrimitive?.intOrNull,
        rankVerdict = obj.str("rank_verdict"),
        rejectionReason = obj.str("closed_reason").ifBlank { obj.str("rejection_reason") },
        appliedToId = obj.str("applied_to_id"),
      )
    }
  }

  private fun updateSeenJobsFile(
    posting: ScrapeReviewPosting,
    newStatus: String,
    reason: String?,
    appliedToId: String?,
  ): Boolean {
    if (!seenJobsFile.exists()) return false
    val root = runCatching { json.parseToJsonElement(seenJobsFile.readText()).jsonObject }.getOrNull()
      ?: return false
    val seenObj = root["seen"]?.jsonObject ?: return false
    val matchingKeys = findMatchingSeenKeys(seenObj, posting)
    if (matchingKeys.isEmpty()) return false

    val updatedSeen = buildJsonObject {
      for ((key, element) in seenObj) {
        val nextValue = if (key in matchingKeys) {
          patchSeenEntry(element.jsonObject, newStatus, reason, appliedToId)
        } else {
          element
        }
        put(key, nextValue)
      }
    }
    val updatedRoot = buildJsonObject {
      for ((k, v) in root) {
        put(k, if (k == "seen") updatedSeen else v)
      }
    }

    atomicWrite(seenJobsFile, json.encodeToString(JsonObject.serializer(), updatedRoot))
    return true
  }

  private fun findMatchingSeenKeys(seenObj: JsonObject, posting: ScrapeReviewPosting): Set<String> {
    val targetNorm = posting.normalizedUrl.ifBlank { ScrapeReviewMerger.normalizeUrl(posting.url) }
    return seenObj.entries.mapNotNull { (key, element) ->
      val obj = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
      val entryUrl = obj.str("url").ifBlank { key }
      val matchesKey = posting.seenKey != null && key == posting.seenKey
      val matchesUrl = targetNorm.isNotBlank() && ScrapeReviewMerger.normalizeUrl(entryUrl) == targetNorm
      if (matchesKey || matchesUrl) key else null
    }.toSet()
  }

  private fun patchSeenEntry(
    obj: JsonObject,
    newStatus: String,
    reason: String?,
    appliedToId: String?,
  ): JsonObject = buildJsonObject {
    for ((field, value) in obj) {
      if (field != "status" && field != "closed_reason" && field != "applied_to_id") {
        put(field, value)
      }
    }
    put("status", JsonPrimitive(newStatus))
    if (!reason.isNullOrBlank()) put("closed_reason", JsonPrimitive(reason))
    if (!appliedToId.isNullOrBlank()) put("applied_to_id", JsonPrimitive(appliedToId))
  }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

  private fun atomicWrite(dest: File, content: String) {
    dest.parentFile?.mkdirs()
    val tmp = File(dest.parentFile, ".${dest.name}.tmp.${ProcessHandle.current().pid()}")
    tmp.writeText(content, Charsets.UTF_8)
    Files.move(
      tmp.toPath(),
      dest.toPath(),
      StandardCopyOption.REPLACE_EXISTING,
      StandardCopyOption.ATOMIC_MOVE,
    )
  }

  /** Default file paths and template placeholders. */
  public companion object {
    internal const val DEFAULT_SEEN_JOBS_PATH: String = "job-scraper/seen_jobs.json"
    internal const val BOOTSTRAP_PLACEHOLDER: String = "__SCRAPE_REVIEW_BOOTSTRAP_JSON__"
    internal const val JSON_FILENAME_PLACEHOLDER: String = "__SCRAPE_REVIEW_JSON_FILENAME__"
    private const val MANUAL_REOPEN_MARKER: String = "manual:reopen"
    private const val TEMPLATE_RESOURCE: String = "/scrape-review.html"

    /**
     * Resolves the canonical unified JSON snapshot file (`reports/scrape-review.json`).
     *
     * @param projectRoot Workspace root directory.
     * @return Destination JSON [File].
     */
    public fun defaultJsonFile(projectRoot: File): File = File(projectRoot, "reports/scrape-review.json")

    /**
     * Resolves the canonical unified HTML review page (`reports/scrape-review.html`).
     *
     * @param projectRoot Workspace root directory.
     * @return Destination HTML [File].
     */
    public fun defaultHtmlFile(projectRoot: File): File = File(projectRoot, "reports/scrape-review.html")

    internal fun escapeJsonForHtmlScript(rawJson: String): String = rawJson
      .replace("&", "\\u0026")
      .replace("<", "\\u003c")
      .replace(">", "\\u003e")

    private fun loadDefaultHtmlTemplate(): String {
      val stream = ScrapeReviewService::class.java.getResourceAsStream(TEMPLATE_RESOURCE)
        ?: error("Missing classpath resource $TEMPLATE_RESOURCE")
      return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
  }
}
