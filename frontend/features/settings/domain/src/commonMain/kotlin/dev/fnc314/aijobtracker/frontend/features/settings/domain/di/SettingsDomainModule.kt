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
import org.koin.dsl.module

/** Koin dependency injection module providing settings domain use cases. */
public val settingsDomainModule: Module =
  module {
    factory<ObserveSettingsUseCase> { ObserveSettingsUseCaseImpl(get()) }
    factory<UpdateSettingsUseCase> { UpdateSettingsUseCaseImpl(get()) }
    factory<ObserveScoringWeightsUseCase> { ObserveScoringWeightsUseCaseImpl(get()) }
    factory<UpdateScoringWeightsUseCase> { UpdateScoringWeightsUseCaseImpl(get()) }
    factory<ResetScoringWeightsUseCase> { ResetScoringWeightsUseCaseImpl(get()) }
    factory<RefreshScoringWeightsUseCase> { RefreshScoringWeightsUseCaseImpl(get()) }
    factory<DeregisterDeviceNotificationsUseCase> {
      DeregisterDeviceNotificationsUseCaseImpl(get(), get(), get())
    }
    factory<RegisterDeviceNotificationsUseCase> {
      RegisterDeviceNotificationsUseCaseImpl(get(), get(), get(), get())
    }
  }
