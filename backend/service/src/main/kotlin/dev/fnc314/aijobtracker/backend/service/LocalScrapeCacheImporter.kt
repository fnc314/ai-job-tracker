package dev.fnc314.aijobtracker.backend.service

import dev.fnc314.aijobtracker.backend.scraping.ScrapeOrchestrator
import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingDatesRecord
import dev.fnc314.aijobtracker.records.parser.PostingEvaluationRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapePortalsRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeQueryRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionCountsRecord
import dev.fnc314.aijobtracker.records.parser.ScrapeSessionRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import dev.fnc314.aijobtracker.records.parser.UrlSanitizer
import dev.fnc314.aijobtracker.records.parser.wireKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.Instant

/**
 * Serializable summary emitted by `--import-local-scrapes`.
 */
@Serializable
public data class LocalScrapeImportSummary(
  /** Whether the run executed without writing to Firestore. */
  public val dryRun: Boolean,
  /** Total synthetic session documents built across dates. */
  public val sessionsImported: Int,
  /** Total normalized scraped postings built or upserted. */
  public val postingsImported: Int,
  /** Posting count grouped by `import-YYYY-MM-DD` session ID. */
  public val sessionCountsByDate: Map<String, Int>,
  /** Posting count grouped by resolved portal slug. */
  public val portalsBreakdown: Map<String, Int>,
)

/**
 * Deterministic importer translating local `job-scraper/seen_jobs.json` metadata (and optional
 * legacy `generated/scrape-results-*.md` reports) into Firestore `scrape-sessions` and
 * `scraped-postings` cache documents.
 */
