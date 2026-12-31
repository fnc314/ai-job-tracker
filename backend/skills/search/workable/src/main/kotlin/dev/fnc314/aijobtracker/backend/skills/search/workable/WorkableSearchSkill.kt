package dev.fnc314.aijobtracker.backend.skills.search.workable

import dev.fnc314.aijobtracker.backend.skills.runtime.SkillHttpClientFactory
import dev.fnc314.aijobtracker.backend.skills.search.core.HtmlTextUtils
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchProvider
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSkillDescriptor
import dev.fnc314.aijobtracker.records.parser.PaginationMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingDatesRecord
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
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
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
 * Deterministic Workable company widget API search skill provider.
 */
public object WorkableSearchSkill {
  private const val DATE_PREFIX_LEN: Int = 10
  private const val USER_AGENT: String =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36"

  /**
   * Default Workable company account subdomains searched when `--target` is omitted.
   */
  public val DEFAULT_ACCOUNTS: List<String> =
    listOf("the-fabulous", "form", "creative-chaos", "proximity-works")

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for Workable widget API queries.
   *
   * @param httpClient Ktor [HttpClient] instance (overridable with `MockEngine` in tests).
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.WORKABLE].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.WORKABLE,
      description = "Search company career pages hosted on Workable",
      defaultTargets = DEFAULT_ACCOUNTS,
      sentinelQuery = "engineer",
      retryWord = "developer",
      supportsDetail = false,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
    )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord =
    coroutineScope {
      val accounts = query.targets.ifEmpty { DEFAULT_ACCOUNTS }
      val queryLower = query.query.trim().lowercase()
      val locLower = query.location.trim().lowercase()

      val groups = accounts.map { account ->
        async { fetchAccountJobs(client, account.trim(), queryLower, locLower) }
      }.awaitAll()

      val totalFound = groups.sumOf { it.size }
      val limited = HtmlTextUtils.interleaveResults(groups, query.limit.coerceAtLeast(1))
      PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.WORKABLE,
          query = query.query,
          location = query.location,
          targetsSearched = accounts,
          pagination = PaginationMetaRecord(
            page = query.page,
            count = limited.size,
            total = totalFound,
          ),
        ),
        results = limited,
      )
    }

  private suspend fun fetchAccountJobs(
    client: HttpClient,
    account: String,
    queryLower: String,
    locLower: String,
  ): List<ScrapedPostingRecord> {
    if (account.isBlank()) {
      return emptyList()
    }
    val encoded = URLEncoder.encode(account, StandardCharsets.UTF_8)
    val url = "https://apply.workable.com/api/v1/widget/accounts/$encoded?details=true"
    val res = runCatching {
      client.get(url) { header(HttpHeaders.UserAgent, USER_AGENT) }
    }.getOrNull() ?: return emptyList()
    if (!res.status.isSuccess()) {
      return emptyList()
    }

    val root = runCatching { SkillToolJson.parseToJsonElement(res.bodyAsText()).jsonObject }.getOrNull()
      ?: return emptyList()
    val companyName = root.str("name").ifBlank { account }
    val jobs = root["jobs"]?.jsonArray ?: return emptyList()

    return jobs.mapNotNull { elem ->
      parseJobOrNull(elem.jsonObject, account, companyName, queryLower, locLower)
    }
  }

  private fun parseJobOrNull(
    obj: JsonObject,
    account: String,
    companyName: String,
    queryLower: String,
    locLower: String,
  ): ScrapedPostingRecord? {
    val title = obj.str("title")
    if (title.isBlank()) {
      return null
    }

    val department = obj.str("department")
    val city = obj.str("city")
    val country = obj.str("country")
    val telecommuting = obj["telecommuting"]?.jsonPrimitive?.booleanOrNull == true
    val rawLocation = buildLocation(city, country, telecommuting)

    val matchesQuery = queryLower.isEmpty() ||
      queryLower in title.lowercase() ||
      queryLower in department.lowercase()
    val matchesLoc = locLower.isEmpty() ||
      locLower in rawLocation.lowercase() ||
      ("remote" in locLower && telecommuting)
    if (!matchesQuery || !matchesLoc) {
      return null
    }

    val shortcode = obj.str("shortcode").ifBlank { obj.str("id") }
    val jobUrl = obj.str("url").ifBlank {
      if (shortcode.isNotBlank()) {
        "https://apply.workable.com/$account/j/$shortcode"
      } else {
        ""
      }
    }
    val description = HtmlTextUtils.stripHtmlTags(obj.str("description"))

    return ScrapedPostingRecord(
      id = shortcode.ifBlank { title.hashCode().toString() },
      source = PostingSourceRecord(
        portal = SkillId.Search.WORKABLE.slug,
        channel = SkillId.Search.WORKABLE.channel.wireKey,
        board = account,
      ),
      company = PostingCompanyRecord(name = companyName),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(
        raw = rawLocation,
        workMode = if (telecommuting) {
          "REMOTE"
        } else {
          ""
        },
      ),
      links = PostingLinksRecord(
        source = jobUrl,
        normalized = HtmlTextUtils.normalizeUrl(jobUrl),
        canonicalApply = jobUrl,
      ),
      dates = PostingDatesRecord(posted = obj.str("published_on").take(DATE_PREFIX_LEN)),
      description = description,
    )
  }

  private fun buildLocation(
    city: String,
    country: String,
    telecommuting: Boolean,
  ): String {
    val base = when {
      city.isNotBlank() && country.isNotBlank() -> "$city, $country"
      country.isNotBlank() -> country
      else -> "Unspecified"
    }
    return if (telecommuting && "remote" !in base.lowercase()) {
      "$base (Remote)"
    } else {
      base
    }
  }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
