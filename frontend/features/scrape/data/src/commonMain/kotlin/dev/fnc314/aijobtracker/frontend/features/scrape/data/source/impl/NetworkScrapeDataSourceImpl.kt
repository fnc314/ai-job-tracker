package dev.fnc314.aijobtracker.frontend.features.scrape.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.ScrapeDataSource
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

private const val MAX_FIT_SCORE = 100
private const val SCRAPE_JOB_POLL_INTERVAL_MS = 2_000L

/**
 * Default [ScrapeDataSource] communicating with the backend scrape HTTP endpoints via Ktor.
 */
internal class NetworkScrapeDataSourceImpl(
  private val client: HttpClient,
  private val baseUrl: String = RemoteNetworkConfig.baseUrl,
  private val apiKey: String? = RemoteNetworkConfig.apiKey,
) : ScrapeDataSource {
  override suspend fun getPortalOptions(): List<ScrapePortalOption> {
    val response = client.get(endpoint("/skills")) { authenticate() }
    response.requireSuccess()
    return response.body<List<SkillDescriptorDto>>()
      .filter { descriptor -> descriptor.id.endsWith("-search") }
      .map { descriptor -> ScrapePortalOption(descriptor.id, displayName(descriptor.id)) }
      .sortedBy(ScrapePortalOption::name)
  }

  override suspend fun getSessions(): List<ScrapeSessionSummary> {
    val response = client.get(endpoint("/scrape/sessions?limit=30")) { authenticate() }
    response.requireSuccess()
    val sessions = response.body<ScrapeSessionListDto>().sessions
    return coroutineScope {
      sessions.map { session ->
        async {
          val detail = getSessionDetail(session.sessionId)
          session.toSummary(detail.postings)
        }
      }.awaitAll()
    }
  }

  override suspend fun getPostings(sessionId: String): List<ScrapedPostingCard> {
    val detail = getSessionDetail(sessionId)
    return detail.postings.map { posting ->
      posting.toCard(detail.postingStatuses[posting.uuid] ?: detail.postingStatuses[posting.id])
    }
  }

  override suspend fun launch(
    config: ScrapeLaunchConfig,
    onProgress: (completedPortals: Int, totalPortals: Int) -> Unit,
  ): String {
    val response = client.post(endpoint("/jobs/scrape?async=true")) {
      authenticate()
      contentType(ContentType.Application.Json)
      setBody(
        ScrapeLaunchRequestDto(
          query = config.roleKeywords.firstOrNull().orEmpty(),
          terms = config.roleKeywords,
          searches = config.selectedPortals,
          includeRemote = config.includeRemote,
        ),
      )
    }
    response.requireSuccess()
    val launchResponse = SCRAPE_JOB_JSON.parseToJsonElement(response.bodyAsText()).jsonObject
    val jobId = launchResponse.jobId()
    if (jobId != null) {
      launchResponse.emitProgress(config.selectedPortals.size, onProgress)
      return awaitScrapeJob(jobId, config.selectedPortals.size, onProgress)
    }
    return launchResponse.sessionId()
      ?: error("Scrape API response did not contain a session or job identifier")
  }

  override suspend fun archive(sessionId: String) {
    client.delete(endpoint("/scrape/sessions/$sessionId")) { authenticate() }.requireSuccess()
  }

  override suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus) {
    client.patch(endpoint("/scrape/postings/$postingId/status")) {
      authenticate()
      contentType(ContentType.Application.Json)
      setBody(ScrapeStatusPatchDto(status = status.toApiStatus()))
    }.requireSuccess()
  }

  override suspend fun rankPosting(postingId: String): ScrapedPostingCard? {
    val response = client.post(endpoint("/scrape/postings/$postingId/rank")) {
      authenticate()
      contentType(ContentType.Application.Json)
      setBody(ScrapeRankRequestDto(useAi = true))
    }
    response.requireSuccess()
    val posting = response.body<ScrapeRankResponseDto>().posting
    return posting.toCard(status = "REVIEWED").copy(status = ScrapedPostingStatus.Ranked, isNew = false)
  }

  private suspend fun getSessionDetail(sessionId: String): ScrapeSessionDetailDto {
    val response = client.get(endpoint("/scrape/sessions/$sessionId")) { authenticate() }
    response.requireSuccess()
    return response.body()
  }

  private suspend fun awaitScrapeJob(
    jobId: String,
    totalPortals: Int,
    onProgress: (completedPortals: Int, totalPortals: Int) -> Unit,
  ): String {
    while (true) {
      delay(SCRAPE_JOB_POLL_INTERVAL_MS)
      val response = client.get(endpoint("/scrape/jobs/$jobId")) { authenticate() }
      response.requireSuccess()
      val snapshot = SCRAPE_JOB_JSON.parseToJsonElement(response.bodyAsText()).jsonObject
      snapshot.emitProgress(totalPortals, onProgress)
      when (snapshot.string("status")?.uppercase()) {
        "SUCCESS", "COMPLETED" -> {
          return snapshot.sessionId()
            ?: error("Scrape job '$jobId' succeeded without a session identifier")
        }

        "FAILED" -> {
          throw IllegalStateException(
            snapshot.string("message") ?: snapshot.string("error") ?: "Scrape job '$jobId' failed",
          )
        }
      }
    }
  }

  private fun endpoint(path: String): String = "${baseUrl.trimEnd('/')}$path"

  private fun HttpRequestBuilder.authenticate() {
    apiKey?.takeIf(String::isNotBlank)?.let { header(RemoteNetworkConfig.API_KEY_HEADER, it) }
  }
}

