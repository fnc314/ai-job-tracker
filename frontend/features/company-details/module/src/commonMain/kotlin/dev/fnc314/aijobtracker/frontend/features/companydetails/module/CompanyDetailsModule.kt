package dev.fnc314.aijobtracker.frontend.features.companydetails.module

import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformFileOpener
import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.companydetails.data.repository.impl.createCompanyDetailsRepository
import dev.fnc314.aijobtracker.frontend.features.companydetails.domain.LoadCompanyDetailsUseCase
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.CompanyDetailsScreen
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.CompanyDetailsViewModel
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.JobApplicationCompanyDetailsRoute
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Top-level Koin dependency injection module assembling the company-details feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val companyDetailsModule: Module = module {
  single { createCompanyDetailsRepository(get()) }
  factory { LoadCompanyDetailsUseCase(get()) }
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
      viewModel = koinViewModel(),
      onOpenUrl = { url -> fileOpener.openUrl(url) },
    )
  }
}
