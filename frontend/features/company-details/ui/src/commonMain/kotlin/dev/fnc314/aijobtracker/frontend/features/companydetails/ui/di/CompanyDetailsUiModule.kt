package dev.fnc314.aijobtracker.frontend.features.companydetails.ui.di

import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformFileOpener
import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.CompanyDetailsScreen
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.CompanyDetailsViewModel
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.JobApplicationCompanyDetailsRoute
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/** Koin UI module providing [CompanyDetailsViewModel] and Navigation 3 entries. */
@OptIn(KoinExperimentalAPI::class)
public val companyDetailsUiModule: Module = module {
  viewModel<CompanyDetailsViewModel>()
  navigation<JobApplicationCompanyDetailsRoute> { key ->
    val navigator = LocalAppNavigator.current
    val fileOpener = koinInject<PlatformFileOpener>()
    CompanyDetailsScreen(
      companyId = key.companyId,
      onNavigateBack = navigator::popBackStack,
      onNavigateToApplication = { id ->
        navigator.navigateToApplicationDetails(ApplicationId(id))
      },
      onOpenUrl = { url -> fileOpener.openUrl(url) },
    )
  }
}

/**
 * Composite Koin feature module bundling company details data, domain, and UI dependencies.
 */
public val companyDetailsFeatureModule: Module = module {
}
