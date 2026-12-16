package dev.fnc314.aijobtracker.frontend.features.aiapply.data.repository

import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.repository.impl.ApplyAssistantRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.impl.LocalApplyAssistantDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.impl.NetworkApplyAssistantDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.impl.RemoteApplyAssistantDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.repository.ApplyAssistantRepository
import io.ktor.client.HttpClient

/** Creates an [ApplyAssistantRepository] wired with local, network, and remote data sources. */
public fun createApplyAssistantRepository(
  databaseHolder: DatabaseHolder,
  httpClient: HttpClient,
  remoteDataSource: RemoteDataSource,
): ApplyAssistantRepository = ApplyAssistantRepositoryImpl(
  localDataSource = LocalApplyAssistantDataSourceImpl(databaseHolder),
  networkDataSource = NetworkApplyAssistantDataSourceImpl(httpClient),
  remoteDataSource = RemoteApplyAssistantDataSourceImpl(remoteDataSource),
)
