package dev.fnc314.aijobtracker.backend.skills.search.core

import kotlinx.serialization.Serializable

/**
 * Unified typed query contract shared across all portal search CLIs and `@backend` `/skills/search/{portal}` endpoints.
 */
@Serializable
public data class PortalSearchQuery(
  /** Primary keyword search query (e.g. `"Android Engineer"`). */
  public val query: String = "",
  /** Optional geographic location filter (e.g. `"Remote"`, `"Pittsburgh, PA"`). */
  public val location: String = "",
  /** Optional company boards, tenant slugs, or employer targets to query. */
  public val targets: List<String> = emptyList(),
  /** Maximum number of results to return (`1..100`, defaulting to `20`). */
  public val limit: Int = DEFAULT_LIMIT,
  /** 1-based result page index. */
  public val page: Int = 1,
  /** Optional posting age cap in days (`> 0`). */
  public val jobAgeDays: Int? = null,
  /** Optional work arrangement filter (`"remote"`, `"hybrid"`, `"onsite"`). */
  public val workMode: String? = null,
  /** Optional seniority filter (e.g. `"senior"`, `"staff"`, `"principal"`). */
  public val seniority: String? = null,
  /** Optional role category facet (e.g. `"engineering"`). */
  public val category: String? = null,
  /** Optional technical skill facets (e.g. `["kotlin", "android"]`). */
  public val skills: List<String> = emptyList(),
  /** Optional region facet codes (e.g. `["north-america"]`). */
  public val regions: List<String> = emptyList(),
  /** Optional country facet codes (e.g. `["us"]`). */
  public val countries: List<String> = emptyList(),
  /** Optional city facets (e.g. `["Pittsburgh"]`). */
  public val cities: List<String> = emptyList(),
  /** Additional portal-specific key/value facets preserved verbatim. */
  public val extraFacets: Map<String, String> = emptyMap(),
) {
  /**
   * Default constants for [PortalSearchQuery].
   */
  public companion object {
    /** Default page size applied when callers do not specify `--limit`. */
    public const val DEFAULT_LIMIT: Int = 20
  }
}

/**
 * Request body sent to `@backend` `POST /skills/search/{portal}/detail` endpoints.
 */
@Serializable
public data class PortalDetailRequest(
  /** Target board slug or full posting URL. */
  public val target: String,
  /** Optional portal-native job identifier when [target] is a board slug rather than a URL. */
  public val id: String? = null,
)
