package dev.fnc314.aijobtracker.backend.skills.search.greenhouse

import dev.fnc314.aijobtracker.backend.skills.runtime.SkillHttpClientFactory
import dev.fnc314.aijobtracker.backend.skills.search.core.HtmlTextUtils
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalDetailProvider
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchProvider
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSkillDescriptor
import dev.fnc314.aijobtracker.records.parser.PaginationMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalDetailResponseRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingDatesRecord
import dev.fnc314.aijobtracker.records.parser.PostingEmploymentRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingLocationRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import dev.fnc314.aijobtracker.records.parser.wireKey
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Deterministic Greenhouse job board search and detail skill provider.
 */
public object GreenhouseSearchSkill {
  private const val DATE_PREFIX_LEN: Int = 10
  private val greenhouseUrlRegex = Regex(
    "boards(?:-api)?\\.greenhouse\\.io/(?:v1/boards/)?([^/]+)/jobs/(\\d+)",
    RegexOption.IGNORE_CASE,
  )

  /**
   * Default Greenhouse board tokens queried when `--target` / `-b` is omitted.
   */
  public val DEFAULT_BOARDS: List<String> = listOf(
    "duolingo",
    "figma",
    "reddit",
    "gusto",
    "robinhood",
    "datadog",
    "stripe",
    "pinterest",
    "coinbase",
    "airbnb",
  )

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for Greenhouse public board requests.
   *
   * @param httpClient Ktor [HttpClient] instance.
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.GREENHOUSE].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.GREENHOUSE,
      description = "Search company career boards hosted on Greenhouse ATS",
      defaultTargets = DEFAULT_BOARDS,
      sentinelQuery = "engineer",
      retryWord = "software",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
    )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord =
    coroutineScope {
      val boards = query.targets.ifEmpty { DEFAULT_BOARDS }
      val cutoff = query.jobAgeDays?.takeIf { it > 0 }?.let { Instant.now().minus(it.toLong(), ChronoUnit.DAYS) }
      val groups = boards.map { board ->
        async { fetchBoard(client, board, query, cutoff) }
      }.awaitAll()

      val total = groups.sumOf { it.size }
      val limited = HtmlTextUtils.interleaveResults(groups, query.limit.coerceAtLeast(1))
      PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.GREENHOUSE,
          query = query.query,
          location = query.location,
          targetsSearched = boards,
          pagination = PaginationMetaRecord(page = query.page, count = limited.size, total = total),
        ),
        results = limited,
      )
    }

  private suspend fun fetchBoard(
    client: HttpClient,
    board: String,
    query: PortalSearchQuery,
    cutoff: Instant?,
  ): List<ScrapedPostingRecord> {
    val encoded = URLEncoder.encode(board.trim(), StandardCharsets.UTF_8)
    val response = runCatching {
      client.get("https://boards-api.greenhouse.io/v1/boards/$encoded/jobs")
    }.getOrNull() ?: return emptyList()
    if (!response.status.isSuccess()) {
      return emptyList()
    }

    val root = runCatching { SkillToolJson.parseToJsonElement(response.bodyAsText()).jsonObject }.getOrNull()
      ?: return emptyList()
    val jobs = root["jobs"]?.jsonArray ?: return emptyList()
    val queryLower = query.query.trim().lowercase()
    val locLower = query.location.trim().lowercase()

    return jobs.mapNotNull { el ->
      toPostingOrNull(el.jsonObject, board.trim(), queryLower, locLower, cutoff)
    }
  }

  private fun toPostingOrNull(
    obj: JsonObject,
    board: String,
    queryLower: String,
    locLower: String,
    cutoff: Instant?,
  ): ScrapedPostingRecord? {
    val title = obj.str("title")
    if (title.isBlank()) {
      return null
    }

    val loc = obj["location"]?.jsonObject?.str("name").orEmpty().ifBlank { "Unspecified / Remote" }
    val updatedAtRaw = obj.str("updated_at").ifBlank { obj.str("first_published") }
    if (cutoff != null && updatedAtRaw.isNotBlank()) {
      val parsedTs = runCatching { Instant.parse(updatedAtRaw) }.getOrNull()
      if (parsedTs != null && parsedTs.isBefore(cutoff)) {
        return null
      }
    }

    val matchesQuery = queryLower.isEmpty() || queryLower in title.lowercase() || queryLower in loc.lowercase()
    val matchesLoc = locLower.isEmpty() || locLower in loc.lowercase()
    if (!matchesQuery || !matchesLoc) {
      return null
    }

    val id = obj.str("id")
    val url = obj.str("absolute_url")
    val company = obj.str("company_name").ifBlank { board.replaceFirstChar { it.uppercase() } }
    val content = obj.str("content").takeIf { it.isNotBlank() }?.let(HtmlTextUtils::stripHtmlTags).orEmpty()

    return ScrapedPostingRecord(
      id = id.ifBlank { url.hashCode().toString() },
      source = PostingSourceRecord(
        portal = SkillId.Search.GREENHOUSE.slug,
        channel = SkillId.Search.GREENHOUSE.channel.wireKey,
        board = board,
      ),
      company = PostingCompanyRecord(name = company),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(raw = loc),
      links = PostingLinksRecord(
        source = url,
        normalized = HtmlTextUtils.normalizeUrl(url),
        canonicalApply = url,
      ),
      dates = PostingDatesRecord(posted = updatedAtRaw.take(DATE_PREFIX_LEN)),
      description = content,
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val (board, jobId) = resolveBoardAndId(target, id)
    val encodedBoard = URLEncoder.encode(board, StandardCharsets.UTF_8)
    val encodedId = URLEncoder.encode(jobId, StandardCharsets.UTF_8)
    val response = client.get("https://boards-api.greenhouse.io/v1/boards/$encodedBoard/jobs/$encodedId")
    if (!response.status.isSuccess()) {
      error("Greenhouse job '$jobId' on board '$board' returned HTTP ${response.status.value}")
    }
    val obj = SkillToolJson.parseToJsonElement(response.bodyAsText()).jsonObject
    val posting = toPostingOrNull(obj, board, queryLower = "", locLower = "", cutoff = null)
      ?: error("Malformed Greenhouse detail payload for '$jobId'")
    val department = obj["departments"]?.jsonArray?.firstOrNull()?.jsonObject?.str("name").orEmpty()
    return PortalDetailResponseRecord(
      posting = posting,
      employment = PostingEmploymentRecord(department = department),
    )
  }

  private fun resolveBoardAndId(target: String, id: String?): Pair<String, String> {
    val match = greenhouseUrlRegex.find(target.trim())
    if (match != null) {
      return match.groupValues[1] to match.groupValues[2]
    }
    val jobId = id?.trim()?.takeIf { it.isNotEmpty() }
      ?: error("Greenhouse detail requires a board + jobId or a Greenhouse job URL.")
    return target.trim() to jobId
  }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
