package dev.fnc314.aijobtracker.frontend.features.companieslist.module

import dev.fnc314.aijobtracker.frontend.core.navigation.CompanyId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.repository.impl.createCompaniesListRepository
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.sync.createCompaniesBackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.FilterCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.LoadAllCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.SortCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.CompaniesListScreen
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.CompaniesListViewModel
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.JobApplicationCompaniesRoute
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Top-level Koin dependency injection module assembling the companies-list feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val companiesListModule: Module = module {
  single { createCompaniesListRepository(get(), get()) }
  single(named("companies")) { createCompaniesBackgroundSyncTask(get()) }
  factory { LoadAllCompaniesUseCase(get()) }
  factory { FilterCompaniesUseCase() }
  factory { SortCompaniesUseCase() }
  viewModel<CompaniesListViewModel>()
  navigation<JobApplicationCompaniesRoute> {
    val navigator = LocalAppNavigator.current
    CompaniesListScreen(
      onCompanyClick = { companyId ->
        navigator.navigateToCompanyDetails(CompanyId(companyId))
      },
      viewModel = koinViewModel(),
    )
  }
}
