package dev.fnc314.aijobtracker.frontend.features.companieslist.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.CompanySortOption
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.CompanyStatusFilter
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.FilterCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.LoadAllCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.SortCompaniesUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** ViewModel managing loading, searching, filtering, sorting, and card expansion for companies. */
internal class CompaniesListViewModel(
  private val loadAllCompanies: LoadAllCompaniesUseCase,
  private val filterCompanies: FilterCompaniesUseCase,
  private val sortCompanies: SortCompaniesUseCase,
) : ViewModel() {

  private val uiStateFlow: MutableStateFlow<CompaniesListUiState> =
    MutableStateFlow(CompaniesListUiState.Loading)

  /** Observable UI state for the companies list screen. */
  internal val uiState: StateFlow<CompaniesListUiState> = uiStateFlow.asStateFlow()

  private var rawCompanies: List<Company> = emptyList()
  private var currentSearchQuery: String = ""
  private var currentSortOption: CompanySortOption = CompanySortOption.NAME_ASC
  private var currentStatusFilter: CompanyStatusFilter = CompanyStatusFilter.ALL
  private val expandedCompanyIds = mutableSetOf<String>()

  init {
    loadCompanies(forceRefresh = false)
  }

  /** Processes a user [intent] to update filtering, sorting, expansion, or refresh state. */
  internal fun onIntent(intent: CompaniesListUiIntent) {
    when (intent) {
      is CompaniesListUiIntent.Refresh -> {
        loadCompanies(forceRefresh = true)
      }

      is CompaniesListUiIntent.Search -> {
        currentSearchQuery = intent.query
        recalculateContent(isRefreshing = false)
      }

      is CompaniesListUiIntent.ChangeSort -> {
        currentSortOption = intent.sortOption
        recalculateContent(isRefreshing = false)
      }

      is CompaniesListUiIntent.ChangeStatusFilter -> {
        currentStatusFilter = intent.filter
        recalculateContent(isRefreshing = false)
      }

      is CompaniesListUiIntent.ToggleExpand -> {
        if (expandedCompanyIds.contains(intent.companyId)) {
          expandedCompanyIds.remove(intent.companyId)
        } else {
          expandedCompanyIds.add(intent.companyId)
        }
        recalculateContent(isRefreshing = false)
      }

      is CompaniesListUiIntent.SelectCompany -> {
        // Handled in screen callback directly
      }
    }
  }

  private fun loadCompanies(forceRefresh: Boolean) {
    viewModelScope.launch {
      if (forceRefresh) {
        val current = uiStateFlow.value
        if (current is CompaniesListUiState.Content) {
          uiStateFlow.value = current.copy(isRefreshing = true)
        }
      } else {
        uiStateFlow.value = CompaniesListUiState.Loading
      }

      runCatching {
        loadAllCompanies(forceRefresh = forceRefresh)
      }.onSuccess { companies ->
        rawCompanies = companies
        recalculateContent(isRefreshing = false)
      }.onFailure { error ->
        uiStateFlow.value = CompaniesListUiState.Error(
          message = error.message ?: "Failed to load companies",
        )
      }
    }
  }

  private fun recalculateContent(isRefreshing: Boolean) {
    val filtered = filterCompanies(
      companies = rawCompanies,
      query = currentSearchQuery,
      statusFilter = currentStatusFilter,
    )
    val sorted = sortCompanies(filtered, currentSortOption)
    val uiModels = sorted.map { company ->
      company.toUiModel(isExpanded = expandedCompanyIds.contains(company.id))
    }

    uiStateFlow.value = CompaniesListUiState.Content(
      companies = uiModels,
      isRefreshing = isRefreshing,
      searchQuery = currentSearchQuery,
      sortOption = currentSortOption,
      statusFilter = currentStatusFilter,
    )
  }
}
