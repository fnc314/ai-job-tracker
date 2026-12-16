package dev.fnc314.aijobtracker.frontend.features.trackeredits.data.repository

import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.repository.impl.TrackerEditsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.impl.LocalTrackerEditsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.impl.RemoteTrackerEditsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.repository.TrackerEditsRepository

/**
 * Creates a [TrackerEditsRepository] coordinating [remoteDataSource] and local caching.
 *
 * @param remoteDataSource Remote data source for tracker edits.
 */
public fun createTrackerEditsRepository(remoteDataSource: RemoteDataSource): TrackerEditsRepository =
  TrackerEditsRepositoryImpl(
    remoteDataSource = RemoteTrackerEditsDataSourceImpl(remoteDataSource),
    localDataSource = LocalTrackerEditsDataSourceImpl(),
  )
