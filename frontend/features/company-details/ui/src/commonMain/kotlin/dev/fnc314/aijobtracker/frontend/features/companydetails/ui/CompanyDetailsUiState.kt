package dev.fnc314.aijobtracker.frontend.features.companydetails.ui

import androidx.compose.runtime.Immutable

/** UI state for the company details screen. */
@Immutable
internal sealed interface CompanyDetailsUiState {
  /** Loading state while company details are fetched. */
  data object Loading : CompanyDetailsUiState

  /** Error state displaying a failure message. */
  data class Error(
    /** Human-readable error message. */
    internal val message: String,
  ) : CompanyDetailsUiState

  /** Loaded state containing the company details model and refresh status. */
  data class Content(
    /** Presentation model for the loaded company and its applications. */
    internal val details: CompanyDetailsUiModel,
    /** Whether a pull-to-refresh operation is currently in progress. */
    internal val isRefreshing: Boolean = false,
  ) : CompanyDetailsUiState
}
