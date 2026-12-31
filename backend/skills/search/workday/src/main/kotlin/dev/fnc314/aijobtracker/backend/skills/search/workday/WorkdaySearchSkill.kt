package dev.fnc314.aijobtracker.backend.skills.search.workday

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
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI

/**
 * Deterministic Workday CXS enterprise careers portal search and detail skill provider.
 */
public object WorkdaySearchSkill {
  private const val USER_AGENT: String =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36"

  private val knownTenants: Map<String, WorkdayTenant> = mapOf(
    "nvidia" to WorkdayTenant("Nvidia", "nvidia.wd5.myworkdayjobs.com", "nvidia", "NVIDIAExternalCareerSite"),
    "target" to WorkdayTenant("Target", "target.wd5.myworkdayjobs.com", "target", "targetcareers"),
    "paypal" to WorkdayTenant("PayPal", "paypal.wd1.myworkdayjobs.com", "paypal", "custom_careers"),
    "autodesk" to WorkdayTenant("Autodesk", "autodesk.wd1.myworkdayjobs.com", "autodesk", "Ext"),
  )

  /**
   * Default Workday tenant keys searched when `--target` is omitted.
   */
  public val DEFAULT_TENANTS: List<String> = knownTenants.keys.toList()

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for Workday CXS search and detail calls.
   *
   * @param httpClient Ktor [HttpClient] instance (overridable with `MockEngine` in tests).
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.WORKDAY].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.WORKDAY,
      description = "Search enterprise career sites powered by Workday CXS",
      defaultTargets = DEFAULT_TENANTS,
      sentinelQuery = "engineer",
      retryWord = "software",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
    )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord =
    coroutineScope {
      val tenants = resolveSearchTenants(query.targets)
      val locTerm = query.location.trim().lowercase()
      val perTenantLimit = query.limit.coerceAtLeast(1)

      val groups = tenants.map { tenant ->
        async {
          runCatching { fetchTenantJobs(client, tenant, query.query.trim(), perTenantLimit, locTerm) }
            .getOrDefault(emptyList())
        }
      }.awaitAll()

      val totalFound = groups.sumOf { it.size }
      val limited = HtmlTextUtils.interleaveResults(groups, perTenantLimit)
      PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.WORKDAY,
          query = query.query,
          location = query.location,
          targetsSearched = tenants.map { it.tenant },
          pagination = PaginationMetaRecord(
            page = query.page,
            count = limited.size,
            total = totalFound,
          ),
        ),
        results = limited,
      )
    }

  private fun resolveSearchTenants(targets: List<String>): List<WorkdayTenant> {
    if (targets.isEmpty()) {
      return knownTenants.values.toList()
    }
    return targets.mapNotNull { key -> knownTenants[key.trim().lowercase()] }
  }

  private suspend fun fetchTenantJobs(
    client: HttpClient,
    tenant: WorkdayTenant,
    searchText: String,
    limit: Int,
    locTerm: String,
  ): List<ScrapedPostingRecord> {
    val apiUrl = "https://${tenant.host}/wday/cxs/${tenant.tenant}/${tenant.site}/jobs"
    val bodyJson = SkillToolJson.encodeToString(
      WorkdaySearchRequest(limit = limit, offset = 0, searchText = searchText),
    )

    val res = client.post(apiUrl) {
      contentType(ContentType.Application.Json)
      header(HttpHeaders.Accept, "application/json")
      header(HttpHeaders.UserAgent, USER_AGENT)
      setBody(bodyJson)
    }
    if (!res.status.isSuccess()) {
      return emptyList()
    }

    val root = runCatching { SkillToolJson.parseToJsonElement(res.bodyAsText()).jsonObject }.getOrNull()
      ?: return emptyList()
    val postings = root["jobPostings"]?.jsonArray ?: return emptyList()

    return postings.mapNotNull { elem ->
      parsePostingOrNull(elem.jsonObject, tenant, locTerm)
    }
  }

  private fun parsePostingOrNull(
    post: JsonObject,
    tenant: WorkdayTenant,
    locTerm: String,
  ): ScrapedPostingRecord? {
    val title = post.str("title")
    val externalPath = post.str("externalPath")
    if (title.isBlank() || externalPath.isBlank()) {
      return null
    }

    val location = post.str("locationsText").ifBlank { "Unspecified / Remote" }
    if (locTerm.isNotEmpty() && locTerm !in location.lowercase()) {
      return null
    }

    val bulletId = post["bulletFields"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.contentOrNull?.trim()
    val jobId = bulletId?.takeIf { it.isNotEmpty() }
      ?: externalPath.substringAfterLast('_').takeIf { it.isNotEmpty() }
      ?: externalPath
    val fullUrl = "https://${tenant.host}/en-US/${tenant.site}$externalPath"

    return ScrapedPostingRecord(
      id = jobId,
      source = PostingSourceRecord(
        portal = SkillId.Search.WORKDAY.slug,
        channel = SkillId.Search.WORKDAY.channel.wireKey,
        board = tenant.tenant,
        externalPath = externalPath,
      ),
      company = PostingCompanyRecord(name = tenant.name),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(raw = location),
      links = PostingLinksRecord(
        source = fullUrl,
        normalized = HtmlTextUtils.normalizeUrl(fullUrl),
        canonicalApply = fullUrl,
      ),
      dates = PostingDatesRecord(posted = post.str("postedOn")),
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val (tenant, externalPath) = resolveDetailTenantAndPath(target.trim(), id?.trim())
    val cleanPath = if (externalPath.startsWith("/")) {
      externalPath
    } else {
      "/$externalPath"
    }
    val apiUrl = "https://${tenant.host}/wday/cxs/${tenant.tenant}/${tenant.site}$cleanPath"

    val res = client.get(apiUrl) {
      header(HttpHeaders.Accept, "application/json")
      header(HttpHeaders.UserAgent, USER_AGENT)
    }
    if (!res.status.isSuccess()) {
      error("Workday job detail at '$cleanPath' returned HTTP ${res.status.value}")
    }

    val root = SkillToolJson.parseToJsonElement(res.bodyAsText()).jsonObject
    val info = root["jobPostingInfo"]?.jsonObject
      ?: error("Workday job posting info missing at '$cleanPath'")

    val title = info.str("title")
    val jobId = info.str("id").ifBlank { info.str("jobReqId") }.ifBlank { cleanPath }
    val location = info.str("location").ifBlank { info.str("locationsText") }.ifBlank { "Unspecified" }
    val fullUrl = "https://${tenant.host}/en-US/${tenant.site}$cleanPath"
    val description = info.str("jobDescription")
      .takeIf { it.isNotBlank() }
      ?.let(HtmlTextUtils::stripHtmlTags)
      ?: "No description provided."

    return PortalDetailResponseRecord(
      posting = ScrapedPostingRecord(
        id = jobId,
        source = PostingSourceRecord(
          portal = SkillId.Search.WORKDAY.slug,
          channel = SkillId.Search.WORKDAY.channel.wireKey,
          board = tenant.tenant,
          externalPath = cleanPath,
        ),
        company = PostingCompanyRecord(name = tenant.name),
        role = PostingRoleRecord(title = title),
        location = PostingLocationRecord(raw = location),
        links = PostingLinksRecord(
          source = fullUrl,
          normalized = HtmlTextUtils.normalizeUrl(fullUrl),
          canonicalApply = fullUrl,
        ),
        dates = PostingDatesRecord(posted = info.str("postedOn")),
        description = description,
      ),
    )
  }

  private fun resolveDetailTenantAndPath(target: String, id: String?): Pair<WorkdayTenant, String> {
    if (target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true)) {
      val uri = URI.create(target)
      val host = uri.host.orEmpty()
      val matched = knownTenants.values.firstOrNull { it.host.equals(host, ignoreCase = true) }
        ?: error("Unknown Workday tenant host: $host")
      val path = uri.rawPath.orEmpty()
      val marker = "/${matched.site}"
      val markerIdx = path.indexOf(marker, ignoreCase = true)
      val extPath = if (markerIdx >= 0) {
        path.substring(markerIdx + marker.length)
      } else {
        path
      }
      return matched to (extPath.takeIf { it.isNotBlank() } ?: id ?: error("Missing Workday externalPath"))
    }
    val tenant = knownTenants[target.lowercase()] ?: error("Unknown Workday tenant: $target")
    val extPath = id?.takeIf { it.isNotBlank() } ?: error("Workday detail requires externalPath as --id or full URL")
    return tenant to extPath
  }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

  /** Configuration metadata for a known Workday CXS employer career site. */
  private data class WorkdayTenant(
    /** Human-readable company display name. */
    internal val name: String,
    /** Workday CXS career site hostname (e.g., `nvidia.wd5.myworkdayjobs.com`). */
    internal val host: String,
    /** Workday tenant slug used in CXS API paths. */
    internal val tenant: String,
    /** External career site identifier configured under the tenant. */
    internal val site: String,
  )

  /** Paginated search request body sent to the Workday CXS jobs endpoint. */
  @Serializable
  private data class WorkdaySearchRequest(
    /** Facet filter map forwarded to the Workday CXS search API. */
    internal val appliedFacets: Map<String, List<String>> = emptyMap(),
    /** Maximum number of postings requested in the page. */
    internal val limit: Int,
    /** Zero-based pagination offset. */
    internal val offset: Int,
    /** Free-text keyword query string. */
    internal val searchText: String,
  )
}
