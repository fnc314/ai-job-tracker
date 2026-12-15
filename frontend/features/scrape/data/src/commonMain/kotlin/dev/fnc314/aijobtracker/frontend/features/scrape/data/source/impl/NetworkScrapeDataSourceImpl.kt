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
        "SUCCESS", "COMPLETED" -> return snapshot.sessionId()
          ?: error("Scrape job '$jobId' succeeded without a session identifier")

        "FAILED" -> throw IllegalStateException(
          snapshot.string("message") ?: snapshot.string("error") ?: "Scrape job '$jobId' failed",
        )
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

@Serializable
private data class SkillDescriptorDto(@SerialName("id") val id: String)

@Serializable
private data class ScrapeSessionListDto(@SerialName("sessions") val sessions: List<ScrapeSessionDto> = emptyList())

@Serializable
private data class ScrapeSessionDetailDto(
  @SerialName("session") val session: ScrapeSessionDto,
  @SerialName("postings") val postings: List<ScrapePostingDto> = emptyList(),
  @SerialName("postingStatuses") val postingStatuses: Map<String, String> = emptyMap(),
)

@Serializable
private data class ScrapeSessionDto(
  @SerialName("sessionId") val sessionId: String = "",
  @SerialName("createdAt") val createdAt: String = "",
  @SerialName("triggeredBy") val triggeredBy: String = "",
  @SerialName("portals") val portals: ScrapePortalsDto = ScrapePortalsDto(),
  @SerialName("counts") val counts: ScrapeCountsDto = ScrapeCountsDto(),
)

@Serializable
private data class ScrapePortalsDto(@SerialName("requested") val requested: List<String> = emptyList())

@Serializable
private data class ScrapeCountsDto(@SerialName("discovered") val discovered: Int = 0)

@Serializable
private data class ScrapePostingDto(
  @SerialName("id") val id: String = "",
  @SerialName("uuid") val uuid: String = "",
  @SerialName("role") val role: ScrapeRoleDto = ScrapeRoleDto(),
  @SerialName("company") val company: ScrapeCompanyDto = ScrapeCompanyDto(),
  @SerialName("location") val location: ScrapeLocationDto = ScrapeLocationDto(),
  @SerialName("evaluation") val evaluation: ScrapeEvaluationDto = ScrapeEvaluationDto(),
  @SerialName("source") val source: ScrapeSourceDto = ScrapeSourceDto(),
  @SerialName("links") val links: ScrapeLinksDto = ScrapeLinksDto(),
  @SerialName("description") val description: String = "",
)

@Serializable
private data class ScrapeRoleDto(@SerialName("title") val title: String = "")

@Serializable
private data class ScrapeCompanyDto(@SerialName("name") val name: String = "")

@Serializable
private data class ScrapeLocationDto(
  @SerialName("raw") val raw: String = "",
  @SerialName("workMode") val workMode: String = "",
)

@Serializable
private data class ScrapeEvaluationDto(@SerialName("fitRating") val fitRating: Int = 0)

@Serializable
private data class ScrapeSourceDto(@SerialName("portal") val portal: String = "")

@Serializable
private data class ScrapeLinksDto(
  @SerialName("source") val source: String = "",
  @SerialName("normalized") val normalized: String = "",
  @SerialName("canonicalApply") val canonicalApply: String = "",
)

@Serializable
private data class ScrapeLaunchRequestDto(
  @SerialName("query") val query: String,
  @SerialName("terms") val terms: List<String>,
  @SerialName("searches") val searches: List<String>,
  @SerialName("includeRemote") val includeRemote: Boolean,
  @SerialName("saveSeen") val saveSeen: Boolean = true,
)

@Serializable
private data class ScrapeStatusPatchDto(@SerialName("status") val status: String)

@Serializable
private data class ScrapeRankRequestDto(@SerialName("useAi") val useAi: Boolean)

@Serializable
private data class ScrapeRankResponseDto(@SerialName("posting") val posting: ScrapePostingDto)
