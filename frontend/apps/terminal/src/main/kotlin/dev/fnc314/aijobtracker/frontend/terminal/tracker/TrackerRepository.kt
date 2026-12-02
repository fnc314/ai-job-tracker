package dev.fnc314.aijobtracker.frontend.terminal.tracker

import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreException
import com.google.cloud.firestore.Query
import dev.fnc314.aijobtracker.records.parser.InterviewProgress
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.Desktop
import java.io.File
import java.io.IOException
import java.net.URI
import java.time.Instant
import java.util.concurrent.ExecutionException

internal object TrackerRepository {
    private const val RECALC_SCHEMA_VERSION = 4

    internal fun fetchApplications(
        firestore: Firestore?,
        isOffline: Boolean,
        repoRoot: File,
        openOnly: Boolean,
        statusFilter: String?,
        tagFilter: String?,
        forceCache: Boolean,
        onOfflineFallback: () -> Unit,
    ): List<ApplicationRecord> {
        if (!forceCache && !isOffline && firestore != null) {
            fetchApplicationsFromFirestore(firestore, openOnly, statusFilter, onOfflineFallback)?.let { return it }
        }
        onOfflineFallback()
        return loadApplicationsFromCache(repoRoot, openOnly, statusFilter, tagFilter)
    }

    private fun fetchApplicationsFromFirestore(
        firestore: Firestore,
        openOnly: Boolean,
        statusFilter: String?,
        onOfflineFallback: () -> Unit,
    ): List<ApplicationRecord>? = try {
        var query = firestore.collection("applications") as Query
        if (openOnly) {
            query = query.whereEqualTo("isOpen", true)
        }
        if (!statusFilter.isNullOrBlank()) {
            query = query.whereEqualTo("status", TerminalApp.normalizeStatusKey(statusFilter))
        }
        query.get().get().documents.map(ApplicationRecordMapper::fromDocument)
    } catch (e: ExecutionException) {
        handleFirestoreFallback("fetchApplications", e, onOfflineFallback)
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        handleFirestoreFallback("fetchApplications", e, onOfflineFallback)
    } catch (e: FirestoreException) {
        handleFirestoreFallback("fetchApplications", e, onOfflineFallback)
    } catch (e: IllegalStateException) {
        handleFirestoreFallback("fetchApplications", e, onOfflineFallback)
    }

    private object ApplicationRecordMapper {
    /**
     * Converts a stored application document into the shared application model.
     *
     * @param doc Source application document.
     * @return Application record with normalized fields and interview progress.
     */
    public fun fromDocument(doc: DocumentSnapshot): ApplicationRecord {
        val data: Map<String, Any?> = doc.data.orEmpty()
        return ApplicationRecord(
            id = doc.id,
            company = firestoreString(data, "company", fallback = "-"),
            role = firestoreString(data, "role", fallback = "-"),
            status = TerminalApp.cleanStatus(firestoreString(data, "status", fallback = "-")),
            fitRating = firestoreString(data, "fitRating", fallback = "-"),
            isOpen = data["isOpen"] as? Boolean ?: true,
            channel = TerminalApp.cleanChannel(firestoreString(data, "channel", fallback = "-")),
            location = firestoreLocation(data),
            jobUrl = firestoreString(data, "jobUrl", "source"),
            jobApplicationUrl = firestoreString(data, "jobApplicationUrl"),
            uuid = firestoreString(data, "uuid", "uuidv7", fallback = "-"),
            emailMessageIds = firestoreStringList(data["emailMessageIds"]),
            tags = firestoreStringList(data["tags"]),
            date = firestoreString(data, "date", "createdAt"),
            rawData = data,
            interviewProgress = firestoreInterviewProgress(data),
        )
    }

    private fun firestoreString(
        data: Map<String, Any?>,
        vararg keys: String,
        fallback: String = "",
    ): String = keys.firstNotNullOfOrNull { key -> data[key]?.toString() } ?: fallback

