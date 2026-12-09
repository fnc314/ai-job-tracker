package dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.di

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddJobApplicationScreen
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddJobApplicationViewModel
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddLeadScreen
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddLeadViewModel
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddApplicationRoute
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddLeadRoute
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Koin module declaring UI layer dependencies and Navigation 3 entries for adding job applications.
 */
@OptIn(KoinExperimentalAPI::class)
public val addJobApplicationUiModule: Module = module {
  viewModel<AddJobApplicationViewModel>()
  viewModel<AddLeadViewModel>()
  navigation<JobApplicationAddApplicationRoute> {
    val navigator = LocalAppNavigator.current
    AddJobApplicationScreen(
      onNavigateBack = navigator::popBackStack,
    )
  }
  navigation<JobApplicationAddLeadRoute> {
    val navigator = LocalAppNavigator.current
    AddLeadScreen(
      onNavigateBack = navigator::popBackStack,
    )
  }
}

/**
 * Aggregate Koin module uniting data, domain, and UI definitions for the add job application feature.
 */
public val addJobApplicationFeatureModule: Module = module {
}
