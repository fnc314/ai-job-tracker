package dev.fnc314.aijobtracker.frontend.features.companieslist.ui.di

import dev.fnc314.aijobtracker.frontend.core.navigation.CompanyId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.CompaniesListScreen
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.CompaniesListViewModel
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.JobApplicationCompaniesRoute
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/** Koin UI module providing [CompaniesListViewModel] and Navigation 3 entries. */
@OptIn(KoinExperimentalAPI::class)
public val companiesListUiModule: Module = module {
  viewModel<CompaniesListViewModel>()
  navigation<JobApplicationCompaniesRoute> {
    val navigator = LocalAppNavigator.current
    CompaniesListScreen(
      onCompanyClick = { companyId ->
        navigator.navigateToCompanyDetails(CompanyId(companyId))
      },
    )
  }
}

/**
 * Composite Koin feature module bundling companies list data, domain, and UI dependencies.
 */
public val companiesListFeatureModule: Module = module {
}
