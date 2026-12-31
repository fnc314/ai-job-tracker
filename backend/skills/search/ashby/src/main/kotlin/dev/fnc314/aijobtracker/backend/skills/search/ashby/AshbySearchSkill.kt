package dev.fnc314.aijobtracker.backend.skills.search.ashby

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
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Deterministic Ashby ATS job board search and detail skill provider.
 */
public object AshbySearchSkill {
  private const val DATE_PREFIX_LEN: Int = 10
  private val urlBoardJobRegex = Regex("jobs\\.ashbyhq\\.com/([^/]+)/([^/?#]+)", RegexOption.IGNORE_CASE)

  /**
   * Default Ashby employer board slugs queried when `--target` is omitted.
   */
  public val DEFAULT_BOARDS: List<String> =
    listOf("openai", "ramp", "linear", "retool", "vercel", "cursor", "perplexity", "anthropic")

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for Ashby public posting API requests.
   *
   * @param httpClient Ktor [HttpClient] used for HTTP calls (overridable with `MockEngine` in tests).
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.ASHBY].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.ASHBY,
      description = "Search company career boards hosted on Ashby ATS",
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
      val groups = boards.map { board ->
        async { fetchBoardJobs(client, board, query) }
      }.awaitAll()

      val totalFound = groups.sumOf { it.size }
      val limited = HtmlTextUtils.interleaveResults(groups, query.limit.coerceAtLeast(1))
      PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.ASHBY,
          query = query.query,
          location = query.location,
          targetsSearched = boards,
          pagination = PaginationMetaRecord(
            page = query.page,
            count = limited.size,
            total = totalFound,
          ),
        ),
        results = limited,
      )
    }

  private suspend fun fetchBoardJobs(
    client: HttpClient,
    board: String,
    query: PortalSearchQuery,
  ): List<ScrapedPostingRecord> {
    val encodedBoard = URLEncoder.encode(board.trim(), StandardCharsets.UTF_8)
    val response = runCatching {
      client.get("https://api.ashbyhq.com/posting-api/job-board/$encodedBoard")
    }.getOrNull() ?: return emptyList()
    if (!response.status.isSuccess()) {
      return emptyList()
    }

    val root = runCatching { SkillToolJson.parseToJsonElement(response.bodyAsText()).jsonObject }.getOrNull()
      ?: return emptyList()
    val jobs = root["jobs"]?.jsonArray ?: return emptyList()
    val queryLower = query.query.trim().lowercase()
    val locLower = query.location.trim().lowercase()
    val workModeLower = query.workMode?.trim()?.lowercase().orEmpty()

    return jobs.mapNotNull { element ->
      parsePostingOrNull(element.jsonObject, board.trim(), queryLower, locLower, workModeLower)
    }
  }

  private fun parsePostingOrNull(
    obj: JsonObject,
    board: String,
    queryLower: String,
    locLower: String,
    workModeLower: String,
  ): ScrapedPostingRecord? {
    val title = obj.str("title")
    if (title.isBlank()) {
      return null
    }

    val department = obj.str("department")
    val team = obj.str("team")
    val isRemote = obj["isRemote"]?.jsonPrimitive?.booleanOrNull == true
    val loc = obj.str("location").ifBlank {
      if (isRemote) {
        "Remote"
      } else {
        "Unspecified"
      }
    }

    val queryMatches = queryLower.isEmpty() ||
      queryLower in title.lowercase() ||
      queryLower in department.lowercase() ||
      queryLower in team.lowercase()
    val locationMatches = locLower.isEmpty() ||
      locLower in loc.lowercase() ||
      ("remote" in locLower && isRemote)
    val modeMatches = workModeLower.isEmpty() || (workModeLower == "remote" && isRemote)

    if (!queryMatches || !locationMatches || !modeMatches) {
      return null
    }

    val jobId = obj.str("id")
    val jobUrl = obj.str("jobUrl").ifBlank { obj.str("applyUrl") }
    val description = obj.str("descriptionPlain").ifBlank { HtmlTextUtils.stripHtmlTags(obj.str("descriptionHtml")) }

    return ScrapedPostingRecord(
      id = jobId.ifBlank { jobUrl.hashCode().toString() },
      source = PostingSourceRecord(
        portal = SkillId.Search.ASHBY.slug,
        channel = SkillId.Search.ASHBY.channel.wireKey,
        board = board,
      ),
      company = PostingCompanyRecord(name = board.replaceFirstChar { it.uppercase() }),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(
        raw = loc,
        workMode = if (isRemote) {
          "REMOTE"
        } else {
          ""
        },
      ),
      links = PostingLinksRecord(
        source = jobUrl,
        normalized = HtmlTextUtils.normalizeUrl(jobUrl),
        canonicalApply = obj.str("applyUrl").ifBlank { jobUrl },
      ),
      dates = PostingDatesRecord(posted = obj.str("publishedAt").take(DATE_PREFIX_LEN)),
      description = description,
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val (board, jobId) = resolveTargetAndId(target, id)
    val encodedBoard = URLEncoder.encode(board, StandardCharsets.UTF_8)
    val response = client.get("https://api.ashbyhq.com/posting-api/job-board/$encodedBoard")
    if (!response.status.isSuccess()) {
      error("Ashby board '$board' returned HTTP ${response.status.value}")
    }
    val root = SkillToolJson.parseToJsonElement(response.bodyAsText()).jsonObject
    val jobs = root["jobs"]?.jsonArray ?: error("Ashby board '$board' contained no jobs")
    val match = jobs
      .map { it.jsonObject }
      .firstOrNull { obj -> obj.str("id") == jobId || obj.str("jobUrl").endsWith("/$jobId") }
      ?: error("Ashby job '$jobId' not found on board '$board'")

    val posting = parsePostingOrNull(match, board, queryLower = "", locLower = "", workModeLower = "")
      ?: error("Malformed Ashby posting '$jobId'")
    return PortalDetailResponseRecord(
      posting = posting,
      employment = PostingEmploymentRecord(
        type = match.str("employmentType"),
        department = match.str("department"),
      ),
    )
  }

  private fun resolveTargetAndId(target: String, id: String?): Pair<String, String> {
    val urlMatch = urlBoardJobRegex.find(target.trim())
    if (urlMatch != null) {
      return urlMatch.groupValues[1] to urlMatch.groupValues[2]
    }
    val resolvedId = id?.trim()?.takeIf { it.isNotEmpty() }
      ?: error("Ashby detail requires either a full posting URL or board + id.")
    return target.trim() to resolvedId
  }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
