package dev.fnc314.aijobtracker.backend.skills.search.smartrecruiters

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
import io.ktor.client.request.parameter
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
 * Deterministic SmartRecruiters public postings API search and detail skill provider.
 */
public object SmartRecruitersSearchSkill {
  private const val UPSTREAM_PAGE_LIMIT: Int = 50
  private const val DATE_PREFIX_LEN: Int = 10
  private val smartUrlRegex = Regex("jobs\\.smartrecruiters\\.com/([^/]+)/([^/?#]+)", RegexOption.IGNORE_CASE)

  /**
   * Default SmartRecruiters company identifiers queried when `--target` / `-c` is omitted.
   */
  public val DEFAULT_COMPANIES: List<String> = listOf(
    "Square",
    "smartrecruiters",
    "visa",
    "BoschGroup",
    "Skechers",
  )

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for SmartRecruiters API calls.
   *
   * @param httpClient Ktor [HttpClient] instance.
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.SMARTRECRUITERS].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.SMARTRECRUITERS,
      description = "Search enterprise career portals hosted on SmartRecruiters",
      defaultTargets = DEFAULT_COMPANIES,
      sentinelQuery = "engineer",
      retryWord = "software",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
    )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord =
    coroutineScope {
      val companies = query.targets.ifEmpty { DEFAULT_COMPANIES }
      val groups = companies.map { company ->
        async { fetchCompanyJobs(client, company.trim(), query) }
      }.awaitAll()

      val total = groups.sumOf { it.size }
      val limited = HtmlTextUtils.interleaveResults(groups, query.limit.coerceAtLeast(1))
      PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.SMARTRECRUITERS,
          query = query.query,
          location = query.location,
          targetsSearched = companies,
          pagination = PaginationMetaRecord(page = query.page, count = limited.size, total = total),
        ),
        results = limited,
      )
    }

  private suspend fun fetchCompanyJobs(
    client: HttpClient,
    company: String,
    query: PortalSearchQuery,
  ): List<ScrapedPostingRecord> {
    val encodedCompany = URLEncoder.encode(company, StandardCharsets.UTF_8)
    val resp = runCatching {
      client.get("https://api.smartrecruiters.com/v1/companies/$encodedCompany/postings") {
        parameter("limit", UPSTREAM_PAGE_LIMIT)
        if (query.query.isNotBlank()) {
          parameter("q", query.query.trim())
        }
      }
    }.getOrNull() ?: return emptyList()
    if (!resp.status.isSuccess()) {
      return emptyList()
    }

    val root = runCatching { SkillToolJson.parseToJsonElement(resp.bodyAsText()).jsonObject }.getOrNull()
      ?: return emptyList()
    val content = root["content"]?.jsonArray ?: return emptyList()
    val queryLower = query.query.trim().lowercase()
    val locLower = query.location.trim().lowercase()

    return content.mapNotNull { el ->
      toPostingOrNull(el.jsonObject, company, queryLower, locLower)
    }
  }

  private fun toPostingOrNull(
    obj: JsonObject,
    company: String,
    queryLower: String,
    locLower: String,
  ): ScrapedPostingRecord? {
    val title = obj.str("name")
    if (title.isBlank()) {
      return null
    }

    val locObj = obj["location"]?.jsonObject
    val rawLoc = locObj?.str("fullLocation").orEmpty().ifBlank { locObj?.str("city").orEmpty() }
    val isRemote = locObj?.get("remote")?.jsonPrimitive?.booleanOrNull == true
    val loc = formatLocation(rawLoc, isRemote)

    val matchesQuery = queryLower.isEmpty() || queryLower in title.lowercase()
    val matchesLoc = locLower.isEmpty() || locLower in loc.lowercase() || ("remote" in locLower && isRemote)
    if (!matchesQuery || !matchesLoc) {
      return null
    }

    val id = obj.str("id")
    val companyName = obj["company"]?.jsonObject?.str("name").orEmpty().ifBlank { company }
    val jobUrl = "https://jobs.smartrecruiters.com/$company/$id"

    return ScrapedPostingRecord(
      id = id.ifBlank { jobUrl.hashCode().toString() },
      source = PostingSourceRecord(
        portal = SkillId.Search.SMARTRECRUITERS.slug,
        channel = SkillId.Search.SMARTRECRUITERS.channel.wireKey,
        board = company,
      ),
      company = PostingCompanyRecord(name = companyName),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(
        raw = loc,
        workMode = if (isRemote) {
          "REMOTE"
        } else {
          ""
        },
      ),
      links = PostingLinksRecord(source = jobUrl, normalized = jobUrl, canonicalApply = jobUrl),
      dates = PostingDatesRecord(posted = obj.str("releasedDate").take(DATE_PREFIX_LEN)),
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val (company, jobId) = resolveCompanyAndId(target, id)
    val encodedCompany = URLEncoder.encode(company, StandardCharsets.UTF_8)
    val encodedId = URLEncoder.encode(jobId, StandardCharsets.UTF_8)
    val resp = client.get("https://api.smartrecruiters.com/v1/companies/$encodedCompany/postings/$encodedId")
    if (!resp.status.isSuccess()) {
      error("SmartRecruiters job '$jobId' for '$company' returned HTTP ${resp.status.value}")
    }
    val obj = SkillToolJson.parseToJsonElement(resp.bodyAsText()).jsonObject
    val base = toPostingOrNull(obj, company, queryLower = "", locLower = "")
      ?: error("Malformed SmartRecruiters detail response for '$jobId'")
    val description = extractJobAdText(obj["jobAd"]?.jsonObject)

    return PortalDetailResponseRecord(
      posting = base.copy(description = description),
      employment = PostingEmploymentRecord(
        type = obj["typeOfEmployment"]?.jsonObject?.str("label").orEmpty(),
        seniority = obj["experienceLevel"]?.jsonObject?.str("label").orEmpty(),
        department = obj["department"]?.jsonObject?.str("label").orEmpty(),
      ),
    )
  }

  private fun extractJobAdText(jobAd: JsonObject?): String {
    val sections = jobAd?.get("sections") as? JsonObject ?: return ""
    val orderedKeys = listOf("companyDescription", "jobDescription", "qualifications", "additionalInformation")
    return orderedKeys.mapNotNull { key ->
      val text = (sections[key] as? JsonObject)?.str("text").orEmpty()
      text.takeIf { it.isNotBlank() }?.let(HtmlTextUtils::stripHtmlTags)
    }.joinToString(separator = "\n\n")
  }

  private fun resolveCompanyAndId(target: String, id: String?): Pair<String, String> {
    val match = smartUrlRegex.find(target.trim())
    if (match != null) {
      return match.groupValues[1] to match.groupValues[2].substringBefore('-')
    }
    val jobId = id?.trim()?.takeIf { it.isNotEmpty() }
      ?: error("SmartRecruiters detail requires company + jobId or a jobs.smartrecruiters.com URL.")
    return target.trim() to jobId
  }

  private fun formatLocation(rawLoc: String, isRemote: Boolean): String =
    if (isRemote && "remote" !in rawLoc.lowercase()) {
      if (rawLoc.isBlank()) {
        "Remote"
      } else {
        "$rawLoc (Remote)"
      }
    } else {
      rawLoc.ifBlank { "Unspecified" }
    }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