private fun JsonObject.jobId(): String? {
  val jobId = string("jobId") ?: (this["job"] as? JsonObject)?.string("jobId")
  return jobId?.takeIf(String::isNotBlank)
}

private fun JsonObject.sessionId(): String? {
  val session = this["session"] as? JsonObject
  val result = this["result"] as? JsonObject
  val sessionId = session?.string("sessionId")
    ?: string("sessionId")
    ?: result?.string("sessionId")
    ?: (result?.get("session") as? JsonObject)?.string("sessionId")
  return sessionId?.takeIf(String::isNotBlank)
}

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.emitProgress(
  fallbackTotalPortals: Int,
  onProgress: (completedPortals: Int, totalPortals: Int) -> Unit,
) {
  val progress = this["progress"] as? JsonObject
  val portals = this["portals"] as? JsonObject
  val completedPortals = (
    (this["completedPortals"] ?: progress?.get("completedPortals")) as? JsonPrimitive
    )?.intOrNull ?: portals?.values?.count { portal ->
    val status = (portal as? JsonObject)?.string("status")?.uppercase()
    status == "COMPLETED" || status == "FAILED"
  }
  val totalPortals = (
    (this["totalPortals"] ?: progress?.get("totalPortals")) as? JsonPrimitive
    )?.intOrNull ?: portals?.size
  if (completedPortals != null || totalPortals != null) {
    onProgress(
      completedPortals ?: 0,
      totalPortals ?: fallbackTotalPortals,
    )
  }
}

private val SCRAPE_JOB_JSON: Json = Json { ignoreUnknownKeys = true }

private suspend fun HttpResponse.requireSuccess() {
  if (!status.isSuccess()) {
    val body = bodyAsText()
    AppLogger.e("NetScrapeDS") { "Scrape API request failed (${status.value}): $body" }
    throw IllegalStateException("Scrape API request failed (${status.value}): $body")
  }
}

private fun ScrapeSessionDto.toSummary(postings: List<ScrapePostingDto>): ScrapeSessionSummary {
  val scores = postings.map { it.evaluation.fitRating }
  return ScrapeSessionSummary(
    sessionId = sessionId,
    createdAtIso = createdAt,
    isImported = triggeredBy.contains("IMPORT", ignoreCase = true),
    portalCount = portals.requested.size,
    discoveredCount = counts.discovered,
    highFitCount = scores.count { it >= HIGH_FIT_THRESHOLD },
    mediumFitCount = scores.count { it in MEDIUM_FIT_THRESHOLD until HIGH_FIT_THRESHOLD },
    lowFitCount = scores.count { it < MEDIUM_FIT_THRESHOLD },
  )
}

