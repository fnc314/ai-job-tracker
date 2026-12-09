package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.di

import androidx.compose.runtime.collectAsState
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailViewModel
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailsScreen
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationEventsRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationEventsScreen
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Koin module declaring UI layer dependencies and Navigation 3 entries for job application details.
 */
@OptIn(KoinExperimentalAPI::class)
public val jobApplicationDetailsUiModule: Module = module {
  viewModel<JobApplicationDetailViewModel>()
  navigation<JobApplicationDetailRoute> { key ->
    val navigator = LocalAppNavigator.current
    val settingsRepository = koinInject<AppSettingsRepository>()
    val settings = settingsRepository.settings.collectAsState().value
    JobApplicationDetailsScreen(
      applicationId = key.applicationId,
      onNavigateBack = navigator::popBackStack,
      onShowEvents = { navigator.navigate(JobApplicationEventsRoute(key.applicationId)) },
      settings = settings,
    )
  }
  navigation<JobApplicationEventsRoute> { key ->
    JobApplicationEventsScreen(
      applicationId = key.applicationId,
    )
  }
}

/**
 * Aggregate Koin module uniting data, domain, and UI definitions for the job application details feature.
 */
public val jobApplicationDetailsFeatureModule: Module = module {
}
