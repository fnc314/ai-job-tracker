package dev.fnc314.aijobtracker.frontend.features.settings.ui.di

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.settings.ui.JobApplicationSettingsRoute
import dev.fnc314.aijobtracker.frontend.features.settings.ui.SettingsScreen
import dev.fnc314.aijobtracker.frontend.features.settings.ui.SettingsViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Koin module declaring UI layer dependencies and Navigation 3 entries for the settings feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val settingsUiModule: Module = module {
  viewModel<SettingsViewModel>()
  navigation<JobApplicationSettingsRoute> {
    val navigator = LocalAppNavigator.current
    SettingsScreen(
      onNavigateBack = navigator::popBackStack,
      onSignOut = navigator::logout,
    )
  }
}

/**
 * Aggregate Koin module uniting data, domain, and UI definitions for application settings.
 */
public val settingsFeatureModule: Module = module {
}
