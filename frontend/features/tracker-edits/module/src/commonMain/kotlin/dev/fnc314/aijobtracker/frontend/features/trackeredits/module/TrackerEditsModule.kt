package dev.fnc314.aijobtracker.frontend.features.trackeredits.module

import androidx.compose.runtime.collectAsState
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.repository.createTrackerEditsRepository
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.createApproveEditUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.createEditProposedChangeUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.createExpireStaleEditsUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.createLoadPendingEditsUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.createRejectEditUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.JobApplicationEditsRoute
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.TrackerEditsScreen
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.TrackerEditsViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

/**
 * Top-level Koin dependency injection module assembling the tracker-edits feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val trackerEditsModule: Module = module {
  single { createTrackerEditsRepository(get()) }
  factory { createApproveEditUseCase(get()) }
  factory { createEditProposedChangeUseCase(get()) }
  factory { createExpireStaleEditsUseCase(get()) }
  factory { createLoadPendingEditsUseCase(get()) }
  factory { createRejectEditUseCase(get()) }
  viewModelOf(::TrackerEditsViewModel)
  navigation<JobApplicationEditsRoute> {
    val navigator = LocalAppNavigator.current
    val settingsRepository = koinInject<AppSettingsRepository>()
    val settings = settingsRepository.settings.collectAsState().value
    TrackerEditsScreen(
      onNavigateBack = navigator::popBackStack,
      settings = settings,
      viewModel = koinViewModel(),
    )
  }
}
