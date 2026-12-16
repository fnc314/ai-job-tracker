package dev.fnc314.aijobtracker.frontend.cli.scrape

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Supported triage actions that update a discovered `/scrape` posting.
 */
public enum class ScrapeReviewAction {
  /** Posting is closed or no longer accepting applications. */
  CLOSED,

  /** Candidate already applied (including missed filter matches). */
  APPLIED,

  /** Posting dismissed from active triage without applying. */
  IGNORED,

  /** Posting restored to active (`NEW`) triage status. */
  REOPEN,
}

/**
 * Summary of an existing tracker application matched against a scraped posting.
 *
 * @property id Canonical Firestore `applications` document ID.
 * @property company Employer display name from the tracker record.
 * @property role Job title from the tracker record.
 * @property status Normalized canonical tracker status (e.g. `SUBMITTED`, `DRAFTED`).
 * @property date Application or discovery date (`YYYY-MM-DD`).
 * @property reason Explanation of how the application matched the posting.
 * @property score Similarity score in `0.0..1.0`.
 */
@Serializable
public data class ScrapeReviewMatchedApp(
  public val id: String,
  public val company: String,
  public val role: String,
  public val status: String,
  public val date: String = "",
  public val reason: String = "",
  public val score: Double = 0.0,
)

/**
 * Unified scraped posting entry rendered in the `/scrape` review HTML and JSON snapshot.
 *
 * @property id Stable identifier (Firestore document ID when available, otherwise deterministic `seen:` ID).
 * @property remoteId Backing remote `scraped-postings` document ID, or `null` if local-only.
 * @property seenKey Key inside `job-scraper/seen_jobs.json`, or `null` if Firestore-only.
 * @property company Employer display name.
 * @property title Role title.
 * @property location Human-readable location string.
 * @property portal Source portal skill slug (e.g. `linkedin-search`, `greenhouse-search`).
 * @property url Canonical posting URL.
 * @property normalizedUrl Normalized deduplication URL.
 * @property status Normalized review state (`NEW`, `REVIEWED`, `APPLIED`, `CLOSED`, `IGNORED`).
 * @property rawFitStatus Underlying Firestore `fitStatus` wire value.
 * @property rejectionReason Optional reason recorded when closed or dismissed.
 * @property appliedToId Linked tracker `applications` document ID when applied.
 * @property fitBand Quick-fit band (`high`, `medium`, `low`, or empty).
 * @property fitRating Optional numeric fit score (`0..100`).
 * @property verdict Optional qualitative fit verdict.
 * @property firstScrapedAt ISO-8601 timestamp when the posting was first discovered.
 * @property lastScrapedAt ISO-8601 timestamp when the posting was most recently scraped.
 * @property scrapedDate Calendar date (`YYYY-MM-DD`) of the most recent scrape.
 * @property scrapeCount Number of scrape sessions that observed this posting.
 * @property postingDate Optional employer-reported posting date.
 * @property applicationDeadline Optional employer-reported application deadline.
 * @property autoMatchedApplication Whether `APPLIED` / `CLOSED` was inferred from Firestore `applications`.
 * @property matchedApplication Strong match against a tracked application, if any.
 * @property sameCompanyApplications Other tracked applications for the same company to aid manual matching.
 * @property sources Provenance list (`firestore`, `seen_jobs`).
 */
@Serializable
public data class ScrapeReviewPosting(
  public val id: String,
  @SerialName("firestoreId")
  public val remoteId: String? = null,
  public val seenKey: String? = null,
  public val company: String,
  public val title: String,
  public val location: String = "",
  public val portal: String = "",
  public val url: String = "",
  public val normalizedUrl: String = "",
  public val status: String = STATUS_NEW,
  public val rawFitStatus: String = "",
  public val rejectionReason: String = "",
  public val appliedToId: String = "",
  public val fitBand: String = "",
  public val fitRating: Int? = null,
  public val verdict: String = "",
  public val firstScrapedAt: String = "",
  public val lastScrapedAt: String = "",
  public val scrapedDate: String = "",
  public val scrapeCount: Int = 1,
  public val postingDate: String = "",
  public val applicationDeadline: String = "",
  public val autoMatchedApplication: Boolean = false,
  public val matchedApplication: ScrapeReviewMatchedApp? = null,
  public val sameCompanyApplications: List<ScrapeReviewMatchedApp> = emptyList(),
  public val sources: List<String> = emptyList(),
) {
  /** Shared canonical review status constants. */
  public companion object {
    /** Newly discovered posting awaiting review. */
    public const val STATUS_NEW: String = "NEW"

    /** Evaluated or ranked posting awaiting decision. */
    public const val STATUS_REVIEWED: String = "REVIEWED"

    /** Candidate has already applied to this posting. */
    public const val STATUS_APPLIED: String = "APPLIED"

    /** Posting is closed or no longer accepting applications. */
    public const val STATUS_CLOSED: String = "CLOSED"

    /** Posting was intentionally dismissed without applying. */
    public const val STATUS_IGNORED: String = "IGNORED"

    /** Default rationale recorded when marking a posting closed. */
    public const val DEFAULT_CLOSED_REASON: String = "No longer accepting applications"
  }
}