private fun ScrapePostingDto.toCard(status: String?): ScrapedPostingCard {
  val currentStatus = status.toUiStatus()
  val locationText = listOf(location.raw, location.workMode.takeIf(String::isNotBlank))
    .filterNotNull()
    .distinct()
    .joinToString(" · ")
  return ScrapedPostingCard(
    postingId = uuid.ifBlank { id },
    role = role.title,
    employer = company.name,
    location = locationText,
    fitScore = evaluation.fitRating.coerceIn(0, MAX_FIT_SCORE),
    source = displayName(source.portal),
    isNew = currentStatus == ScrapedPostingStatus.New,
    url = links.canonicalApply.ifBlank { links.normalized.ifBlank { links.source } },
    description = description,
    status = currentStatus,
  )
}

private fun String?.toUiStatus(): ScrapedPostingStatus = when (this?.uppercase()) {
  "IGNORED", "REJECTED", "SCRAPED_POSTING_STATUS_IGNORED", "SCRAPED_POSTING_STATUS_REJECTED" -> {
    ScrapedPostingStatus.Ignored
  }

  "REVIEWED", "SCRAPED_POSTING_STATUS_REVIEWED" -> {
    ScrapedPostingStatus.Investigating
  }

  "APPLIED", "SCRAPED_POSTING_STATUS_APPLIED" -> {
    ScrapedPostingStatus.ToApply
  }

  else -> {
    ScrapedPostingStatus.New
  }
}

private fun ScrapedPostingStatus.toApiStatus(): String = when (this) {
  ScrapedPostingStatus.New -> "NEW"

  ScrapedPostingStatus.ToApply,
  ScrapedPostingStatus.Investigating,
  ScrapedPostingStatus.Ranked,
  -> "REVIEWED"

  ScrapedPostingStatus.Ignored -> "IGNORED"
}

private fun displayName(portalId: String): String = portalId
  .removeSuffix("-search")
  .split('-')
  .joinToString(" ") { segment -> segment.replaceFirstChar(Char::uppercase) }

private const val HIGH_FIT_THRESHOLD: Int = 85
private const val MEDIUM_FIT_THRESHOLD: Int = 55

/** Wire DTO representing a search skill descriptor returned by `/skills`. */
@Serializable
private data class SkillDescriptorDto(
  /** Skill identifier returned by the backend `/skills` endpoint. */
  @SerialName("id") internal val id: String,
)

/** Response wrapper containing recent scrape session summaries. */
@Serializable
private data class ScrapeSessionListDto(
  /** List of recent scrape session descriptors. */
  @SerialName("sessions") internal val sessions: List<ScrapeSessionDto> = emptyList(),
)

/** Response wrapper containing a scrape session together with its postings and statuses. */
@Serializable
private data class ScrapeSessionDetailDto(
  /** Metadata for the requested scrape session. */
  @SerialName("session") internal val session: ScrapeSessionDto,
  /** Postings discovered during the scrape session. */
  @SerialName("postings") internal val postings: List<ScrapePostingDto> = emptyList(),
  /** Map from posting UUID/ID to its persisted triage status. */
  @SerialName("postingStatuses") internal val postingStatuses: Map<String, String> = emptyMap(),
)

/** Wire DTO representing metadata and summary counts for a scrape session. */
@Serializable
private data class ScrapeSessionDto(
  /** Unique identifier of the scrape session. */
  @SerialName("sessionId") internal val sessionId: String = "",
  /** ISO-8601 creation timestamp of the scrape session. */
  @SerialName("createdAt") internal val createdAt: String = "",
  /** Source or actor that triggered the scrape session. */
  @SerialName("triggeredBy") internal val triggeredBy: String = "",
  /** Portal configuration metadata for the session. */
  @SerialName("portals") internal val portals: ScrapePortalsDto = ScrapePortalsDto(),
  /** Aggregate discovery counts for the session. */
  @SerialName("counts") internal val counts: ScrapeCountsDto = ScrapeCountsDto(),
)

/** Wire DTO listing portal identifiers requested for a scrape session. */
@Serializable
private data class ScrapePortalsDto(
  /** Portal identifiers requested for the scrape run. */
  @SerialName("requested") internal val requested: List<String> = emptyList(),
)

/** Wire DTO holding aggregate discovery counts for a scrape session. */
@Serializable
private data class ScrapeCountsDto(
  /** Total number of postings discovered in the session. */
  @SerialName("discovered") internal val discovered: Int = 0,
)

