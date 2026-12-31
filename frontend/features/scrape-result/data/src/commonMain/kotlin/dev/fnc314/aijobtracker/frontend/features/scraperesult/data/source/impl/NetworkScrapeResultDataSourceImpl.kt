package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.ScrapeResultDataSource
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingLink
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val MAX_FIT_SCORE = 100

/** Ktor-backed [ScrapeResultDataSource] calling the backend scrape posting endpoints. */
internal class NetworkScrapeResultDataSourceImpl(
  private val client: HttpClient,
  private val baseUrl: String = RemoteNetworkConfig.baseUrl,
  private val apiKey: String? = RemoteNetworkConfig.apiKey,
) : ScrapeResultDataSource {
  override suspend fun getPostingDetail(postingId: String): ScrapePostingDetail? {
    val cachedResponse = client.get(endpoint("/scrape/postings/$postingId")) { authenticate() }
    if (cachedResponse.status == HttpStatusCode.NotFound) {
      return null
    }
    cachedResponse.requireSuccess()
    val cachedPosting = cachedResponse.body<ScrapePostingDto>()

    val detailResponse = client.post(endpoint("/scrape/postings/$postingId/detail")) { authenticate() }
    if (detailResponse.status == HttpStatusCode.NotFound) {
      return cachedPosting.toDetail()
    }
    detailResponse.requireSuccess()
    return detailResponse.body<PortalDetailResponseDto>().posting.toDetail()
  }

  override suspend fun rankPosting(postingId: String): ScrapePostingDetail? {
    val response = client.post(endpoint("/scrape/postings/$postingId/rank")) {
      authenticate()
      contentType(ContentType.Application.Json)
      setBody(ScrapeRankRequestDto(useAi = true))
    }
    if (response.status == HttpStatusCode.NotFound) {
      return null
    }
    response.requireSuccess()
    return response.body<ScrapeRankResponseDto>().posting.toDetail()
  }

  override suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus) {
    client.patch(endpoint("/scrape/postings/$postingId/status")) {
      authenticate()
      contentType(ContentType.Application.Json)
      setBody(ScrapeStatusPatchDto(status = status.toApiStatus()))
    }.requireSuccess()
  }

  private fun endpoint(path: String): String = "${baseUrl.trimEnd('/')}$path"

  private fun HttpRequestBuilder.authenticate() {
    apiKey?.takeIf(String::isNotBlank)?.let { header(RemoteNetworkConfig.API_KEY_HEADER, it) }
  }
}

private suspend fun HttpResponse.requireSuccess() {
  if (!status.isSuccess()) {
    val body = bodyAsText()
    AppLogger.e("NetScrapeResultDS") { "Scrape API request failed (${status.value}): $body" }
    throw IllegalStateException("Scrape API request failed (${status.value}): $body")
  }
}

private fun ScrapePostingDto.toDetail(): ScrapePostingDetail {
  val recruiterLink = links.recruiterSearch.toPostingLink("Recruiters at ${company.name}")
  val teamLink = links.peerSearch.toPostingLink("Team at ${company.name}")
  return ScrapePostingDetail(
    postingId = uuid.ifBlank { id },
    role = role.title,
    employer = company.name,
    location = listOf(location.raw, location.workMode.takeIf(String::isNotBlank))
      .filterNotNull()
      .distinct()
      .joinToString(" · "),
    fitScore = evaluation.fitRating.coerceIn(0, MAX_FIT_SCORE),
    source = displayName(source.portal),
    url = links.linksUrl,
    recruiters = listOfNotNull(recruiterLink),
    teamPeers = listOfNotNull(teamLink),
    fitAssessment = evaluation.verdict.ifBlank { evaluation.quickFitBand },
    matchingSkills = keyRequirements,
    description = description,
  )
}

private val ScrapeLinksDto.linksUrl: String
  get() = canonicalApply.ifBlank { normalized.ifBlank { source } }

private fun String.toPostingLink(label: String): ScrapePostingLink? =
  takeIf { it.startsWith("https://") || it.startsWith("http://") }
    ?.let { ScrapePostingLink(label = label, url = it) }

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

/** Response wrapper containing a single scraped posting detail payload. */
@Serializable
private data class PortalDetailResponseDto(
  /** Detailed posting payload returned by the backend. */
  @SerialName("posting")
  internal val posting: ScrapePostingDto,
)

