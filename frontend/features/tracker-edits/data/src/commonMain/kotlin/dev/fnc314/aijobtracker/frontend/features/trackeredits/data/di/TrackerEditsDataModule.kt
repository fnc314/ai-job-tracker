package dev.fnc314.aijobtracker.frontend.features.trackeredits.data.di

import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.repository.impl.TrackerEditsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.LocalTrackerEditsDataSource
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.RemoteTrackerEditsDataSource
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.impl.LocalTrackerEditsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.impl.RemoteTrackerEditsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.repository.TrackerEditsRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Koin module declaring data layer dependencies for the tracker edits feature.
 */
public val trackerEditsDataModule: Module = module {
  single<RemoteTrackerEditsDataSourceImpl>() bind RemoteTrackerEditsDataSource::class
  single<LocalTrackerEditsDataSourceImpl>() bind LocalTrackerEditsDataSource::class
  single<TrackerEditsRepositoryImpl>() bind TrackerEditsRepository::class
}
