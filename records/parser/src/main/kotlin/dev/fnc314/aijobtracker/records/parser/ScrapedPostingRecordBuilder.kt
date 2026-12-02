package dev.fnc314.aijobtracker.records.parser

import com.google.protobuf.Timestamp
import dev.fnc314.aijobtracker.records.MassPostingCluster
import dev.fnc314.aijobtracker.records.PostingCompensation
import dev.fnc314.aijobtracker.records.PostingEvaluation
import dev.fnc314.aijobtracker.records.PostingLinks
import dev.fnc314.aijobtracker.records.PostingLocationSummary
import dev.fnc314.aijobtracker.records.RoleLocation
import dev.fnc314.aijobtracker.records.ScrapedPosting
import dev.fnc314.aijobtracker.records.ScrapedPostingStatus
import java.time.Instant

/**
 * Functional builder and mapper for [ScrapedPosting] protobuf messages and [ScrapedPostingRecord] models.
 *
 * Provides factory functions to create, convert, and serialize scraped job records into
 * protocol buffer messages, canonical JSON models, and remote persistence maps.
 */
public object ScrapedPostingRecordBuilder {

  /**
   * Constructs a [ScrapedPosting] protobuf message from raw portal scraping fields.
   *
   * @param id Unique identifier or URL hash.
   * @param title Title of the position.
   * @param company Employer name.
   * @param url Canonical job posting URL.
   * @param portal Origin scraper tool / portal identifier.
   * @param location Geographic location or remote status.
   * @param description Full job description text.
   * @param postingDate Optional publication date.
   * @param fitRating Evaluated match score (0..100).
   * @param fitStatus Scraped posting lifecycle state.
   * @return Fully populated [ScrapedPosting] protobuf message.
   */
  public fun create(
    id: String,
    title: String,
    company: String,
    url: String,
    portal: String,
    location: String = "",
    description: String = "",
    postingDate: String = "",
    fitRating: Int = 0,
    fitStatus: ScrapedPostingStatus = ScrapedPostingStatus.SCRAPED_POSTING_STATUS_UNSPECIFIED,
  ): ScrapedPosting {
    val protoNow = currentProtoTimestamp()
    val uuidVal = if (id.isNotBlank()) id else UuidGenerator.newUuid()
    val companySlugVal = DocumentIdGenerator.normalizeDirName(company)
    val titleSlugVal = DocumentIdGenerator.normalizeDirName(title)
    val dedupKeyVal = "$companySlugVal--$titleSlugVal"
    val normalizedUrlVal = UrlSanitizer.cleanUrl(url).orEmpty()

    return ScrapedPosting.newBuilder()
      .setUuid(uuidVal)
      .setDedupKey(dedupKeyVal)
      .setNormalizedUrl(normalizedUrlVal)
      .setCompanySlug(companySlugVal)
      .setTitleSlug(titleSlugVal)
      .setTitle(title)
      .setCompany(company)
      .setUrl(url)
      .setLocation(location)
      .setPortal(portal)
      .setDescription(description)
      .setPostingDate(postingDate)
      .setFitRating(fitRating)
      .setFitStatus(fitStatus)
      .setFirstScrapedAt(protoNow)
      .setLastScrapedAt(protoNow)
      .setScrapeCount(1)
      .setCreatedAt(protoNow)
      .setUpdatedAt(protoNow)
      .build()
  }