/**
 * Aggregate counts and provenance metadata for a `/scrape` review snapshot.
 *
 * @property generatedAt ISO-8601 timestamp when the snapshot was built.
 * @property totalCount Total merged unique scraped postings.
 * @property activeCount Count of actionable postings (`NEW` + `REVIEWED`).
 * @property appliedCount Count of postings marked `APPLIED`.
 * @property closedCount Count of postings marked `CLOSED`.
 * @property ignoredCount Count of postings marked `IGNORED`.
 * @property autoMatchedCount Count of postings automatically matched to tracked applications.
 * @property newestScrapeAt Most recent scrape timestamp across all postings.
 * @property oldestScrapeAt Earliest scrape timestamp across all postings.
 * @property applicationsCheckedCount Number of tracked Firestore applications cross-checked.
 * @property portals Sorted distinct portal slugs present in the snapshot.
 * @property scrapedDates Sorted distinct scrape dates (`YYYY-MM-DD`, newest first).
 */
@Serializable
public data class ScrapeReviewMeta(
  public val generatedAt: String,
  public val totalCount: Int,
  public val activeCount: Int,
  public val appliedCount: Int,
  public val closedCount: Int,
  public val ignoredCount: Int,
  public val autoMatchedCount: Int,
  public val newestScrapeAt: String = "",
  public val oldestScrapeAt: String = "",
  public val applicationsCheckedCount: Int = 0,
  public val portals: List<String> = emptyList(),
  public val scrapedDates: List<String> = emptyList(),
)

/**
 * Top-level JSON document written to `reports/scrape-review.json` and embedded into `reports/scrape-review.html`.
 *
 * @property meta Aggregate counts, timestamps, and facet lists.
 * @property postings Ordered list of merged scraped postings.
 */
@Serializable
public data class ScrapeReviewSnapshot(
  public val meta: ScrapeReviewMeta,
  public val postings: List<ScrapeReviewPosting>,
)

/**
 * Single posting mutation directive accepted by both the CLI and local review server.
 *
 * @property id Target posting ID (Firestore document ID or synthetic `seen:` ID).
 * @property url Optional posting URL fallback when [id] is omitted or unknown.
 * @property action Action name (`closed`, `applied`, `ignored`, `reopen`).
 * @property reason Optional rationale stored on `CLOSED` or `IGNORED` updates.
 * @property applicationId Optional tracker application ID linked on `APPLIED` updates.
 */
@Serializable
public data class ScrapeReviewUpdateItem(
  public val id: String? = null,
  public val url: String? = null,
  public val action: String,
  public val reason: String? = null,
  public val applicationId: String? = null,
)

/**
 * Batch request wrapper accepted by `POST /api/scrape/update`.
 *
 * @property items List of posting updates to apply in order.
 */
@Serializable
public data class ScrapeReviewUpdateBatchRequest(public val items: List<ScrapeReviewUpdateItem>)

/**
 * Outcome of applying one [ScrapeReviewUpdateItem].
 *
 * @property updated Whether a matching posting was updated.
 * @property postingId Resolved posting identifier.
 * @property status Resulting normalized review status.
 * @property remoteUpdated Whether remote `scraped-postings` storage was written.
 * @property seenJobsUpdated Whether `job-scraper/seen_jobs.json` was updated.
 * @property message Human-readable summary or error detail.
 */
@Serializable
public data class ScrapeReviewUpdateResult(
  public val updated: Boolean,
  public val postingId: String,
  public val status: String,
  @SerialName("firestoreUpdated")
  public val remoteUpdated: Boolean = false,
  public val seenJobsUpdated: Boolean = false,
  public val message: String = "",
)

/**
 * Response envelope returned by `POST /api/scrape/update`.
 *
 * @property results Per-item update outcomes.
 * @property snapshot Updated snapshot written to `reports/scrape-review.json`.
 */
@Serializable
public data class ScrapeReviewUpdateResponse(
  public val results: List<ScrapeReviewUpdateResult>,
  public val snapshot: ScrapeReviewSnapshot,
)