/** Request body for triggering fit ranking on a scraped posting. */
@Serializable
private data class ScrapeRankRequestDto(
  /** Whether AI-powered evaluation should be executed when ranking. */
  @SerialName("useAi")
  internal val useAi: Boolean,
)

/** Response wrapper returning a re-ranked scraped posting payload. */
@Serializable
private data class ScrapeRankResponseDto(
  /** Updated posting payload after ranking completes. */
  @SerialName("posting")
  internal val posting: ScrapePostingDto,
)

/** Request body for patching the triage status of a scraped posting. */
@Serializable
private data class ScrapeStatusPatchDto(
  /** Serialized API status value to persist for the posting. */
  @SerialName("status")
  internal val status: String,
)

/** Wire DTO representing a detailed scraped job posting from the backend API. */
@Serializable
private data class ScrapePostingDto(
  /** Legacy or portal-scoped identifier for the posting. */
  @SerialName("id")
  internal val id: String = "",
  /** Stable UUID assigned to the scraped posting. */
  @SerialName("uuid")
  internal val uuid: String = "",
  /** Role metadata extracted for the posting. */
  @SerialName("role")
  internal val role: ScrapeRoleDto = ScrapeRoleDto(),
  /** Company metadata extracted for the posting. */
  @SerialName("company")
  internal val company: ScrapeCompanyDto = ScrapeCompanyDto(),
  /** Location and work-mode metadata for the posting. */
  @SerialName("location")
  internal val location: ScrapeLocationDto = ScrapeLocationDto(),
  /** Fit evaluation metrics and verdict for the posting. */
  @SerialName("evaluation")
  internal val evaluation: ScrapeEvaluationDto = ScrapeEvaluationDto(),
  /** Source portal metadata for the posting. */
  @SerialName("source")
  internal val source: ScrapeSourceDto = ScrapeSourceDto(),
  /** Apply and networking links associated with the posting. */
  @SerialName("links")
  internal val links: ScrapeLinksDto = ScrapeLinksDto(),
  /** Extracted key requirements and matching skills. */
  @SerialName("keyRequirements")
  internal val keyRequirements: List<String> = emptyList(),
  /** Full job description body text. */
  @SerialName("description")
  internal val description: String = "",
)

/** Wire DTO representing role metadata within a scraped posting. */
@Serializable
private data class ScrapeRoleDto(
  /** Job title of the scraped role. */
  @SerialName("title")
  internal val title: String = "",
)

/** Wire DTO representing employer metadata within a scraped posting. */
@Serializable
private data class ScrapeCompanyDto(
  /** Employer display name. */
  @SerialName("name")
  internal val name: String = "",
)

/** Wire DTO representing location and work-mode metadata within a scraped posting. */
@Serializable
private data class ScrapeLocationDto(
  /** Raw location text from the posting. */
  @SerialName("raw")
  internal val raw: String = "",
  /** Work-mode indicator such as remote, hybrid, or onsite. */
  @SerialName("workMode")
  internal val workMode: String = "",
)

/** Wire DTO representing fit evaluation metrics and verdict within a scraped posting. */
@Serializable
private data class ScrapeEvaluationDto(
  /** Numeric fit score from 0 to 100. */
  @SerialName("fitRating")
  internal val fitRating: Int = 0,
  /** Heuristic quick-fit band label. */
  @SerialName("quickFitBand")
  internal val quickFitBand: String = "",
  /** Detailed fit verdict narrative. */
  @SerialName("verdict")
  internal val verdict: String = "",
)

/** Wire DTO representing originating portal metadata within a scraped posting. */
@Serializable
private data class ScrapeSourceDto(
  /** Identifier of the portal that yielded the posting. */
  @SerialName("portal")
  internal val portal: String = "",
)

/** Wire DTO representing apply and networking links within a scraped posting. */
@Serializable
private data class ScrapeLinksDto(
  /** Original raw posting URL from the source portal. */
  @SerialName("source")
  internal val source: String = "",
  /** Normalized posting URL. */
  @SerialName("normalized")
  internal val normalized: String = "",
  /** Canonical application URL if resolved. */
  @SerialName("canonicalApply")
  internal val canonicalApply: String = "",
  /** Search URL for recruiters at the hiring company. */
  @SerialName("recruiterSearch")
  internal val recruiterSearch: String = "",
  /** Search URL for engineering peers at the hiring company. */
  @SerialName("peerSearch")
  internal val peerSearch: String = "",
)
