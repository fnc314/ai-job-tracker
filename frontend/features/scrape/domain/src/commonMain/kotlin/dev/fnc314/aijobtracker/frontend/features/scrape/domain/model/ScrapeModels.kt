package dev.fnc314.aijobtracker.frontend.features.scrape.domain.model

/**
 * Summary metadata for one completed or imported scrape session.
 *
 * @property sessionId Stable session identifier.
 * @property createdAtIso Session creation time in ISO-8601 format.
 * @property isImported Whether the session was imported from a previous scraper run.
 * @property portalCount Number of portals searched by the session.
 * @property discoveredCount Number of postings found by the session.
 * @property highFitCount Number of postings with fit scores of at least 85.
 * @property mediumFitCount Number of postings with fit scores from 55 through 84.
 * @property lowFitCount Number of postings with fit scores below 55.
 */
public data class ScrapeSessionSummary(
    public val sessionId: String,
    public val createdAtIso: String,
    public val isImported: Boolean,
    public val portalCount: Int,
    public val discoveredCount: Int,
    public val highFitCount: Int,
    public val mediumFitCount: Int,
    public val lowFitCount: Int,
)

/**
 * Basic source information displayed for a posting.
 *
 * @property name Portal display name.
 * @property postingCount Number of postings discovered from the portal.
 */
public data class ScrapePortalInfo(
    public val name: String,
    public val postingCount: Int,
)

/**
 * Search portal available for a new scrape session.
 *
 * @property id Backend portal identifier accepted by the scrape endpoint.
 * @property name Human-readable portal name shown in the launch sheet.
 */
public data class ScrapePortalOption(
    public val id: String,
    public val name: String,
)

/**
 * Compact job-posting record used by the scrape feed and action surface.
 *
 * @property postingId Stable posting identifier.
 * @property role Posting title.
 * @property employer Employer display name.
 * @property location Human-readable location and work arrangement.
 * @property fitScore Candidate-to-role fit score from 0 to 100.
 * @property source Portal which supplied the posting.
 * @property isNew Whether the posting has not previously been reviewed.
 * @property url Canonical posting URL for later application handoff.
 * @property description Plain-text job description excerpt.
 * @property status Current triage state.
 */
public data class ScrapedPostingCard(
    public val postingId: String,
    public val role: String,
    public val employer: String,
    public val location: String,
    public val fitScore: Int,
    public val source: String,
    public val isNew: Boolean,
    public val url: String,
    public val description: String,
    public val status: ScrapedPostingStatus = ScrapedPostingStatus.New,
)

/**
 * Available posting actions tracked by the local triage fixture.
 */
public enum class ScrapedPostingStatus {
    /** Posting has not yet been triaged. */
    New,

    /** Candidate intends to apply. */
    ToApply,

    /** Posting is under further investigation. */
    Investigating,

    /** Posting was assigned for ranking. */
    Ranked,

    /** Posting was dismissed from the active feed. */
    Ignored,
}

/**
 * Feed filter selections for fit tier and portal source.
 *
 * @property minimumFitScore Minimum inclusive score, or null when no score filter is active.
 * @property source Portal name to include, or null to include every portal.
 */
public data class ScrapeFilterState(
    public val minimumFitScore: Int? = null,
    public val source: String? = null,
)

/**
 * Sort direction used by the date-only scrape history control.
 */
public enum class ScrapeDateSortOrder {
    /** Most recent sessions appear first. */
    NEWEST_FIRST,

    /** Oldest sessions appear first. */
    OLDEST_FIRST,
}

/**
 * User-selected options for creating a scrape session.
 *
 * @property roleKeywords Keywords describing target roles.
 * @property selectedPortals Portal identifiers to query.
 * @property includeRemote Whether remote postings should be included.
 */
public data class ScrapeLaunchConfig(
    public val roleKeywords: List<String>,
    public val selectedPortals: List<String>,
    public val includeRemote: Boolean,
)
