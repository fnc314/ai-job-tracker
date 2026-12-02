package dev.fnc314.aijobtracker.backend.skills.search.core

import dev.fnc314.aijobtracker.records.parser.PortalDetailResponseRecord

/**
 * Single-abstract-method detail provider contract for fetching a single posting's full description
 * and structured employment metadata.
 */
public fun interface PortalDetailProvider {
  /**
   * Fetches rich posting details for [target] and optional [id].
   *
   * @param target Target company board slug or posting URL.
   * @param id Optional portal-native job identifier when [target] identifies a board.
   * @return Normalized [PortalDetailResponseRecord].
   */
  public suspend operator fun invoke(
    target: String,
    id: String?,
  ): PortalDetailResponseRecord
}
