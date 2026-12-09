package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.di

import androidx.compose.runtime.collectAsState
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.TopLevelDestination
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddApplicationRoute
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddLeadRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationListRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationsListScreen
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationsListViewModel
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/** Koin UI module providing [JobApplicationsListViewModel] and Navigation 3 entries. */
@OptIn(KoinExperimentalAPI::class)
public val jobApplicationsListUiModule: Module = module {
  viewModel<JobApplicationsListViewModel>()
  navigation<JobApplicationListRoute> {
    val navigator = LocalAppNavigator.current
    val settingsRepository = koinInject<AppSettingsRepository>()
    val settings = settingsRepository.settings.collectAsState().value
    JobApplicationsListScreen(
      onApplicationClick = { id ->
        navigator.navigateToApplicationDetails(ApplicationId(id))
      },
      onAddApplicationClick = {
        navigator.navigate(JobApplicationAddApplicationRoute)
      },
      onAddLeadClick = {
        navigator.navigate(JobApplicationAddLeadRoute)
      },
      onEditsClick = {
        navigator.navigateTo(TopLevelDestination.Apply)
      },
      onSettingsClick = {
        navigator.navigateToSettings()
      },
      settings = settings,
      onSettingsChange = { settingsRepository.updateSettings(it) },
    )
  }
}

/**
 * Composite Koin feature module bundling job applications list data, domain, and UI dependencies.
 */
public val jobApplicationsListFeatureModule: Module = module {
}
