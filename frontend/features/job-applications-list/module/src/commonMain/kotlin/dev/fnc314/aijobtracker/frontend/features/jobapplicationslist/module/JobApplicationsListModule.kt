package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.module

import androidx.compose.runtime.collectAsState
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.TopLevelDestination
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddApplicationRoute
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddLeadRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.repository.impl.createJobApplicationsListRepository
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.sync.createApplicationsBackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.createFilterJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.createLoadAllJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.createObserveJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.createSortJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationListRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationsListScreen
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationsListViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Top-level Koin dependency injection module assembling the job-applications-list feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val jobApplicationsListModule: Module = module {
  single { createJobApplicationsListRepository(get(), get(), get()) }
  single(named("applications")) { createApplicationsBackgroundSyncTask(get(), get()) }
  factory { createLoadAllJobApplicationsUseCase(get()) }
  factory { createObserveJobApplicationsUseCase(get()) }
  factory { createFilterJobApplicationsUseCase() }
  factory { createSortJobApplicationsUseCase() }
  viewModel<JobApplicationsListViewModel>()
  navigation<JobApplicationListRoute> {
    val navigator = LocalAppNavigator.current
    val settingsRepository = koinInject<AppSettingsRepository>()
    val settings = settingsRepository.settings.collectAsState().value
    JobApplicationsListScreen(
      onApplicationClick = { id ->
        navigator.navigateToApplicationDetails(ApplicationId(id))
      },
      viewModel = koinViewModel(),
      settings = settings,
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
      onSettingsChange = { settingsRepository.updateSettings(it) },
    )
  }
}
