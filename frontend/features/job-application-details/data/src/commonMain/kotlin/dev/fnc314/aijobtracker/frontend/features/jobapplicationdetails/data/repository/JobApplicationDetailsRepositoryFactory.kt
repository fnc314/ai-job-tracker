package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.repository

import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.repository.impl.JobApplicationDetailsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl.LocalJobApplicationDetailsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl.NetworkJobApplicationDetailsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl.RemoteJobApplicationDetailsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.repository.JobApplicationDetailsRepository

/**
 * Creates a [JobApplicationDetailsRepository] coordinating remote, network, and local sources.
 *
 * @param remoteDataSource Remote data source for applications, companies, artifacts, and events.
 * @param networkDataSource Network data source for requesting signed artifact URLs.
 * @param databaseHolder Local database holder for caching details.
 * @param cacheFreshness TTL-based cache freshness tracker.
 */
public fun createJobApplicationDetailsRepository(
  remoteDataSource: RemoteDataSource,
  networkDataSource: NetworkDataSource,
  databaseHolder: DatabaseHolder,
  cacheFreshness: CacheFreshnessTracker,
): JobApplicationDetailsRepository = JobApplicationDetailsRepositoryImpl(
  remoteDataSource = RemoteJobApplicationDetailsDataSourceImpl(remoteDataSource),
  networkDataSource = NetworkJobApplicationDetailsDataSourceImpl(networkDataSource),
  localDataSource = LocalJobApplicationDetailsDataSourceImpl(databaseHolder),
  cacheFreshness = cacheFreshness,
)
