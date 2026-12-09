package dev.fnc314.aijobtracker.frontend.features.settings.data.di

import dev.fnc314.aijobtracker.frontend.features.settings.data.repository.impl.ScoringWeightsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.settings.data.repository.impl.SettingsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.settings.data.source.LocalSettingsDataSource
import dev.fnc314.aijobtracker.frontend.features.settings.data.source.impl.LocalSettingsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.ScoringWeightsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.SettingsRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/** Koin dependency injection module providing settings data sources and repositories. */
public val settingsDataModule: Module =
  module {
    single<LocalSettingsDataSourceImpl>() bind LocalSettingsDataSource::class
    single<SettingsRepositoryImpl>() bind SettingsRepository::class
    single<ScoringWeightsRepositoryImpl>() bind ScoringWeightsRepository::class
  }
