package dev.fnc314.aijobtracker.frontend.terminal.tracker

import dev.fnc314.aijobtracker.records.parser.InterviewProgress
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.io.File

internal data class ApplicationRecord(
    val id: String,
    val company: String,
    val role: String,
    val status: String,
    val fitRating: String,
    val isOpen: Boolean,
    val channel: String,
    val location: String,
    val jobUrl: String,
    val jobApplicationUrl: String,
    val uuid: String,
    val emailMessageIds: List<String>,
    val tags: List<String>,
    val date: String,
    val rawData: Map<String, Any?> = emptyMap(),
    val interviewProgress: InterviewProgress? = null,
)

internal data class TimelineEventRecord(
    val ts: String,
    val type: String,
    val actor: String,
    val emailMessageId: String,
    val note: String,
)

internal data class ProposalRecord(
    val proposalId: String,
    val createdAt: String,
    val state: String,
    val changesCount: Int,
    val unmatchedCount: Int,
    var enabled: Boolean = false,
    val changes: List<Map<String, Any?>> = emptyList(),
    val unmatched: List<Map<String, Any?>> = emptyList(),
)

internal data class EmailRecord(
    val id: String,
    val from: String,
    val subject: String,
    val snippet: String,
    val receivedAt: String,
    val status: String,
    val applicationId: String?,
    val companyId: String?,
)

internal object TrackerStorageHelper {
    internal val jsonParser: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    internal fun findRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "mise.toml").exists() || File(cur, "settings.gradle.kts").exists()) {
                return cur
            }
            cur = cur.parentFile
        }
        return File(".").canonicalFile
    }

    internal fun findCacheFile(repoRoot: File): File? = listOf(
        File(repoRoot, "generated/tracker-cache.json"),
        File("generated/tracker-cache.json"),
        File("../generated/tracker-cache.json"),
        File("../../generated/tracker-cache.json"),
        File("../../../generated/tracker-cache.json"),
    ).firstOrNull { it.exists() }

    internal fun jsonArrayToMapList(arr: JsonArray?): List<Map<String, Any?>> {
        if (arr == null) return emptyList()
        return arr.mapNotNull { el -> (el as? JsonObject)?.let(::jsonObjectToMap) }
    }

    internal fun jsonObjectToMap(obj: JsonObject): Map<String, Any?> = obj.mapValues { (_, v) ->
        when (v) {
            is JsonPrimitive -> v.booleanOrNull ?: v.intOrNull ?: v.longOrNull ?: v.content
            is JsonObject -> jsonObjectToMap(v)
            is JsonArray -> v.map { el ->
                when (el) {
                    is JsonPrimitive -> el.booleanOrNull ?: el.intOrNull ?: el.content
                    is JsonObject -> jsonObjectToMap(el)
                    else -> el.toString()
                }
            }
            else -> v.toString()
        }
    }
}
