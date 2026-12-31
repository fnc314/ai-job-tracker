package dev.fnc314.aijobtracker.backend.skills.search.linkedin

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
import dev.fnc314.aijobtracker.records.parser.wireKey
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess

/**
 * Deterministic LinkedIn public `jobs-guest` search and detail skill provider.
 */
public object LinkedinSearchSkill {
  private const val SEARCH_URL: String = "https://www.linkedin.com/jobs-guest/jobs/api/seeMoreJobPostings/search"
  private const val DETAIL_URL: String = "https://www.linkedin.com/jobs-guest/jobs/api/jobPosting"
  private const val PAGE_SIZE_STEP: Int = 10
  private const val SECONDS_PER_DAY: Long = 86_400L
  private const val MAX_AGE_SENTINEL: Int = 9999
  private const val LINKEDIN_RETRY_COUNT: Int = 4

  private val idPrefixRegex = Regex("^(\\d+)")
  private val fullLinkRegex = Regex(
    "class=\"base-card__full-link[^\"]*\"[^>]*href=\"([^\"]+)\"",
    RegexOption.IGNORE_CASE,
  )
  private val titleH3Regex = Regex("class=\"base-search-card__title\"[^>]*>([\\s\\S]*?)</h3>", RegexOption.IGNORE_CASE)
  private val srOnlyRegex = Regex("class=\"sr-only\"[^>]*>([\\s\\S]*?)</span>", RegexOption.IGNORE_CASE)
  private val subtitleRegex = Regex(
    "class=\"base-search-card__subtitle\"[^>]*>([\\s\\S]*?)</h4>",
    RegexOption.IGNORE_CASE,
  )
  private val locSpanRegex = Regex(
    "class=\"job-search-card__location\"[^>]*>([\\s\\S]*?)</span>",
    RegexOption.IGNORE_CASE,
  )
  private val dateAttrRegex = Regex(
    "class=\"job-search-card__listdate[^\"]*\"[^>]*datetime=\"([^\"]+)\"",
    RegexOption.IGNORE_CASE,
  )
  private val topTitleRegex = Regex(
    "class=\"(?:top-card-layout__title|topcard__title)[^\"]*\"[^>]*>([\\s\\S]*?)</h[12]>",
    RegexOption.IGNORE_CASE,
  )
  private val orgLinkRegex = Regex(
    "class=\"topcard__org-name-link[^\"]*\"[^>]*href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>",
    RegexOption.IGNORE_CASE,
  )
  private val topLocRegex = Regex(
    "class=\"topcard__flavor topcard__flavor--bullet\"[^>]*>([\\s\\S]*?)</span>",
    RegexOption.IGNORE_CASE,
  )
  private val criteriaRegex = Regex(
    "class=\"description__job-criteria-subheader\"[^>]*>([\\s\\S]*?)</h3>[\\s\\S]*?class=\"description__job-criteria-text[^\"]*\"[^>]*>([\\s\\S]*?)</span>",
    RegexOption.IGNORE_CASE,
  )
  private val applyLinkRegex = Regex("class=\"topcard__link[^\"]*\"[^>]*href=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
  private val urnIdRegex = Regex("urn:li:jobPosting:(\\d+)")
  private val urlDashIdRegex = Regex("-(\\d{6,})(?:\\?|$)")
  private val urlSlashIdRegex = Regex("/(\\d{6,})(?:\\?|$)")
  private val bareIdRegex = Regex("^\\d{6,}$")

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for LinkedIn guest endpoints.
   *
   * @param httpClient Ktor [HttpClient] instance (defaults to retry-configured client).
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.LINKEDIN].
   */
  public fun createDescriptor(
    httpClient: HttpClient = SkillHttpClientFactory.create(maxRetries = LINKEDIN_RETRY_COUNT),
  ): PortalSkillDescriptor = PortalSkillDescriptor(
    id = SkillId.Search.LINKEDIN,
    description = "Search public LinkedIn job cards and posting details without login",
    sentinelQuery = "software engineer",
    retryWord = "engineer",
    supportsDetail = true,
    searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
    detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
  )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord {
    val page = query.page.coerceAtLeast(1)
    val limit = query.limit.coerceAtLeast(1)
    val resp = client.get(SEARCH_URL) {
      header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
      header("X-Requested-With", "XMLHttpRequest")
      if (query.query.isNotBlank()) {
        parameter("keywords", query.query.trim())
      }
      if (query.location.isNotBlank()) {
        parameter("location", query.location.trim())
      }
      jobAgeParam(query.jobAgeDays)?.let { parameter("f_TPR", it) }
      workTypeParam(query.workMode)?.let { parameter("f_WT", it) }
      parameter("start", (page - 1) * PAGE_SIZE_STEP)
    }

    if (resp.status == HttpStatusCode.NotFound) {
      return PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.LINKEDIN,
          query = query.query,
          location = query.location,
        ),
        results = emptyList(),
      )
    }
    if (!resp.status.isSuccess()) {
      error("LinkedIn guest search returned HTTP ${resp.status.value}")
    }

    val allCards = parseJobCards(resp.bodyAsText())
    val limited = allCards.take(limit)
    return PortalSearchResponseRecord(
      meta = PortalSearchMetaRecord(
        skillId = SkillId.Search.LINKEDIN,
        query = query.query,
        location = query.location,
        pagination = PaginationMetaRecord(page = page, count = limited.size, total = allCards.size),
      ),
      results = limited,
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val rawInput = id?.trim()?.takeIf { it.isNotEmpty() } ?: target.trim()
    val jobId = normalizeJobId(rawInput) ?: error("Could not extract LinkedIn job ID from '$rawInput'")
    val resp = client.get("$DETAIL_URL/$jobId") {
      header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
      header("X-Requested-With", "XMLHttpRequest")
    }
    if (resp.status == HttpStatusCode.NotFound) {
      error("LinkedIn job '$jobId' not found (HTTP 404)")
    }
    if (!resp.status.isSuccess()) {
      error("LinkedIn detail returned HTTP ${resp.status.value}")
    }
    return parseJobDetail(resp.bodyAsText(), jobId)
  }

  /**
   * Parses LinkedIn public guest card chunks into normalized [ScrapedPostingRecord] items.
   *
   * @param html Raw HTML fragment returned by LinkedIn `seeMoreJobPostings/search`.
   * @return List of parsed job cards.
   */
  public fun parseJobCards(html: String): List<ScrapedPostingRecord> =
    html.split("data-entity-urn=\"urn:li:jobPosting:").drop(1).mapNotNull { chunk ->
      parseSingleCardChunk(chunk)
    }

  private fun parseSingleCardChunk(chunk: String): ScrapedPostingRecord? {
    val id = idPrefixRegex.find(chunk)?.groupValues?.get(1) ?: return null
    val title = titleH3Regex.find(chunk)?.groupValues?.get(1)?.let(HtmlTextUtils::stripHtmlTags)
      ?.takeIf { it.isNotBlank() }
      ?: srOnlyRegex.find(chunk)?.groupValues?.get(1)?.let(HtmlTextUtils::stripHtmlTags)
        ?.takeIf { it.isNotBlank() }
      ?: return null

    val linkHref = fullLinkRegex.find(chunk)?.groupValues?.get(1)
      ?.let(HtmlTextUtils::decodeHtmlEntities)
      ?.substringBefore('?')
      .orEmpty()
    val company = subtitleRegex.find(chunk)?.groupValues?.get(1)
      ?.let(HtmlTextUtils::stripHtmlTags)
      .orEmpty()
    val location = locSpanRegex.find(chunk)?.groupValues?.get(1)
      ?.let(HtmlTextUtils::stripHtmlTags)
      .orEmpty()
    val date = dateAttrRegex.find(chunk)?.groupValues?.get(1).orEmpty()
    val canonicalUrl = linkHref.ifBlank { "https://www.linkedin.com/jobs/view/$id" }

    return ScrapedPostingRecord(
      id = id,
      source = PostingSourceRecord(
        portal = SkillId.Search.LINKEDIN.slug,
        channel = SkillId.Search.LINKEDIN.channel.wireKey,
      ),
      company = PostingCompanyRecord(name = company),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(raw = location),
      links = PostingLinksRecord(
        source = canonicalUrl,
        normalized = HtmlTextUtils.normalizeUrl(canonicalUrl),
        canonicalApply = canonicalUrl,
      ),
      dates = PostingDatesRecord(posted = date),
    )
  }

  private fun parseJobDetail(html: String, jobId: String): PortalDetailResponseRecord {
    val title = topTitleRegex.find(html)?.groupValues?.get(1)?.let(HtmlTextUtils::stripHtmlTags)
      ?.takeIf { it.isNotBlank() }
      ?: "(untitled)"
    val company = orgLinkRegex.find(html)?.groupValues?.get(2)?.let(HtmlTextUtils::stripHtmlTags).orEmpty()
    val location = topLocRegex.find(html)?.groupValues?.get(1)?.let(HtmlTextUtils::stripHtmlTags).orEmpty()
    val descHtml = extractDivContent(html, "show-more-less-html__markup")
      ?: extractDivContent(html, "description__text")
    val description = descHtml?.let(HtmlTextUtils::stripHtmlTags).orEmpty()
    val criteria = criteriaRegex.findAll(html).associate { match ->
      HtmlTextUtils.stripHtmlTags(match.groupValues[1]).lowercase() to HtmlTextUtils.stripHtmlTags(match.groupValues[2])
    }
    val applyUrl = applyLinkRegex.find(html)?.groupValues?.get(1)
      ?.let(HtmlTextUtils::decodeHtmlEntities)
      ?.substringBefore('?')
      .orEmpty()
    val canonicalViewUrl = "https://www.linkedin.com/jobs/view/$jobId"

    return PortalDetailResponseRecord(
      posting = ScrapedPostingRecord(
        id = jobId,
        source = PostingSourceRecord(
          portal = SkillId.Search.LINKEDIN.slug,
          channel = SkillId.Search.LINKEDIN.channel.wireKey,
        ),
        company = PostingCompanyRecord(name = company),
        role = PostingRoleRecord(title = title),
        location = PostingLocationRecord(raw = location),
        links = PostingLinksRecord(
          source = canonicalViewUrl,
          normalized = canonicalViewUrl,
          canonicalApply = applyUrl.ifBlank { canonicalViewUrl },
        ),
        description = description,
      ),
      employment = PostingEmploymentRecord(
        type = criteria["employment type"].orEmpty(),
        seniority = criteria["seniority level"].orEmpty(),
        department = criteria["job function"].orEmpty(),
      ),
    )
  }

  private fun extractDivContent(html: String, className: String): String? {
    val openRe = Regex("<div[^>]*class=\"[^\"]*${Regex.escape(className)}[^\"]*\"[^>]*>", RegexOption.IGNORE_CASE)
    val open = openRe.find(html) ?: return null
    val contentStart = open.range.last + 1
    val divOpenLen = "<div".length
    val divCloseLen = "</div>".length
    var cursor = contentStart
    var depth = 1
    while (depth > 0 && cursor < html.length) {
      val nextOpen = html.indexOf("<div", cursor, ignoreCase = true)
      val nextClose = html.indexOf("</div>", cursor, ignoreCase = true)
      if (nextClose == -1) {
        return null
      }
      if (nextOpen != -1 && nextOpen < nextClose) {
        depth++
        cursor = nextOpen + divOpenLen
      } else {
        depth--
        cursor = nextClose + divCloseLen
      }
    }
    return html.substring(contentStart, cursor - divCloseLen)
  }

  private fun normalizeJobId(raw: String): String? = urnIdRegex.find(raw)?.groupValues?.get(1)
    ?: urlDashIdRegex.find(raw)?.groupValues?.get(1)
    ?: urlSlashIdRegex.find(raw)?.groupValues?.get(1)
    ?: bareIdRegex.find(raw)?.value

  private fun jobAgeParam(days: Int?): String? =
    days?.takeIf { it in 1 until MAX_AGE_SENTINEL }?.let { "r${it * SECONDS_PER_DAY}" }

  private fun workTypeParam(mode: String?): String? = when (mode?.trim()?.lowercase()) {
    "onsite", "on-site" -> "1"
    "remote" -> "2"
    "hybrid" -> "3"
    else -> null
  }
}