    private fun firestoreStringList(value: Any?): List<String> =
        (value as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()

    private fun firestoreLocation(data: Map<String, Any?>): String {
        val location = data["location"] as? Map<*, *>
        return listOfNotNull(location?.get("city"), location?.get("region"), location?.get("country"))
            .joinToString(", ")
            .ifEmpty { data["location"]?.toString() ?: "-" }
    }

    @Suppress("UNCHECKED_CAST")
    private fun firestoreInterviewProgress(data: Map<String, Any?>): InterviewProgress? {
        val roundData = (data["currentInterviewRound"] as? Map<*, *>)
            ?: (data["current_interview_round"] as? Map<*, *>)
        return InterviewProgress.fromMap(roundData as? Map<String, Any?>)
    }
    }

    internal fun loadApplicationsFromCache(
        repoRoot: File,
        openOnly: Boolean,
        statusFilter: String?,
        tagFilter: String?,
    ): List<ApplicationRecord> {
        val cacheFile = TrackerStorageHelper.findCacheFile(repoRoot) ?: return emptyList()
        return try {
            val rootObj = TrackerStorageHelper.jsonParser.parseToJsonElement(cacheFile.readText()).jsonObject
            val appsArray = rootObj["applications"]?.jsonArray ?: JsonArray(emptyList())
            appsArray.mapNotNull { el ->
                CacheApplicationRecordMapper.fromEntry(el.jsonObject, openOnly, statusFilter, tagFilter)
            }
        } catch (e: IOException) {
            System.err.println("Warning: could not read tracker cache: ${e.message}")
            emptyList()
        } catch (e: SerializationException) {
            System.err.println("Warning: could not parse tracker cache: ${e.message}")
            emptyList()
        } catch (e: IllegalArgumentException) {
            System.err.println("Warning: invalid tracker cache structure: ${e.message}")
            emptyList()
        }
    }

    private object CacheApplicationRecordMapper {
    /**
     * Converts a cached application element after applying the requested filters.
     *
     * @param obj Cached JSON object representing one application.
     * @param openOnly Whether closed applications should be omitted.
     * @param statusFilter Optional normalized status filter.
     * @param tagFilter Optional case-insensitive tag substring filter.
     * @return Application record when it passes the filters, or `null` otherwise.
     */
    public fun fromEntry(
        obj: JsonObject,
        openOnly: Boolean,
        statusFilter: String?,
        tagFilter: String?,
    ): ApplicationRecord? {
        val id = cacheString(obj, "id") ?: return null
        val isOpen = obj["isOpen"]?.jsonPrimitive?.booleanOrNull ?: true
        val cleanStatus = TerminalApp.cleanStatus(cacheStringOrDefault(obj, "-", "status"))
        val tagList = cacheStringList(obj, "tags")
        if (!matchesCacheFilters(isOpen, cleanStatus, tagList, openOnly, statusFilter, tagFilter)) return null

        return ApplicationRecord(
            id = id,
            company = cacheStringOrDefault(obj, "-", "company"),
            role = cacheStringOrDefault(obj, "-", "role"),
            status = cleanStatus,
            fitRating = cacheStringOrDefault(obj, "-", "fitRating"),
            isOpen = isOpen,
            channel = TerminalApp.cleanChannel(cacheStringOrDefault(obj, "-", "channel")),
            location = cacheLocation(obj),
            jobUrl = cacheStringOrDefault(obj, "", "jobUrl", "source"),
            jobApplicationUrl = cacheStringOrDefault(obj, "", "jobApplicationUrl"),
            uuid = cacheStringOrDefault(obj, "-", "uuid", "uuidv7"),
            emailMessageIds = cacheStringList(obj, "emailMessageIds"),
            tags = tagList,
            date = cacheStringOrDefault(obj, "", "date", "createdAt"),
            interviewProgress = cacheInterviewProgress(obj),
        )
    }

    private fun cacheString(obj: JsonObject, vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> obj[key]?.jsonPrimitive?.content }

    private fun cacheStringOrDefault(
        obj: JsonObject,
        fallback: String,
        vararg keys: String,
    ): String = cacheString(obj, *keys) ?: fallback

    private fun cacheStringList(obj: JsonObject, key: String): List<String> =
        obj[key]?.jsonArray?.mapNotNull { it.jsonPrimitive.content } ?: emptyList()

    private fun cacheLocation(obj: JsonObject): String {
        val location = obj["location"] as? JsonObject
        return listOfNotNull(
            location?.get("city")?.jsonPrimitive?.content,
            location?.get("region")?.jsonPrimitive?.content,
            location?.get("country")?.jsonPrimitive?.content,
        ).joinToString(", ").ifEmpty { "-" }
    }

