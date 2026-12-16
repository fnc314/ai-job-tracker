package dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.repository

import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.repository.impl.AddJobApplicationRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.impl.LocalAddJobApplicationDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.impl.RemoteAddJobApplicationDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.repository.AddJobApplicationRepository

/**
 * Creates an [AddJobApplicationRepository] coordinating [remoteDataSource] and [databaseHolder].
 *
 * @param remoteDataSource Remote data source for persisting applications and events.
 * @param databaseHolder Local database holder for caching applications and events.
 */
public fun createAddJobApplicationRepository(
  remoteDataSource: RemoteDataSource,
  databaseHolder: DatabaseHolder,
): AddJobApplicationRepository = AddJobApplicationRepositoryImpl(
  remoteDataSource = RemoteAddJobApplicationDataSourceImpl(remoteDataSource),
  localDataSource = LocalAddJobApplicationDataSourceImpl(databaseHolder),
)
