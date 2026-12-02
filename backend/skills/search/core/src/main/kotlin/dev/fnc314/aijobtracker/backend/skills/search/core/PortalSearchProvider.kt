package dev.fnc314.aijobtracker.backend.skills.search.core

import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord

/**
 * Single-abstract-method search provider contract implemented by every portal search skill.
 */
public fun interface PortalSearchProvider {
  /**
   * Queries the underlying ATS or job aggregator for postings matching [query].
   *
   * @param query Unified typed search query parameters.
   * @return Normalized [PortalSearchResponseRecord].
   */
  public suspend operator fun invoke(query: PortalSearchQuery): PortalSearchResponseRecord
}
