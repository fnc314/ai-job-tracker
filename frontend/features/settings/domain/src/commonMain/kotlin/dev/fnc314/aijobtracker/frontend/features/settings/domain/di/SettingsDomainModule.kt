package dev.fnc314.aijobtracker.frontend.features.settings.domain.di

import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.DeregisterDeviceNotificationsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ObserveScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ObserveSettingsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.RefreshScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.RegisterDeviceNotificationsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ResetScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.UpdateScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.UpdateSettingsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.DeregisterDeviceNotificationsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.ObserveScoringWeightsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.ObserveSettingsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.RefreshScoringWeightsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.RegisterDeviceNotificationsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.ResetScoringWeightsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.UpdateScoringWeightsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl.UpdateSettingsUseCaseImpl
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

/** Koin dependency injection module providing settings domain use cases. */
public val settingsDomainModule: Module =
  module {
    factory<ObserveSettingsUseCaseImpl>() bind ObserveSettingsUseCase::class
    factory<UpdateSettingsUseCaseImpl>() bind UpdateSettingsUseCase::class
    factory<ObserveScoringWeightsUseCaseImpl>() bind ObserveScoringWeightsUseCase::class
    factory<UpdateScoringWeightsUseCaseImpl>() bind UpdateScoringWeightsUseCase::class
    factory<ResetScoringWeightsUseCaseImpl>() bind ResetScoringWeightsUseCase::class
    factory<RefreshScoringWeightsUseCaseImpl>() bind RefreshScoringWeightsUseCase::class
    factory<DeregisterDeviceNotificationsUseCaseImpl>() bind DeregisterDeviceNotificationsUseCase::class
    factory<RegisterDeviceNotificationsUseCaseImpl>() bind RegisterDeviceNotificationsUseCase::class
  }
