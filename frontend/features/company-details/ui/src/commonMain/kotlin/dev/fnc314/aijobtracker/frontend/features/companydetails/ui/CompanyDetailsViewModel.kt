package dev.fnc314.aijobtracker.frontend.features.companydetails.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.features.companydetails.domain.LoadCompanyDetailsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class CompanyDetailsViewModel(private val loadCompanyDetailsUseCase: LoadCompanyDetailsUseCase) :
  ViewModel() {

  private val uiStateFlow = MutableStateFlow<CompanyDetailsUiState>(CompanyDetailsUiState.Loading)
  internal val uiState: StateFlow<CompanyDetailsUiState> = uiStateFlow.asStateFlow()

  private var currentCompanyId: String? = null

  internal fun loadCompany(companyId: String, forceRefresh: Boolean = false) {
    currentCompanyId = companyId
    viewModelScope.launch {
      if (forceRefresh) {
        val current = uiStateFlow.value
        if (current is CompanyDetailsUiState.Content) {
          uiStateFlow.value = current.copy(isRefreshing = true)
        }
      } else {
        uiStateFlow.value = CompanyDetailsUiState.Loading
      }

      runCatching {
        loadCompanyDetailsUseCase(companyId)
      }.onSuccess { details ->
        if (details != null) {
          val uiModel = toCompanyDetailsUiModel(
            company = details.company,
            applications = details.applications,
          )
          uiStateFlow.value = CompanyDetailsUiState.Content(
            details = uiModel,
            isRefreshing = false,
          )
        } else {
          uiStateFlow.value = CompanyDetailsUiState.Error("Company not found")
        }
      }.onFailure { error ->
        uiStateFlow.value = CompanyDetailsUiState.Error(
          message = error.message ?: "Failed to load company details",
        )
      }
    }
  }

  internal fun onIntent(intent: CompanyDetailsUiIntent) {
    when (intent) {
      is CompanyDetailsUiIntent.Refresh -> {
        currentCompanyId?.let { loadCompany(it, forceRefresh = true) }
      }

      is CompanyDetailsUiIntent.SelectApplication -> {
        // Handled in screen callback
      }
    }
  }
}
