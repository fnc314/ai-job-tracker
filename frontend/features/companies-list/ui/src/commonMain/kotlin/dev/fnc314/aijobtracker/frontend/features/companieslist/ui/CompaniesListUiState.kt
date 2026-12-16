package dev.fnc314.aijobtracker.frontend.features.companieslist.ui

import androidx.compose.runtime.Immutable
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.CompanySortOption
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.CompanyStatusFilter

/** UI state for the companies list screen. */
@Immutable
internal sealed interface CompaniesListUiState {
  /** Initial loading state before companies are fetched. */
  data object Loading : CompaniesListUiState

  /** Error state displaying a failure message. */
  data class Error(
    /** Human-readable error message. */
    internal val message: String,
  ) : CompaniesListUiState

  /** Loaded state containing filtered and sorted company cards. */
  data class Content(
    /** Visible list of company card UI models. */
    internal val companies: List<CompanyCardUiModel>,
    /** Whether a pull-to-refresh operation is currently in progress. */
    internal val isRefreshing: Boolean = false,
    /** Active search query text. */
    internal val searchQuery: String = "",
    /** Active sort ordering for the company list. */
    internal val sortOption: CompanySortOption = CompanySortOption.NAME_ASC,
    /** Active status filter applied to the company list. */
    internal val statusFilter: CompanyStatusFilter = CompanyStatusFilter.ALL,
  ) : CompaniesListUiState
}
