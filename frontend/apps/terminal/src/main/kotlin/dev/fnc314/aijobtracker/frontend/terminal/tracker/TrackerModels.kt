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

/**
 * Terminal view model representing a tracked job application record.
 */
internal data class ApplicationRecord(
  /** Canonical application document identifier. */
  internal val id: String,
  /** Target company display name. */
  internal val company: String,
  /** Target role title. */
  internal val role: String,
  /** Current application lifecycle status. */
  internal val status: String,
  /** Formatted fit rating summary string. */
  internal val fitRating: String,
  /** Whether the application is still active/open. */
  internal val isOpen: Boolean,
  /** Source channel through which the role was discovered or submitted. */
  internal val channel: String,
  /** Role location or remote policy description. */
  internal val location: String,
  /** Canonical job posting URL. */
  internal val jobUrl: String,
  /** Direct application portal URL, if distinct from [jobUrl]. */
  internal val jobApplicationUrl: String,
  /** Stable UUID associated with the application record. */
  internal val uuid: String,
  /** Gmail message identifiers linked as evidence for this application. */
  internal val emailMessageIds: List<String>,
  /** Arbitrary classification tags assigned to this application. */
  internal val tags: List<String>,
  /** Formatted activity or submission date string. */
  internal val date: String,
  /** Underlying raw document field map for inspection views. */
  internal val rawData: Map<String, Any?> = emptyMap(),
  /** Parsed interview stage progression details, if available. */
  internal val interviewProgress: InterviewProgress? = null,
)

/**
 * Terminal view model representing a single chronological application timeline event.
 */
internal data class TimelineEventRecord(
  /** ISO-8601 timestamp when the event occurred. */
  internal val ts: String,
  /** Event category or action type. */
  internal val type: String,
  /** Actor that initiated or recorded the event. */
  internal val actor: String,
  /** Linked Gmail message identifier, if the event originated from email evidence. */
  internal val emailMessageId: String,
  /** Free-text note describing the event. */
  internal val note: String,
)

/**
 * Terminal view model representing a staged Gmail sync proposal awaiting user review.
 */
internal data class ProposalRecord(
  /** Unique proposal document identifier. */
  internal val proposalId: String,
  /** ISO-8601 timestamp when the proposal was created. */
  internal val createdAt: String,
  /** Current proposal review state. */
  internal val state: String,
  /** Number of proposed application updates included in this proposal. */
  internal val changesCount: Int,
  /** Number of unmatched email items included in this proposal. */
  internal val unmatchedCount: Int,
  /** Whether this proposal is currently enabled for application. */
  internal val enabled: Boolean = false,
  /** Raw change entries proposed for tracked applications. */
  internal val changes: List<Map<String, Any?>> = emptyList(),
  /** Raw unmatched email entries discovered during sync. */
  internal val unmatched: List<Map<String, Any?>> = emptyList(),
)

/**
 * Terminal view model representing a synced email message used as application evidence.
 */
internal data class EmailRecord(
  /** Unique Gmail message identifier. */
  internal val id: String,
  /** Sender display string or email address. */
  internal val from: String,
  /** Email subject line. */
  internal val subject: String,
  /** Short message body preview snippet. */
  internal val snippet: String,
  /** ISO-8601 timestamp when the message was received. */
  internal val receivedAt: String,
  /** Assigned evidence classification status. */
  internal val status: String,
  /** Linked job application identifier, or `null` if unlinked. */
  internal val applicationId: String?,
  /** Linked company identifier, or `null` if unlinked. */
  internal val companyId: String?,
)

/**
 * Filesystem and JSON parsing helpers shared across terminal tracker components.
 */
internal object TrackerStorageHelper {
  /** Lenient [Json] parser configured to ignore unknown keys when reading cache files. */
  internal val jsonParser: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  /** Walks parent directories from the working directory to locate the repository root. */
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

  /** Locates the local `generated/tracker-cache.json` file relative to [repoRoot] or the current directory. */
  internal fun findCacheFile(repoRoot: File): File? = listOf(
    File(repoRoot, "generated/tracker-cache.json"),
    File("generated/tracker-cache.json"),
    File("../generated/tracker-cache.json"),
    File("../../generated/tracker-cache.json"),
    File("../../../generated/tracker-cache.json"),
  ).firstOrNull { it.exists() }

  /** Converts a [JsonArray] of JSON objects into a list of string-keyed maps. */
  internal fun jsonArrayToMapList(arr: JsonArray?): List<Map<String, Any?>> {
    if (arr == null) return emptyList()
    return arr.mapNotNull { el -> (el as? JsonObject)?.let(::jsonObjectToMap) }
  }

  /** Recursively converts a [JsonObject] into a standard Kotlin map of primitive, list, and map values. */
  internal fun jsonObjectToMap(obj: JsonObject): Map<String, Any?> = obj.mapValues { (_, v) ->
    when (v) {
      is JsonPrimitive -> {
        v.booleanOrNull ?: v.intOrNull ?: v.longOrNull ?: v.content
      }

      is JsonObject -> {
        jsonObjectToMap(v)
      }

      is JsonArray -> {
        v.map { el ->
          when (el) {
            is JsonPrimitive -> el.booleanOrNull ?: el.intOrNull ?: el.content
            is JsonObject -> jsonObjectToMap(el)
            else -> el.toString()
          }
        }
      }

      else -> {
        v.toString()
      }
    }
  }
}