    private fun cacheInterviewProgress(obj: JsonObject): InterviewProgress? {
        val round = (obj["currentInterviewRound"] as? JsonObject) ?: (obj["current_interview_round"] as? JsonObject)
        return InterviewProgress.fromMap(round?.let(TrackerStorageHelper::jsonObjectToMap))
    }

    private fun matchesCacheFilters(
        isOpen: Boolean,
        status: String,
        tags: List<String>,
        openOnly: Boolean,
        statusFilter: String?,
        tagFilter: String?,
    ): Boolean {
        if (openOnly && !isOpen) return false
        if (!statusFilter.isNullOrBlank() && !status.equals(TerminalApp.cleanStatus(statusFilter), ignoreCase = true)) {
            return false
        }
        return tagFilter.isNullOrBlank() || tags.any { it.contains(tagFilter, ignoreCase = true) }
    }
    }

    internal fun loadTimelineEvents(
        firestore: Firestore?,
        isOffline: Boolean,
        repoRoot: File,
        applicationId: String,
        onOfflineFallback: () -> Unit,
    ): List<TimelineEventRecord> {
        if (!isOffline && firestore != null) {
            loadTimelineEventsFromFirestore(firestore, applicationId, onOfflineFallback)?.let { return it }
        }
        val cacheFile = TrackerStorageHelper.findCacheFile(repoRoot) ?: return emptyList()
        return loadTimelineEventsFromCache(cacheFile, applicationId)
    }

    private fun loadTimelineEventsFromFirestore(
        firestore: Firestore,
        applicationId: String,
        onOfflineFallback: () -> Unit,
    ): List<TimelineEventRecord>? = try {
        val docRef = firestore.collection("applications").document(applicationId)
        val eventsSnap = docRef.collection("events").orderBy("ts").get().get()
        eventsSnap.documents.map { evDoc ->
            val ev = evDoc.data
            TimelineEventRecord(
                ts = ev["ts"]?.toString().orEmpty(),
                type = TerminalApp.cleanType(ev["eventType"]?.toString() ?: ev["type"]?.toString() ?: "-"),
                actor = TerminalApp.cleanActor(ev["actor"]?.toString() ?: "-"),
                emailMessageId = ev["emailMessageId"]?.toString() ?: "-",
                note = ev["note"]?.toString().orEmpty(),
            )
        }
    } catch (e: ExecutionException) {
        handleFirestoreFallback("loadTimelineEvents", e, onOfflineFallback)
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        handleFirestoreFallback("loadTimelineEvents", e, onOfflineFallback)
    } catch (e: FirestoreException) {
        handleFirestoreFallback("loadTimelineEvents", e, onOfflineFallback)
    } catch (e: IllegalStateException) {
        handleFirestoreFallback("loadTimelineEvents", e, onOfflineFallback)
    }

    private fun loadTimelineEventsFromCache(cacheFile: File, applicationId: String): List<TimelineEventRecord> = try {
        val rootObj = TrackerStorageHelper.jsonParser.parseToJsonElement(cacheFile.readText()).jsonObject
        val eventsMap = rootObj["events"]?.jsonObject ?: return emptyList()
        val appEvents = eventsMap[applicationId]?.jsonArray ?: return emptyList()
        appEvents.map { el ->
            val obj = el.jsonObject
            TimelineEventRecord(
                ts = obj["ts"]?.jsonPrimitive?.content.orEmpty(),
                type = TerminalApp.cleanType(obj["type"]?.jsonPrimitive?.content ?: "-"),
                actor = TerminalApp.cleanActor(obj["actor"]?.jsonPrimitive?.content ?: "-"),
                emailMessageId = obj["emailMessageId"]?.jsonPrimitive?.content ?: "-",
                note = obj["note"]?.jsonPrimitive?.content.orEmpty(),
            )
        }.sortedBy { it.ts }
    } catch (e: IOException) {
        System.err.println("Warning: could not read events from cache: ${e.message}")
        emptyList()
    } catch (e: SerializationException) {
        System.err.println("Warning: could not parse cached events: ${e.message}")
        emptyList()
    } catch (e: IllegalArgumentException) {
        System.err.println("Warning: invalid cached events structure: ${e.message}")
        emptyList()
    }

