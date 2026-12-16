package dev.fnc314.aijobtracker.frontend.features.addjobapplication.module

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.repository.createAddJobApplicationRepository
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.usecase.createCreateJobApplicationUseCase
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.usecase.createCreateLeadUseCase
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddJobApplicationScreen
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddJobApplicationViewModel
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddLeadScreen
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddLeadViewModel
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddApplicationRoute
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddLeadRoute
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

/**
 * Top-level Koin dependency injection module assembling the add-job-application feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val addJobApplicationModule: Module = module {
  single { createAddJobApplicationRepository(get(), get()) }
  factory { createCreateJobApplicationUseCase(get()) }
  factory { createCreateLeadUseCase(get()) }
  viewModelOf(::AddJobApplicationViewModel)
  viewModelOf(::AddLeadViewModel)
  navigation<JobApplicationAddApplicationRoute> {
    val navigator = LocalAppNavigator.current
    AddJobApplicationScreen(
      onNavigateBack = navigator::popBackStack,
      viewModel = koinViewModel(),
    )
  }
  navigation<JobApplicationAddLeadRoute> {
    val navigator = LocalAppNavigator.current
    AddLeadScreen(
      onNavigateBack = navigator::popBackStack,
      viewModel = koinViewModel(),
    )
  }
}
