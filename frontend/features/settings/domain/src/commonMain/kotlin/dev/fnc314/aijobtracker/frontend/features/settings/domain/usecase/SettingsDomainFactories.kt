package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformDeviceInfoProvider
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformPushTokenProvider
import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import dev.fnc314.aijobtracker.frontend.core.data.source.NotificationRemoteDataSource
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.ScoringWeightsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.SettingsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.DeregisterDeviceNotificationsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.ObserveScoringWeightsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.ObserveSettingsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.RefreshScoringWeightsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.RegisterDeviceNotificationsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.ResetScoringWeightsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.UpdateScoringWeightsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.UpdateSettingsUseCaseImpl

/**
 * Creates an [ObserveSettingsUseCase] backed by [repository].
 *
 * @param repository Repository providing application settings.
 * @return A configured [ObserveSettingsUseCase] instance.
 */
public fun createObserveSettingsUseCase(repository: SettingsRepository): ObserveSettingsUseCase =
  ObserveSettingsUseCaseImpl(repository = repository)

/**
 * Creates an [UpdateSettingsUseCase] backed by [repository].
 *
 * @param repository Repository persisting application settings.
 * @return A configured [UpdateSettingsUseCase] instance.
 */
public fun createUpdateSettingsUseCase(repository: SettingsRepository): UpdateSettingsUseCase =
  UpdateSettingsUseCaseImpl(repository = repository)

/**
 * Creates an [ObserveScoringWeightsUseCase] backed by [repository].
 *
 * @param repository Repository providing scoring weights.
 * @return A configured [ObserveScoringWeightsUseCase] instance.
 */
public fun createObserveScoringWeightsUseCase(repository: ScoringWeightsRepository): ObserveScoringWeightsUseCase =
  ObserveScoringWeightsUseCaseImpl(repository = repository)

/**
 * Creates an [UpdateScoringWeightsUseCase] backed by [repository].
 *
 * @param repository Repository persisting scoring weights.
 * @return A configured [UpdateScoringWeightsUseCase] instance.
 */
public fun createUpdateScoringWeightsUseCase(repository: ScoringWeightsRepository): UpdateScoringWeightsUseCase =
  UpdateScoringWeightsUseCaseImpl(repository = repository)

/**
 * Creates a [ResetScoringWeightsUseCase] backed by [repository].
 *
 * @param repository Repository resetting scoring weights.
 * @return A configured [ResetScoringWeightsUseCase] instance.
 */
public fun createResetScoringWeightsUseCase(repository: ScoringWeightsRepository): ResetScoringWeightsUseCase =
  ResetScoringWeightsUseCaseImpl(repository = repository)

/**
 * Creates a [RefreshScoringWeightsUseCase] backed by [repository].
 *
 * @param repository Repository refreshing scoring weights.
 * @return A configured [RefreshScoringWeightsUseCase] instance.
 */
public fun createRefreshScoringWeightsUseCase(repository: ScoringWeightsRepository): RefreshScoringWeightsUseCase =
  RefreshScoringWeightsUseCaseImpl(repository = repository)

/**
 * Creates a [DeregisterDeviceNotificationsUseCase] instance.
 *
 * @param notificationRemoteDataSource Remote data source for device registration.
 * @param platformDeviceInfoProvider Provider for platform device metadata.
 * @param settingsStorage Local settings storage.
 * @return A configured [DeregisterDeviceNotificationsUseCase] instance.
 */
public fun createDeregisterDeviceNotificationsUseCase(
  notificationRemoteDataSource: NotificationRemoteDataSource,
  platformDeviceInfoProvider: PlatformDeviceInfoProvider,
  settingsStorage: SettingsStorage,
): DeregisterDeviceNotificationsUseCase = DeregisterDeviceNotificationsUseCaseImpl(
  notificationRemoteDataSource = notificationRemoteDataSource,
  platformDeviceInfoProvider = platformDeviceInfoProvider,
  settingsStorage = settingsStorage,
)

/**
 * Creates a [RegisterDeviceNotificationsUseCase] instance.
 *
 * @param notificationRemoteDataSource Remote data source for device registration.
 * @param platformDeviceInfoProvider Provider for platform device metadata.
 * @param platformPushTokenProvider Provider for push notification tokens.
 * @param settingsStorage Local settings storage.
 * @return A configured [RegisterDeviceNotificationsUseCase] instance.
 */
public fun createRegisterDeviceNotificationsUseCase(
  notificationRemoteDataSource: NotificationRemoteDataSource,
  platformDeviceInfoProvider: PlatformDeviceInfoProvider,
  platformPushTokenProvider: PlatformPushTokenProvider,
  settingsStorage: SettingsStorage,
): RegisterDeviceNotificationsUseCase = RegisterDeviceNotificationsUseCaseImpl(
  notificationRemoteDataSource = notificationRemoteDataSource,
  platformDeviceInfoProvider = platformDeviceInfoProvider,
  platformPushTokenProvider = platformPushTokenProvider,
  settingsStorage = settingsStorage,
)
