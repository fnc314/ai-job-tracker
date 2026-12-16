package dev.fnc314.aijobtracker.frontend.features.settings.module

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.settings.data.createScoringWeightsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.data.createSettingsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.createDeregisterDeviceNotificationsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.createObserveScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.createObserveSettingsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.createRefreshScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.createRegisterDeviceNotificationsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.createResetScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.createUpdateScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.createUpdateSettingsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.ui.JobApplicationSettingsRoute
import dev.fnc314.aijobtracker.frontend.features.settings.ui.SettingsScreen
import dev.fnc314.aijobtracker.frontend.features.settings.ui.SettingsViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Top-level Koin dependency injection module assembling the settings feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val settingsModule: Module = module {
  single {
    createSettingsRepository(
      appSettingsRepository = get(),
      localDataSource = get(),
    )
  }
  single {
    createScoringWeightsRepository(
      remoteDataSource = get(),
      httpClient = get(),
    )
  }
  factory { createObserveSettingsUseCase(repository = get()) }
  factory { createUpdateSettingsUseCase(repository = get()) }
  factory { createObserveScoringWeightsUseCase(repository = get()) }
  factory { createUpdateScoringWeightsUseCase(repository = get()) }
  factory { createResetScoringWeightsUseCase(repository = get()) }
  factory { createRefreshScoringWeightsUseCase(repository = get()) }
  factory {
    createDeregisterDeviceNotificationsUseCase(
      notificationRemoteDataSource = get(),
      platformDeviceInfoProvider = get(),
      settingsStorage = get(),
    )
  }
  factory {
    createRegisterDeviceNotificationsUseCase(
      notificationRemoteDataSource = get(),
      platformDeviceInfoProvider = get(),
      platformPushTokenProvider = get(),
      settingsStorage = get(),
    )
  }
  viewModel<SettingsViewModel>()
  navigation<JobApplicationSettingsRoute> {
    val navigator = LocalAppNavigator.current
    SettingsScreen(
      onNavigateBack = navigator::popBackStack,
      onSignOut = navigator::logout,
      viewModel = koinViewModel(),
    )
  }
}