public class LocalScrapeCacheImporter(
  private val repositoryProvider: () -> ScrapeCacheRepository = { FirestoreScrapeCacheRepository() },
) {
  /**
   * Parses local `/scrape` state and persists (unless [dryRun] is `true`) idempotent historical
   * `scrape-sessions` and `scraped-postings` records.
   *
   * @param seenJobsFile Path to `job-scraper/seen_jobs.json`.
   * @param generatedDir Directory scanned for legacy markdown reports when [includeLegacyReports] is true.
   * @param dryRun When `true`, computes all records and counts without writing to remote storage.
   * @param includeLegacyReports When `true`, also parses legacy `generated/scrape-results-*.md` files.
   * @return Structured [LocalScrapeImportSummary].
   */
  public fun importLocal(
    seenJobsFile: File = resolveDefaultFile("job-scraper/seen_jobs.json"),
    generatedDir: File = resolveDefaultFile("generated"),
    dryRun: Boolean = false,
    includeLegacyReports: Boolean = false,
  ): LocalScrapeImportSummary {
    val parsedSeen = parseSeenJobsFile(seenJobsFile)
    val legacyEntries = if (includeLegacyReports) {
      parseLegacyMarkdownReports(generatedDir)
    } else {
      emptyList()
    }
    val combinedByUrl = linkedMapOf<String, ImportedRawEntry>()
    for (entry in legacyEntries) {
      combinedByUrl[entry.normalizedUrl.ifBlank { entry.rawUrl }] = entry
    }
    for (entry in parsedSeen) {
      combinedByUrl[entry.normalizedUrl.ifBlank { entry.rawUrl }] = entry
    }

    val groupedByDate = combinedByUrl.values.groupBy { it.firstSeenDate }
    val sessions = mutableListOf<ScrapeSessionRecord>()
    val statusesByUuid = linkedMapOf<String, ScrapedPostingStatus>()
    val postingsBySession = linkedMapOf<String, List<ScrapedPostingRecord>>()
    val portalsBreakdown = sortedMapOf<String, Int>()
    val sessionCountsByDate = sortedMapOf<String, Int>()

    for ((dateKey, entries) in groupedByDate.toSortedMap()) {
      val sessionId = "import-$dateKey"
      val sessionPostings = entries.map { entry ->
        val record = toPostingRecord(sessionId, entry)
        statusesByUuid[record.uuid] = entry.mappedStatus
        portalsBreakdown[record.source.portal] = (portalsBreakdown[record.source.portal] ?: 0) + 1
        record
      }
      sessions.add(buildImportedSession(sessionId, dateKey, sessionPostings))
      postingsBySession[sessionId] = sessionPostings
      sessionCountsByDate[dateKey] = sessionPostings.size
    }

    if (!dryRun && sessions.isNotEmpty()) {
      persistImportedSessions(sessions, postingsBySession, statusesByUuid)
    }

    return LocalScrapeImportSummary(
      dryRun = dryRun,
      sessionsImported = sessions.size,
      postingsImported = combinedByUrl.size,
      sessionCountsByDate = sessionCountsByDate,
      portalsBreakdown = portalsBreakdown,
    )
  }

  private fun buildImportedSession(
    sessionId: String,
    dateKey: String,
    sessionPostings: List<ScrapedPostingRecord>,
  ): ScrapeSessionRecord {
    val portalsPresent = sessionPostings.map { it.source.portal }.distinct().sorted()
    val isoTimestamp = toIsoDayTimestamp(dateKey)
    return ScrapeSessionRecord(
      sessionId = sessionId,
      triggeredBy = "ACTOR_IMPORT",
      status = "SCRAPE_COMPLETED",
      query = ScrapeQueryRecord(terms = listOf("local-history-import"), location = "Remote"),
      portals = ScrapePortalsRecord(requested = portalsPresent, succeeded = portalsPresent),
      counts = ScrapeSessionCountsRecord(
        discovered = sessionPostings.size,
        newPostings = sessionPostings.size,
        duplicates = 0,
        massPostingGroups = 0,
      ),
      postingUuids = sessionPostings.map { it.uuid },
      createdAt = isoTimestamp,
      completedAt = isoTimestamp,
    )
  }

  private fun persistImportedSessions(
    sessions: List<ScrapeSessionRecord>,
    postingsBySession: Map<String, List<ScrapedPostingRecord>>,
    statusesByUuid: Map<String, ScrapedPostingStatus>,
  ) {
    val repository = repositoryProvider()
    for (session in sessions) {
      repository.saveSession(session)
      repository.upsertPostings(
        sessionId = session.sessionId,
        postings = postingsBySession[session.sessionId].orEmpty(),
        statuses = statusesByUuid,
      )
    }
  }

  private fun parseSeenJobsFile(file: File): List<ImportedRawEntry> {
    if (!file.exists()) {
      return emptyList()
    }
    val root = SkillToolJson.parseToJsonElement(file.readText()).jsonObject
    val seenObj = root["seen"]?.jsonObject ?: return emptyList()
    return seenObj.entries.mapNotNull { (keyUrl, value) ->
      val obj = value.jsonObject
      parseSeenEntry(keyUrl, obj)
    }
  }

  private fun parseSeenEntry(keyUrl: String, obj: JsonObject): ImportedRawEntry? {
    val rawUrl = obj.str("url").ifBlank { keyUrl }
    val normalizedUrl = UrlSanitizer.cleanUrl(rawUrl).orEmpty()
    val title = obj.str("title")
    val company = obj.str("company")
    if (rawUrl.isBlank() && title.isBlank()) {
      return null
    }

    val portalSlug = inferPortalSlug(obj.str("portal"), normalizedUrl.ifBlank { rawUrl })
    val dateStr = obj.str("first_seen").ifBlank { DEFAULT_IMPORT_DATE }
    val statusStr = obj.str("status")
    val fitBand = obj.str("fit")
    val rankScore = obj["rank_score"]?.jsonPrimitive?.intOrNull ?: 0
    val rankVerdict = obj.str("rank_verdict")
    val rankDate = obj.str("rank_date").ifBlank { dateStr }

    return ImportedRawEntry(
      rawUrl = rawUrl,
      normalizedUrl = normalizedUrl,
      title = title.ifBlank { "Untitled Role" },
      company = company.ifBlank { "Unknown Company" },
      firstSeenDate = dateStr,
      portalSlug = portalSlug,
      quickFitBand = fitBand,
      rankScore = rankScore,
      rankVerdict = rankVerdict,
      rankDate = rankDate,
      mappedStatus = mapLocalStatus(statusStr),
    )
  }

  private fun parseLegacyMarkdownReports(generatedDir: File): List<ImportedRawEntry> {
    if (!generatedDir.isDirectory) {
      return emptyList()
    }
    val files = generatedDir.listFiles { file ->
      file.isFile &&
        file.extension == "md" &&
        (file.name.startsWith("scrape-results-") || file.name.startsWith("scrape-ranked-unique-"))
    }?.sortedBy { it.name }.orEmpty()

    return files.flatMap { file ->
      val dateMatch = DATE_REGEX.find(file.name)?.value ?: DEFAULT_IMPORT_DATE
      file.readLines().mapNotNull { line -> parseLegacyMarkdownRow(line, dateMatch) }
    }
  }

  private fun parseLegacyMarkdownRow(line: String, dateMatch: String): ImportedRawEntry? {
    if (!line.trimStart().startsWith("|")) {
      return null
    }
    val url = MARKDOWN_URL_REGEX.find(line)?.value?.trim() ?: return null
    val cells = line.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    if (cells.size < 2 || cells.first().startsWith("---")) {
      return null
    }
    val company = cells.getOrNull(1)?.replace(MARKDOWN_LINK_REGEX, "$1").orEmpty().ifBlank { "Unknown" }
    val title = cells.getOrNull(2)?.replace(MARKDOWN_LINK_REGEX, "$1").orEmpty().ifBlank { "Engineering Role" }
    return ImportedRawEntry(
      rawUrl = url,
      normalizedUrl = UrlSanitizer.cleanUrl(url).orEmpty(),
      title = title,
      company = company,
      firstSeenDate = dateMatch,
      portalSlug = inferPortalSlug("", url),
      quickFitBand = "",
      rankScore = 0,
      rankVerdict = "",
      rankDate = dateMatch,
      mappedStatus = ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW,
    )
  }

  private fun toPostingRecord(sessionId: String, entry: ImportedRawEntry): ScrapedPostingRecord {
    val companySlug = DocumentIdGenerator.normalizeDirName(entry.company)
    val titleSlug = DocumentIdGenerator.normalizeDirName(entry.title)
    val dedupKey = "$companySlug--$titleSlug"
    val urlSeed = entry.normalizedUrl.ifBlank { entry.rawUrl.ifBlank { dedupKey } }
    val docId = ScrapeOrchestrator.deterministicDocId(urlSeed)
    val matchedSkill = SkillId.Search.fromSlugOrNull(entry.portalSlug)
    val channelKey = matchedSkill?.channel?.wireKey ?: ""
    val portalValue = matchedSkill?.slug ?: entry.portalSlug

    val includeReferral = entry.quickFitBand.equals("high", ignoreCase = true) ||
      entry.quickFitBand.equals("medium", ignoreCase = true) ||
      entry.rankScore >= MEDIUM_RANK_SCORE_THRESHOLD
    val recruiterSearch = if (includeReferral) {
      ScrapeOrchestrator.linkedInPeopleSearchUrl("${entry.company} technical recruiter mobile android")
    } else {
      ""
    }
    val peerSearch = if (includeReferral) {
      ScrapeOrchestrator.linkedInPeopleSearchUrl("${entry.company} staff principal android engineer")
    } else {
      ""
    }

    val eval =
      if (entry.quickFitBand.isNotBlank() || entry.rankScore > 0 || entry.rankVerdict.isNotBlank()) {
        PostingEvaluationRecord(
          quickFitBand = entry.quickFitBand,
          fitRating = entry.rankScore,
          verdict = entry.rankVerdict,
        )
      } else {
        null
      }

    return ScrapedPostingRecord(
      id = docId,
      uuid = docId,
      dedupKey = dedupKey,
      source = PostingSourceRecord(portal = portalValue, channel = channelKey),
      company = PostingCompanyRecord(name = entry.company, slug = companySlug),
      role = PostingRoleRecord(title = entry.title, slug = titleSlug),
      links = PostingLinksRecord(
        source = entry.rawUrl,
        normalized = entry.normalizedUrl,
        canonicalApply = entry.normalizedUrl.ifBlank { entry.rawUrl },
        recruiterSearch = recruiterSearch,
        peerSearch = peerSearch,
      ),
      dates = PostingDatesRecord(posted = entry.firstSeenDate),
      evaluation = eval,
      sessionIds = listOf(sessionId),
    )
  }

  private fun mapLocalStatus(rawStatus: String): ScrapedPostingStatus = when (rawStatus.trim().lowercase()) {
    "new" -> ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW
    "ranked", "evaluated", "reviewed" -> ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REVIEWED
    "skipped", "ignored" -> ScrapedPostingStatus.SCRAPED_POSTING_STATUS_IGNORED
    "expired", "rejected" -> ScrapedPostingStatus.SCRAPED_POSTING_STATUS_REJECTED
    "applied" -> ScrapedPostingStatus.SCRAPED_POSTING_STATUS_APPLIED
    else -> ScrapedPostingStatus.SCRAPED_POSTING_STATUS_NEW
  }

  private fun inferPortalSlug(declaredPortal: String, url: String): String {
    SkillId.Search.fromSlugOrNull(declaredPortal)?.let { return it.slug }
    val lowerUrl = url.lowercase()
    return when {
      "ashbyhq.com" in lowerUrl -> SkillId.Search.ASHBY.slug
      "freehire.me" in lowerUrl -> SkillId.Search.FREEHIRE.slug
      "greenhouse.io" in lowerUrl -> SkillId.Search.GREENHOUSE.slug
      "news.ycombinator.com" in lowerUrl -> SkillId.Search.HN_HIRING.slug
      "icims.com" in lowerUrl -> SkillId.Search.ICIMS.slug
      "lever.co" in lowerUrl -> SkillId.Search.LEVER.slug
      "linkedin.com" in lowerUrl -> SkillId.Search.LINKEDIN.slug
      "remoteok.com" in lowerUrl -> SkillId.Search.REMOTEOK.slug
      "smartrecruiters.com" in lowerUrl -> SkillId.Search.SMARTRECRUITERS.slug
      "taleo.net" in lowerUrl -> SkillId.Search.TALEO.slug
      "workable.com" in lowerUrl -> SkillId.Search.WORKABLE.slug
      "myworkdayjobs.com" in lowerUrl -> SkillId.Search.WORKDAY.slug
      declaredPortal.isNotBlank() -> declaredPortal.trim().lowercase()
      else -> "unknown"
    }
  }

  private fun toIsoDayTimestamp(dateKey: String): String =
    runCatching { Instant.parse("${dateKey}T00:00:00Z").toString() }
      .getOrElse { Instant.now().toString() }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

  /** Parsed local scrape history entry normalized for Firestore cache import. */
  private data class ImportedRawEntry(
    /** Original posting URL as recorded in local scrape history. */
    internal val rawUrl: String,
    /** Tracking-stripped canonical posting URL. */
    internal val normalizedUrl: String,
    /** Role title extracted from local history. */
    internal val title: String,
    /** Hiring company name extracted from local history. */
    internal val company: String,
    /** ISO calendar date (`YYYY-MM-DD`) when the posting was first seen. */
    internal val firstSeenDate: String,
    /** Resolved source portal slug. */
    internal val portalSlug: String,
    /** Quick-fit band (`high`, `medium`, `low`, or blank). */
    internal val quickFitBand: String,
    /** Previously computed rank score, or `0` if unranked. */
    internal val rankScore: Int,
    /** Previously recorded qualitative fit verdict. */
    internal val rankVerdict: String,
    /** ISO calendar date when the posting was ranked. */
    internal val rankDate: String,
    /** Mapped [ScrapedPostingStatus] corresponding to local status text. */
    internal val mappedStatus: ScrapedPostingStatus,
  )

  /**
   * Default constants and repository path resolution utilities for [LocalScrapeCacheImporter].
   */
  public companion object {
    private const val DEFAULT_IMPORT_DATE: String = "1970-01-01"
    private const val MEDIUM_RANK_SCORE_THRESHOLD: Int = 55
    private const val MAX_ANCESTOR_SEARCH_DEPTH: Int = 5
    private val DATE_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")
    private val MARKDOWN_URL_REGEX = Regex("https?://[^)\\s|]+")
    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")

    /**
     * Resolves a repository-relative [relativePath] whether invoked from repo root or from a
     * Gradle subproject working directory such as `backend/service`.
     */
    public fun resolveDefaultFile(relativePath: String): File {
      var cursor: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
      repeat(MAX_ANCESTOR_SEARCH_DEPTH) {
        val current = cursor ?: return File(relativePath)
        val candidate = File(current, relativePath)
        if (candidate.exists()) {
          return candidate
        }
        cursor = current.parentFile
      }
      return File(relativePath)
    }
  }
}
