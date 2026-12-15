package dev.fnc314.aijobtracker.records.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Canonical [Json] codec used across local skill CLI output and `@backend` HTTP payloads.
 */
public val SkillToolJson: Json =
  Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
  }

/**
 * Source portal attribution nested inside [ScrapedPostingRecord].
 */
@Serializable
public data class PostingSourceRecord(
  /** Portal skill slug or identifier (e.g. `"ashby-search"`). */
  public val portal: String,
  /** Canonical channel wire key (e.g. `"ASHBY"`). */
  public val channel: String = "",
  /** Target board, tenant slug, or sub-feed identifier. */
  public val board: String = "",
  /** Portal-relative identifier path when distinct from the canonical apply link. */
  public val externalPath: String = "",
)

/**
 * Employer identity nested inside [ScrapedPostingRecord].
 */
@Serializable
public data class PostingCompanyRecord(
  /** Display name of the hiring company. */
  public val name: String,
  /** Canonical normalized company slug from [DocumentIdGenerator.normalizeDirName]. */
  public val slug: String = "",
  /** Company website supplied by the portal, when available. */
  public val website: String = "",
  /** Company domain supplied by the portal, when available. */
  public val domain: String = "",
)

/**
 * Role title and slug nested inside [ScrapedPostingRecord].
 */
@Serializable
public data class PostingRoleRecord(
  /** Posting title as published by the portal. */
  public val title: String,
  /** Canonical normalized role slug from [DocumentIdGenerator.normalizeDirName]. */
  public val slug: String = "",
)

/**
 * Structured location summary nested inside [ScrapedPostingRecord].
 */
@Serializable
public data class PostingLocationRecord(
  /** Raw location string extracted from the portal payload. */
  public val raw: String = "",
  /** Geographic tier or location bucket (e.g. `"REMOTE"`, `"PITTSBURGH"`). */
  public val tier: String = "",
  /** Work arrangement classification (`"REMOTE"`, `"HYBRID"`, `"ONSITE"`, or blank). */
  public val workMode: String = "",
)

/**
 * Canonical and outreach links nested inside [ScrapedPostingRecord].
 */
@Serializable
public data class PostingLinksRecord(
  /** Original posting URL returned by the portal API. */
  public val source: String = "",
  /** Query-cleaned URL produced by [UrlSanitizer.cleanUrl]. */
  public val normalized: String = "",
  /** Direct ATS or canonical application URL. */
  public val canonicalApply: String = "",
  /** Suggested recruiter discovery URL or query. */
  public val recruiterSearch: String = "",
  /** Suggested peer/team discovery URL or query. */
  public val peerSearch: String = "",
)

/**
 * Posting lifecycle date metadata nested inside [ScrapedPostingRecord].
 */
@Serializable
public data class PostingDatesRecord(
  /** Publication or first-seen ISO date string. */
  public val posted: String = "",
  /** Optional application deadline ISO date string. */
  public val deadline: String = "",
)

/**
 * Portal evidence describing whether a posting was reported as active, closed, expired, or unknown.
 */
@Serializable
public data class PostingAvailabilityRecord(
  /** Normalized status: `OPEN`, `CLOSED`, `EXPIRED`, or `UNKNOWN`. */
  public val status: String = "UNKNOWN",
  /** Source text or metadata supporting the availability signal. */
  public val evidence: String = "",
)

/**
 * Raw salary or compensation range extracted from a posting.
 */
@Serializable
public data class PostingCompensationRecord(
  /** Unparsed salary range snippet from the posting body or API metadata. */
  public val rawText: String = "",
)

/**
 * Cluster metadata grouping identical roles posted across multiple cities.
 */
@Serializable
public data class MassPostingClusterRecord(
  /** Shared dedup cluster key linking sibling locations for the same requisition. */
  public val groupId: String,
  /** Distinct location strings observed across the clustered postings. */
  public val locations: List<String> = emptyList(),
)

/**
 * Lightweight pre-application evaluation state nested inside [ScrapedPostingRecord].
 */
@Serializable
public data class PostingEvaluationRecord(
  /** Coarse fit band (e.g. `"STRONG"`, `"STRETCH"`, `"WEAK"`). */
  public val quickFitBand: String = "",
  /** Numeric fit score in `0..100`. */
  public val fitRating: Int = 0,
  /** Concise recommendation summary or rationale. */
  public val verdict: String = "",
)

