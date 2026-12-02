package dev.fnc314.aijobtracker.backend.skills.search.core

import dev.fnc314.aijobtracker.records.ApplicationChannel
import dev.fnc314.aijobtracker.records.parser.SkillId

/**
 * Self-contained descriptor registering a portal search skill's metadata, default probe targets,
 * and execution providers for both local CLI fat JARs and in-process `@backend` orchestration.
 */
public data class PortalSkillDescriptor(
  /** Strongly typed portal search skill identifier. */
  public val id: SkillId.Search,
  /** Human-readable summary of the portal skill. */
  public val description: String,
  /** Default target boards or hosts probed when `--target` is omitted. */
  public val defaultTargets: List<String> = emptyList(),
  /** Realistic sentinel query executed by [PortalHealthEvaluator]. */
  public val sentinelQuery: String = "software engineer",
  /** Broad fallback query executed once if the sentinel probe returns zero items. */
  public val retryWord: String = "engineer",
  /** Whether single-posting `detail` lookups are supported by this portal. */
  public val supportsDetail: Boolean = true,
  /** Primary search provider invoked for both CLI search and `@backend` scraping. */
  public val searchProvider: PortalSearchProvider,
  /** Optional single-posting detail provider. */
  public val detailProvider: PortalDetailProvider? = null,
) {
  /**
   * Canonical skill slug derived from [id].
   */
  public val slug: String
    get() = id.slug

  /**
   * Canonical [ApplicationChannel] derived from [id].
   */
  public val channel: ApplicationChannel
    get() = id.channel
}