    internal fun loadPendingProposals(
        firestore: Firestore?,
        isOffline: Boolean,
        repoRoot: File,
        onOfflineFallback: () -> Unit,
    ): List<ProposalRecord> {
        if (!isOffline && firestore != null) {
            loadProposalsFromFirestore(firestore, onOfflineFallback)?.let { return it }
        }
        loadProposalsFromTrackerScript(repoRoot)?.let { return it }
        return loadProposalsFromCache(repoRoot)
    }

    private fun loadProposalsFromFirestore(
        firestore: Firestore,
        onOfflineFallback: () -> Unit,
    ): List<ProposalRecord>? = try {
        val snapshot = firestore.collection("pending-proposals")
            .whereIn("state", listOf("proposal:pending", "PENDING"))
            .get()
            .get()
        if (snapshot.isEmpty) {
            null
        } else {
            snapshot.documents.map { doc ->
                val data = doc.data
                val changes = (data["changes"] as? List<*>)?.filterIsInstance<Map<String, Any?>>() ?: emptyList()
                val unmatched = (data["unmatched"] as? List<*>)?.filterIsInstance<Map<String, Any?>>() ?: emptyList()
                ProposalRecord(
                    proposalId = data["proposalId"]?.toString() ?: doc.id,
                    createdAt = data["createdAt"]?.toString().orEmpty(),
                    state = data["state"]?.toString() ?: "PENDING",
                    changesCount = changes.size,
                    unmatchedCount = unmatched.size,
                    changes = changes,
                    unmatched = unmatched,
                )
            }.sortedByDescending { it.createdAt }
        }
    } catch (e: ExecutionException) {
        handleFirestoreFallback("loadPendingProposals", e, onOfflineFallback)
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        handleFirestoreFallback("loadPendingProposals", e, onOfflineFallback)
    } catch (e: FirestoreException) {
        handleFirestoreFallback("loadPendingProposals", e, onOfflineFallback)
    } catch (e: IllegalStateException) {
        handleFirestoreFallback("loadPendingProposals", e, onOfflineFallback)
    }

    private fun loadProposalsFromTrackerScript(repoRoot: File): List<ProposalRecord>? {
        val trackerScript = File(repoRoot, "scripts/tracker.py")
        if (!trackerScript.exists()) return null
        return try {
            val pb = ProcessBuilder("python3", trackerScript.absolutePath, "proposals", "list", "--state", "proposal:pending")
            pb.directory(repoRoot)
            val proc = pb.start()
            val stdout = proc.inputStream.bufferedReader().readText()
            if (proc.waitFor() != 0 || stdout.isBlank()) return null

            val root = TrackerStorageHelper.jsonParser.parseToJsonElement(stdout).jsonObject
            val list = root["proposals"]?.jsonArray ?: return null
            list.map { el ->
                val obj = el.jsonObject
                val changesList = obj["changes"]?.jsonArray ?: JsonArray(emptyList())
                val unmatchedList = obj["unmatched"]?.jsonArray ?: JsonArray(emptyList())
                ProposalRecord(
                    proposalId = obj["proposalId"]?.jsonPrimitive?.content.orEmpty(),
                    createdAt = obj["createdAt"]?.jsonPrimitive?.content.orEmpty(),
                    state = obj["state"]?.jsonPrimitive?.content ?: "PENDING",
                    changesCount = changesList.size,
                    unmatchedCount = unmatchedList.size,
                    changes = TrackerStorageHelper.jsonArrayToMapList(changesList),
                    unmatched = TrackerStorageHelper.jsonArrayToMapList(unmatchedList),
                )
            }
        } catch (e: IOException) {
            System.err.println("Warning: tracker.py proposals fallback failed: ${e.message}")
            null
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            System.err.println("Warning: tracker.py proposals fallback interrupted: ${e.message}")
            null
        } catch (e: SerializationException) {
            System.err.println("Warning: tracker.py proposals JSON parse failed: ${e.message}")
            null
        } catch (e: IllegalArgumentException) {
            System.err.println("Warning: tracker.py proposals output invalid: ${e.message}")
            null
        }
    }

