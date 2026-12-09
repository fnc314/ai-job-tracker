package dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.di

import androidx.compose.runtime.collectAsState
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.JobApplicationEditsRoute
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.TrackerEditsScreen
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.TrackerEditsViewModel
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Koin module declaring UI layer dependencies and Navigation 3 entries for tracker edits.
 */
@OptIn(KoinExperimentalAPI::class)
public val trackerEditsUiModule: Module = module {
  viewModel<TrackerEditsViewModel>()
  navigation<JobApplicationEditsRoute> {
    val navigator = LocalAppNavigator.current
    val settingsRepository = koinInject<AppSettingsRepository>()
    val settings = settingsRepository.settings.collectAsState().value
    TrackerEditsScreen(
      onNavigateBack = navigator::popBackStack,
      onEditClick = { id ->
        navigator.navigateToApplicationDetails(ApplicationId(id))
      },
      settings = settings,
      onSettingsChange = { settingsRepository.updateSettings(it) },
    )
  }
}

/**
 * Aggregate Koin module uniting data, domain, and UI definitions for the tracker edits feature.
 */
public val trackerEditsFeatureModule: Module = module {
}
