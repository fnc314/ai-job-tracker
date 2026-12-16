package dev.fnc314.aijobtracker.frontend.features.settings.data

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.data.source.LocalDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.features.settings.data.repository.impl.ScoringWeightsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.settings.data.repository.impl.SettingsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.settings.data.source.impl.LocalSettingsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.ScoringWeightsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.SettingsRepository
import io.ktor.client.HttpClient

/**
 * Creates a [SettingsRepository] backed by [appSettingsRepository] and [localDataSource].
 *
 * @param appSettingsRepository Shared application settings repository.
 * @param localDataSource Local settings data source.
 * @return A configured [SettingsRepository] instance.
 */
public fun createSettingsRepository(
  appSettingsRepository: AppSettingsRepository,
  localDataSource: LocalDataSource,
): SettingsRepository = SettingsRepositoryImpl(
  appSettingsRepository = appSettingsRepository,
  localDataSource = LocalSettingsDataSourceImpl(localDataSource = localDataSource),
)

/**
 * Creates a [ScoringWeightsRepository] backed by [remoteDataSource] and [httpClient].
 *
 * @param remoteDataSource Remote data source for scoring weights.
 * @param httpClient HTTP client for remote requests.
 * @return A configured [ScoringWeightsRepository] instance.
 */
public fun createScoringWeightsRepository(
  remoteDataSource: RemoteDataSource,
  httpClient: HttpClient,
): ScoringWeightsRepository = ScoringWeightsRepositoryImpl(
  remoteDataSource = remoteDataSource,
  httpClient = httpClient,
)
