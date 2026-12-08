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

internal class NetworkScrapeResultDataSourceImpl(
  private val client: HttpClient,
  private val baseUrl: String = RemoteNetworkConfig.baseUrl,
  private val apiKey: String? = RemoteNetworkConfig.apiKey,
) : ScrapeResultDataSource {
  override suspend fun getPostingDetail(postingId: String): ScrapePostingDetail? {
    val cachedResponse = client.get(endpoint("/scrape/postings/$postingId")) { authenticate() }
    if (cachedResponse.status == HttpStatusCode.NotFound) return null
    cachedResponse.requireSuccess()
    val cachedPosting = cachedResponse.body<ScrapePostingDto>()

    val detailResponse = client.post(endpoint("/scrape/postings/$postingId/detail")) { authenticate() }
    if (detailResponse.status == HttpStatusCode.NotFound) return cachedPosting.toDetail()
    detailResponse.requireSuccess()
    return detailResponse.body<PortalDetailResponseDto>().posting.toDetail()
  }

  override suspend fun rankPosting(postingId: String): ScrapePostingDetail? {
    val response = client.post(endpoint("/scrape/postings/$postingId/rank")) {
      authenticate()
      contentType(ContentType.Application.Json)
      setBody(ScrapeRankRequestDto(useAi = true))
    }
    if (response.status == HttpStatusCode.NotFound) return null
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

@Serializable
private data class PortalDetailResponseDto(@SerialName("posting") val posting: ScrapePostingDto)

@Serializable
private data class ScrapeRankRequestDto(@SerialName("useAi") val useAi: Boolean)

@Serializable
private data class ScrapeRankResponseDto(@SerialName("posting") val posting: ScrapePostingDto)

@Serializable
private data class ScrapeStatusPatchDto(@SerialName("status") val status: String)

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
  @SerialName("keyRequirements") val keyRequirements: List<String> = emptyList(),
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
private data class ScrapeEvaluationDto(
  @SerialName("fitRating") val fitRating: Int = 0,
  @SerialName("quickFitBand") val quickFitBand: String = "",
  @SerialName("verdict") val verdict: String = "",
)

@Serializable
private data class ScrapeSourceDto(@SerialName("portal") val portal: String = "")

@Serializable
private data class ScrapeLinksDto(
  @SerialName("source") val source: String = "",
  @SerialName("normalized") val normalized: String = "",
  @SerialName("canonicalApply") val canonicalApply: String = "",
  @SerialName("recruiterSearch") val recruiterSearch: String = "",
  @SerialName("peerSearch") val peerSearch: String = "",
)