/**
 * Employment classification attributes returned by single-posting detail lookups.
 */
@Serializable
public data class PostingEmploymentRecord(
  /** Employment type (e.g. `"FullTime"`, `"Contract"`). */
  public val type: String = "",
  /** Seniority level (e.g. `"Principal"`, `"Staff"`, `"Senior"`). */
  public val seniority: String = "",
  /** Organizational department or team name. */
  public val department: String = "",
)

/**
 * Definitive JSON contract for a scraped job posting shared across CLI tools, backend, and Firestore cache.
 */
@Serializable
public data class ScrapedPostingRecord(
  /** Portal-native identifier or deterministic fallback ID. */
  public val id: String,
  /** Globally unique UUIDv7 assigned when persisted. */
  public val uuid: String = "",
  /** Stable normalized `<companySlug>--<titleSlug>` deduplication key. */
  public val dedupKey: String = "",
  /** Source portal and channel attribution. */
  public val source: PostingSourceRecord,
  /** Hiring organization details. */
  public val company: PostingCompanyRecord,
  /** Role title and normalized slug. */
  public val role: PostingRoleRecord,
  /** Structured geographic location and work arrangement metadata. */
  public val location: PostingLocationRecord = PostingLocationRecord(),
  /** Canonical, normalized, and outreach URLs. */
  public val links: PostingLinksRecord = PostingLinksRecord(),
  /** Publication and deadline dates. */
  public val dates: PostingDatesRecord = PostingDatesRecord(),
  /** Optional explicit availability evidence returned by the source portal. */
  public val availability: PostingAvailabilityRecord? = null,
  /** Plain-text posting description. */
  public val description: String = "",
  /** Extracted requirement bullet strings. */
  public val keyRequirements: List<String> = emptyList(),
  /** Normalized skill tags attached by portal or enrichment. */
  public val skills: List<String> = emptyList(),
  /** Optional raw compensation text. */
  public val compensation: PostingCompensationRecord? = null,
  /** Optional multi-city mass-posting cluster metadata. */
  public val massPosting: MassPostingClusterRecord? = null,
  /** Optional fit evaluation metrics and verdict. */
  public val evaluation: PostingEvaluationRecord? = null,
  /** Historical scrape session IDs that observed this posting. */
  public val sessionIds: List<String> = emptyList(),
)

/**
 * Nested search terms and location filter for a [ScrapeSessionRecord].
 */
@Serializable
public data class ScrapeQueryRecord(
  /** Search queries executed during the scrape session. */
  public val terms: List<String> = emptyList(),
  /** Location filter applied across portals, if any. */
  public val location: String = "",
)

/**
 * Nested per-portal execution outcomes for a [ScrapeSessionRecord].
 */
@Serializable
public data class ScrapePortalsRecord(
  /** Portal slugs requested for execution. */
  public val requested: List<String> = emptyList(),
  /** Portal slugs that completed without fatal error. */
  public val succeeded: List<String> = emptyList(),
  /** Map of failed portal slug to concise failure diagnostic. */
  public val failed: Map<String, String> = emptyMap(),
)

/**
 * Nested summary counters for a [ScrapeSessionRecord].
 */
@Serializable
public data class ScrapeSessionCountsRecord(
  /** Total raw postings returned across all succeeded portals. */
  public val discovered: Int = 0,
  /** Postings inserted as new records in this session. */
  public val newPostings: Int = 0,
  /** Postings matched to previously seen records and deduplicated. */
  public val duplicates: Int = 0,
  /** Number of multi-city mass-posting groups collapsed. */
  public val massPostingGroups: Int = 0,
)

/**
 * Canonical JSON contract for a cached scrape session (`scrape-sessions/{sessionId}`).
 */