  /**
   * Converts a canonical [ScrapedPostingRecord] JSON model into a [ScrapedPosting] protobuf message.
   *
   * @param record Canonical serialized scraped posting record.
   * @return Populated [ScrapedPosting] protobuf message.
   */
  public fun toProto(record: ScrapedPostingRecord): ScrapedPosting {
    val protoNow = currentProtoTimestamp()
    val uuidVal = record.uuid.ifBlank { UuidGenerator.newUuid() }
    val companySlugVal =
      record.company.slug.ifBlank { DocumentIdGenerator.normalizeDirName(record.company.name) }
    val titleSlugVal =
      record.role.slug.ifBlank { DocumentIdGenerator.normalizeDirName(record.role.title) }
    val primaryUrl = record.links.canonicalApply.ifBlank { record.links.source }
    val normalizedUrlVal =
      record.links.normalized.ifBlank { UrlSanitizer.cleanUrl(primaryUrl).orEmpty() }

    val builder = ScrapedPosting.newBuilder()
      .setUuid(uuidVal)
      .setDedupKey(record.dedupKey.ifBlank { "$companySlugVal--$titleSlugVal" })
      .setNormalizedUrl(normalizedUrlVal)
      .setCompanySlug(companySlugVal)
      .setTitleSlug(titleSlugVal)
      .setTitle(record.role.title)
      .setCompany(record.company.name)
      .setUrl(primaryUrl)
      .setLocation(record.location.raw)
      .setPortal(record.source.portal)
      .setPostingDate(record.dates.posted)
      .setApplicationDeadline(record.dates.deadline)
      .setJobId(record.id)
      .setDescription(record.description)
      .addAllKeyRequirements(record.keyRequirements)
      .addAllSessionIds(record.sessionIds)
      .setFitRating(record.evaluation?.fitRating ?: 0)
      .setScrapeCount(1)
      .setFirstScrapedAt(protoNow)
      .setLastScrapedAt(protoNow)
      .setCreatedAt(protoNow)
      .setUpdatedAt(protoNow)

    attachNestedProtoFields(builder, record, primaryUrl)
    return builder.build()
  }

  private fun attachNestedProtoFields(
    builder: ScrapedPosting.Builder,
    record: ScrapedPostingRecord,
    primaryUrl: String,
  ) {
    builder.links = PostingLinks.newBuilder()
      .setCanonicalApply(record.links.canonicalApply.ifBlank { primaryUrl })
      .setRecruiterSearch(record.links.recruiterSearch)
      .setPeerSearch(record.links.peerSearch)
      .build()
    builder.locationDetails = PostingLocationSummary.newBuilder()
      .setTier(record.location.tier)
      .setWorkMode(parseRoleLocation(record.location.workMode))
      .build()
    record.compensation?.let { comp ->
      builder.compensation = PostingCompensation.newBuilder().setRawText(comp.rawText).build()
    }
    record.massPosting?.let { cluster ->
      builder.massPosting = MassPostingCluster.newBuilder()
        .setGroupId(cluster.groupId)
        .addAllLocations(cluster.locations)
        .build()
    }
    record.evaluation?.let { eval ->
      builder.evaluation = PostingEvaluation.newBuilder()
        .setQuickFitBand(eval.quickFitBand)
        .setVerdict(eval.verdict)
        .build()
    }
  }

  /**
   * Converts a [ScrapedPosting] protobuf message back into a canonical [ScrapedPostingRecord].
   *
   * @param proto Protobuf posting payload.
   * @return Nested JSON-ready [ScrapedPostingRecord].
   */
  public fun fromProto(proto: ScrapedPosting): ScrapedPostingRecord =
    ScrapedPostingRecord(
      id = proto.jobId.ifBlank { proto.uuid },
      uuid = proto.uuid,
      dedupKey = proto.dedupKey,
      source = PostingSourceRecord(
        portal = proto.portal,
        channel = applicationChannelFromPortalSlug(proto.portal).wireKey,
      ),
      company = PostingCompanyRecord(name = proto.company, slug = proto.companySlug),
      role = PostingRoleRecord(title = proto.title, slug = proto.titleSlug),
      location = PostingLocationRecord(
        raw = proto.location,
        tier = proto.locationDetails.tier,
        workMode = proto.locationDetails.workMode.wireKey,
      ),
      links = PostingLinksRecord(
        source = proto.url,
        normalized = proto.normalizedUrl,
        canonicalApply = proto.links.canonicalApply.ifBlank { proto.url },
        recruiterSearch = proto.links.recruiterSearch,
        peerSearch = proto.links.peerSearch,
      ),
      dates = PostingDatesRecord(posted = proto.postingDate, deadline = proto.applicationDeadline),
      description = proto.description,
      keyRequirements = proto.keyRequirementsList,
      compensation = proto.compensation.rawText.takeIf { it.isNotBlank() }?.let { PostingCompensationRecord(it) },
      massPosting = proto.massPosting.groupId.takeIf { it.isNotBlank() }?.let {
        MassPostingClusterRecord(groupId = it, locations = proto.massPosting.locationsList)
      },
      evaluation = extractEvaluationRecord(proto),
      sessionIds = proto.sessionIdsList,
    )

