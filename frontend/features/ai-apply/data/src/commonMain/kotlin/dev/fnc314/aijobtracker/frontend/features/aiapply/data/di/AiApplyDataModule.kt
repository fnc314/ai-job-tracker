package dev.fnc314.aijobtracker.frontend.features.aiapply.data.di

import dev.fnc314.aijobtracker.frontend.features.aiapply.data.repository.impl.ApplyAssistantRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.LocalApplyAssistantDataSource
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.NetworkApplyAssistantDataSource
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.RemoteApplyAssistantDataSource
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.impl.LocalApplyAssistantDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.impl.NetworkApplyAssistantDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.source.impl.RemoteApplyAssistantDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.repository.ApplyAssistantRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Koin module declaring data layer dependencies for the AI Apply assistant feature.
 */
public val aiApplyDataModule: Module = module {
  single<LocalApplyAssistantDataSourceImpl>() bind LocalApplyAssistantDataSource::class
  single<NetworkApplyAssistantDataSourceImpl>() bind NetworkApplyAssistantDataSource::class
  single<RemoteApplyAssistantDataSourceImpl>() bind RemoteApplyAssistantDataSource::class
  single<ApplyAssistantRepositoryImpl>() bind ApplyAssistantRepository::class
}
