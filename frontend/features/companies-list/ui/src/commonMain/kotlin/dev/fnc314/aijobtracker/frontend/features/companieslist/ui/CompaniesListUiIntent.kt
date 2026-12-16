package dev.fnc314.aijobtracker.frontend.features.companieslist.ui

import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.CompanySortOption
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.CompanyStatusFilter

/** User intents handled by the companies list screen. */
internal sealed interface CompaniesListUiIntent {
  /** Triggers a forced refresh of the companies list. */
  data object Refresh : CompaniesListUiIntent

  /** Updates the company search query. */
  data class Search(
    /** Search text entered by the user. */
    internal val query: String,
  ) : CompaniesListUiIntent

  /** Updates the active sort ordering. */
  data class ChangeSort(
    /** Newly selected company sort option. */
    internal val sortOption: CompanySortOption,
  ) : CompaniesListUiIntent

  /** Updates the active status filter. */
  data class ChangeStatusFilter(
    /** Newly selected company status filter. */
    internal val filter: CompanyStatusFilter,
  ) : CompaniesListUiIntent

  /** Toggles the expanded state of a company card. */
  data class ToggleExpand(
    /** Identifier of the company whose card should toggle expansion. */
    internal val companyId: String,
  ) : CompaniesListUiIntent

  /** Selects a company to view its details. */
  data class SelectCompany(
    /** Identifier of the selected company. */
    internal val companyId: String,
    /** Display name of the selected company. */
    internal val companyName: String,
    /** Optional website URL of the selected company. */
    internal val website: String?,
  ) : CompaniesListUiIntent
}