  private fun extractEvaluationRecord(proto: ScrapedPosting): PostingEvaluationRecord? =
    if (proto.fitRating > 0 || proto.evaluation.quickFitBand.isNotBlank() || proto.evaluation.verdict.isNotBlank()) {
      PostingEvaluationRecord(
        quickFitBand = proto.evaluation.quickFitBand,
        fitRating = proto.fitRating,
        verdict = proto.evaluation.verdict,
      )
    } else {
      null
    }

  /**
   * Converts a [ScrapedPosting] protobuf message to a nested remote persistence map.
   *
   * Uses Interface-First Naming so callers remain independent of any specific remote storage vendor.
   *
   * @param posting Protobuf scraped posting message.
   * @return Map suitable for remote document writes.
   */
  public fun toRemoteMap(posting: ScrapedPosting): Map<String, Any?> = buildMap {
    put("uuid", posting.uuid)
    put("dedupKey", posting.dedupKey)
    put("normalizedUrl", posting.normalizedUrl)
    put("companySlug", posting.companySlug)
    put("titleSlug", posting.titleSlug)
    put("title", posting.title)
    put("company", posting.company)
    put("url", posting.url)
    put("location", posting.location)
    put("portal", posting.portal)
    put("searchQuery", posting.searchQuery)
    put("postingDate", posting.postingDate)
    put("applicationDeadline", posting.applicationDeadline)
    put("jobId", posting.jobId)
    put("description", posting.description)
    put("keyRequirements", posting.keyRequirementsList)
    put("sessionIds", posting.sessionIdsList)
    put("fitRating", posting.fitRating)
    put("fitStatus", posting.fitStatus.name)
    put("rejectionReason", posting.rejectionReason)
    put("appliedToId", posting.appliedToId)
    put("scrapeCount", posting.scrapeCount)
    put("firstScrapedAt", posting.firstScrapedAt.seconds)
    put("lastScrapedAt", posting.lastScrapedAt.seconds)
    put("createdAt", posting.createdAt.seconds)
    put("updatedAt", posting.updatedAt.seconds)
    putNestedRemoteEntries(posting, this)
  }

  private fun putNestedRemoteEntries(
    posting: ScrapedPosting,
    target: MutableMap<String, Any?>,
  ) {
    target["links"] = mapOf(
      "canonicalApply" to posting.links.canonicalApply.ifBlank { posting.url },
      "recruiterSearch" to posting.links.recruiterSearch,
      "peerSearch" to posting.links.peerSearch,
    )
    target["locationDetails"] = mapOf(
      "tier" to posting.locationDetails.tier,
      "workMode" to posting.locationDetails.workMode.wireKey,
    )
    if (posting.compensation.rawText.isNotBlank()) {
      target["compensation"] = mapOf("rawText" to posting.compensation.rawText)
    }
    if (posting.massPosting.groupId.isNotBlank()) {
      target["massPosting"] = mapOf(
        "groupId" to posting.massPosting.groupId,
        "locations" to posting.massPosting.locationsList,
      )
    }
    if (posting.evaluation.quickFitBand.isNotBlank() || posting.evaluation.verdict.isNotBlank()) {
      target["evaluation"] = mapOf(
        "quickFitBand" to posting.evaluation.quickFitBand,
        "verdict" to posting.evaluation.verdict,
      )
    }
  }

  /**
   * Backward-compatible alias delegating to [toRemoteMap].
   *
   * @param posting Protobuf scraped posting message.
   * @return Map suitable for remote document writes.
   */
  public fun toFirestoreMap(posting: ScrapedPosting): Map<String, Any?> = toRemoteMap(posting)

  private fun currentProtoTimestamp(): Timestamp {
    val now = Instant.now()
    return Timestamp.newBuilder()
      .setSeconds(now.epochSecond)
      .setNanos(now.nano)
      .build()
  }

  private fun parseRoleLocation(raw: String): RoleLocation =
    when (raw.trim().uppercase()) {
      "ONSITE" -> RoleLocation.ONSITE
      "HYBRID" -> RoleLocation.HYBRID
      "REMOTE" -> RoleLocation.REMOTE
      else -> RoleLocation.ROLE_LOCATION_UNSPECIFIED
    }
}