    private fun loadProposalsFromCache(repoRoot: File): List<ProposalRecord> {
        val cacheFile = TrackerStorageHelper.findCacheFile(repoRoot) ?: return emptyList()
        return try {
            val rootObj = TrackerStorageHelper.jsonParser.parseToJsonElement(cacheFile.readText()).jsonObject
            val pendingArray = rootObj["pendingProposals"]?.jsonArray ?: return emptyList()
            pendingArray.map { el ->
                val obj = el.jsonObject
                val changesArray = obj["changes"] as? JsonArray
                val unmatchedArray = obj["unmatched"] as? JsonArray
                val changesCount = obj["changes"]?.jsonPrimitive?.intOrNull ?: changesArray?.size ?: 0
                val unmatchedCount = obj["unmatched"]?.jsonPrimitive?.intOrNull ?: unmatchedArray?.size ?: 0
                ProposalRecord(
                    proposalId = obj["proposalId"]?.jsonPrimitive?.content.orEmpty(),
                    createdAt = obj["createdAt"]?.jsonPrimitive?.content.orEmpty(),
                    state = "PENDING",
                    changesCount = changesCount,
                    unmatchedCount = unmatchedCount,
                    changes = TrackerStorageHelper.jsonArrayToMapList(changesArray),
                    unmatched = TrackerStorageHelper.jsonArrayToMapList(unmatchedArray),
                )
            }.sortedByDescending { it.createdAt }
        } catch (e: IOException) {
            System.err.println("Warning: could not read proposals from cache: ${e.message}")
            emptyList()
        } catch (e: SerializationException) {
            System.err.println("Warning: could not parse cached proposals: ${e.message}")
            emptyList()
        } catch (e: IllegalArgumentException) {
            System.err.println("Warning: invalid cached proposals structure: ${e.message}")
            emptyList()
        }
    }

    internal fun openBrowserUrl(app: ApplicationRecord?, applicationId: String, t: Terminal): Boolean {
        if (app == null) {
            t.println(red("Application not found: $applicationId"))
            return false
        }
        val targetUrl = app.jobUrl.ifEmpty { app.jobApplicationUrl }
        if (targetUrl.isBlank()) {
            t.println(yellow("No URL recorded for application: $applicationId"))
            return false
        }

        t.println(cyan("Opening browser: $targetUrl"))
        return try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(targetUrl))
            } else {
                val os = System.getProperty("os.name").lowercase()
                val cmd = if (os.contains("mac")) listOf("open", targetUrl) else listOf("xdg-open", targetUrl)
                ProcessBuilder(cmd).start()
            }
            true
        } catch (e: IOException) {
            t.println(red("Failed to open browser: ${e.message}"))
            false
        } catch (e: UnsupportedOperationException) {
            t.println(red("Failed to open browser: ${e.message}"))
            false
        } catch (e: SecurityException) {
            t.println(red("Failed to open browser: ${e.message}"))
            false
        } catch (e: IllegalArgumentException) {
            t.println(red("Failed to open browser: ${e.message}"))
            false
        }
    }

    internal fun queueRecalculation(
        app: ApplicationRecord?,
        applicationId: String,
        repoRoot: File,
        t: Terminal,
    ): Boolean {
        if (app == null) {
            t.println(red("Application not found: $applicationId"))
            return false
        }

        val queueFile = File(repoRoot, ".recalc_queue")
        val nowIso = Instant.now().toString()
        val requestJson = """
        {
          "schemaVersion": $RECALC_SCHEMA_VERSION,
          "kind": "fit-recalculation",
          "requestedAt": "$nowIso",
          "applicationId": "${app.id}",
          "company": "${app.company}",
          "role": "${app.role}",
          "currentFitRating": "${app.fitRating}"
        }
        """.trimIndent()

        return try {
            queueFile.writeText(requestJson + "\n")
            t.println(green("✔ Queued fit recalculation for ${app.id} to .recalc_queue"))
            true
        } catch (e: IOException) {
            t.println(red("Failed to write .recalc_queue: ${e.message}"))
            false
        } catch (e: SecurityException) {
            t.println(red("Failed to write .recalc_queue: ${e.message}"))
            false
        }
    }

    private fun <T> handleFirestoreFallback(
        operation: String,
        error: Throwable,
        onOfflineFallback: () -> Unit,
    ): T? {
        System.err.println("Warning: Firestore $operation failed (${error.message}); using cache fallback")
        onOfflineFallback()
        return null
    }
}