/** Wire DTO representing a scraped job posting returned by the scrape API. */
@Serializable
private data class ScrapePostingDto(
  /** Raw posting identifier. */
  @SerialName("id") internal val id: String = "",
  /** Canonical UUID of the posting. */
  @SerialName("uuid") internal val uuid: String = "",
  /** Role title payload. */
  @SerialName("role") internal val role: ScrapeRoleDto = ScrapeRoleDto(),
  /** Employer payload. */
  @SerialName("company") internal val company: ScrapeCompanyDto = ScrapeCompanyDto(),
  /** Location and work-mode payload. */
  @SerialName("location") internal val location: ScrapeLocationDto = ScrapeLocationDto(),
  /** Fit evaluation payload. */
  @SerialName("evaluation") internal val evaluation: ScrapeEvaluationDto = ScrapeEvaluationDto(),
  /** Originating portal metadata. */
  @SerialName("source") internal val source: ScrapeSourceDto = ScrapeSourceDto(),
  /** URL links associated with the posting. */
  @SerialName("links") internal val links: ScrapeLinksDto = ScrapeLinksDto(),
  /** Plain-text or markdown posting description. */
  @SerialName("description") internal val description: String = "",
)

/** Wire DTO representing role metadata within a scraped posting. */
@Serializable
private data class ScrapeRoleDto(
  /** Job title string. */
  @SerialName("title") internal val title: String = "",
)

/** Wire DTO representing employer metadata within a scraped posting. */
@Serializable
private data class ScrapeCompanyDto(
  /** Hiring company name. */
  @SerialName("name") internal val name: String = "",
)

/** Wire DTO representing location and work-mode metadata within a scraped posting. */
@Serializable
private data class ScrapeLocationDto(
  /** Raw display location string. */
  @SerialName("raw") internal val raw: String = "",
  /** Work-mode label such as Remote or Hybrid. */
  @SerialName("workMode") internal val workMode: String = "",
)

/** Wire DTO representing fit evaluation score metadata within a scraped posting. */
@Serializable
private data class ScrapeEvaluationDto(
  /** Numeric fit rating score for the posting. */
  @SerialName("fitRating") internal val fitRating: Int = 0,
)

/** Wire DTO representing originating portal metadata within a scraped posting. */
@Serializable
private data class ScrapeSourceDto(
  /** Source portal identifier. */
  @SerialName("portal") internal val portal: String = "",
)

/** Wire DTO representing URL links associated with a scraped posting. */
@Serializable
private data class ScrapeLinksDto(
  /** Original source URL. */
  @SerialName("source") internal val source: String = "",
  /** Normalized posting URL. */
  @SerialName("normalized") internal val normalized: String = "",
  /** Direct canonical application URL. */
  @SerialName("canonicalApply") internal val canonicalApply: String = "",
)

/** Request body for launching a new scrape session on the backend. */
@Serializable
private data class ScrapeLaunchRequestDto(
  /** Primary search query string. */
  @SerialName("query") internal val query: String,
  /** Full list of role keyword search terms. */
  @SerialName("terms") internal val terms: List<String>,
  /** Selected portal search skill identifiers. */
  @SerialName("searches") internal val searches: List<String>,
  /** Whether to include remote roles in the scrape. */
  @SerialName("includeRemote") internal val includeRemote: Boolean,
  /** Whether discovered postings should be recorded as seen. */
  @SerialName("saveSeen") internal val saveSeen: Boolean = true,
)

/** Request body for patching the triage status of a scraped posting. */
@Serializable
private data class ScrapeStatusPatchDto(
  /** Serialized target posting status value. */
  @SerialName("status") internal val status: String,
)

/** Request body for triggering fit ranking on a scraped posting. */
@Serializable
private data class ScrapeRankRequestDto(
  /** Whether to invoke AI-backed fit scoring. */
  @SerialName("useAi") internal val useAi: Boolean,
)

/** Response wrapper returning an updated posting payload after fit ranking. */
@Serializable
private data class ScrapeRankResponseDto(
  /** Updated posting payload returned after ranking. */
  @SerialName("posting") internal val posting: ScrapePostingDto,
)