@Serializable
public data class ScrapeSessionRecord(
  /** Unique UUIDv7 identifying the scrape session. */
  public val sessionId: String,
  /** Actor wire key (`"USER"`, `"AGENT"`, `"SCHEDULER"`, `"IMPORT"`). */
  public val triggeredBy: String = "ACTOR_AGENT",
  /** Session lifecycle wire status (`"SCRAPE_COMPLETED"`, etc.). */
  public val status: String = "SCRAPE_COMPLETED",
  /** Query terms and location filter used by the session. */
  public val query: ScrapeQueryRecord = ScrapeQueryRecord(),
  /** Per-portal requested, succeeded, and failed breakdown. */
  public val portals: ScrapePortalsRecord = ScrapePortalsRecord(),
  /** Aggregated discovery and deduplication counters. */
  public val counts: ScrapeSessionCountsRecord = ScrapeSessionCountsRecord(),
  /** Posting UUIDs linked to this scrape session. */
  public val postingUuids: List<String> = emptyList(),
  /** ISO-8601 creation timestamp. */
  public val createdAt: String = "",
  /** ISO-8601 completion timestamp. */
  public val completedAt: String = "",
)

/**
 * Nested pagination counters inside [PortalSearchMetaRecord].
 */
@Serializable
public data class PaginationMetaRecord(
  /** 1-based page number returned. */
  public val page: Int = 1,
  /** Number of items included in [PortalSearchResponseRecord.results]. */
  public val count: Int = 0,
  /** Total matching items reported by the upstream portal when available. */
  public val total: Int = 0,
)

/**
 * Request echo and nested pagination metadata inside [PortalSearchResponseRecord].
 */
@Serializable
public data class PortalSearchMetaRecord(
  /** Strongly typed portal skill identifier. */
  public val skillId: SkillId.Search,
  /** Search keyword query executed. */
  public val query: String = "",
  /** Location filter executed. */
  public val location: String = "",
  /** Specific company boards or tenants searched. */
  public val targetsSearched: List<String> = emptyList(),
  /** Nested pagination metadata. */
  public val pagination: PaginationMetaRecord = PaginationMetaRecord(),
)

/**
 * Canonical JSON envelope returned by all portal `search` commands and HTTP search endpoints.
 */
@Serializable
public data class PortalSearchResponseRecord(
  /** Search metadata and nested pagination envelope. */
  public val meta: PortalSearchMetaRecord,
  /** Normalized postings matching the query. */
  public val results: List<ScrapedPostingRecord> = emptyList(),
)

/**
 * Canonical JSON envelope returned by portal `detail` commands and HTTP detail endpoints.
 */
@Serializable
public data class PortalDetailResponseRecord(
  /** Normalized posting record enriched with description and requirements. */
  public val posting: ScrapedPostingRecord,
  /** Structured employment type, seniority, and department attributes. */
  public val employment: PostingEmploymentRecord = PostingEmploymentRecord(),
)

/**
 * Deterministic Step 4.75 health report emitted by portal `health` checks.
 */
@Serializable
public data class PortalHealthReportRecord(
  /** Portal skill identifier evaluated. */
  public val skillId: SkillId.Search,
  /** Wire key matching [dev.fnc314.aijobtracker.records.PortalHealthStatus]. */
  public val status: String,
  /** Human-readable explanation when degraded, broken, or inconclusive. */
  public val reason: String = "",
  /** Probe query string actually sent during health evaluation. */
  public val probeQuery: String = "",
  /** Number of sample records inspected during health evaluation. */
  public val sampleCount: Int = 0,
)

/**
 * Standardized error payload emitted on stderr or HTTP failure responses by skill tools.
 */
@Serializable
public data class SkillToolErrorRecord(
  /** Human-readable error message. */
  public val error: String,
  /** Machine-readable error code (e.g. `"HTTP_ERROR"`, `"REMOTE_UNAVAILABLE"`). */
  public val code: String,
  /** Optional typed skill identifier associated with the failure. */
  public val skillId: SkillId? = null,
  /** Whether the caller can reasonably retry the request. */
  public val retryable: Boolean = false,
)

/**
 * Discovery descriptor exposing an offloaded skill tool via `GET /skills`.
 */
@Serializable
public data class SkillDescriptorRecord(
  /** Strongly typed skill identifier. */
  public val id: SkillId,
  /** Concise summary of the skill's deterministic or AI capability. */
  public val description: String,
  /** Relative `@backend` HTTP endpoints serving this skill. */
  public val endpoints: List<String> = emptyList(),
  /** Supported execution modes (`local`, `auto`, `remote`). */
  public val modes: List<String> = listOf("local", "auto", "remote"),
)
