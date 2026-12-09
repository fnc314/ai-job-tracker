package dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.di

import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.repository.impl.AddJobApplicationRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.LocalAddJobApplicationDataSource
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.RemoteAddJobApplicationDataSource
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.impl.LocalAddJobApplicationDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.impl.RemoteAddJobApplicationDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.repository.AddJobApplicationRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Koin module declaring data layer dependencies for the add job application feature.
 */
public val addJobApplicationDataModule: Module = module {
  single<RemoteAddJobApplicationDataSourceImpl>() bind RemoteAddJobApplicationDataSource::class
  single<LocalAddJobApplicationDataSourceImpl>() bind LocalAddJobApplicationDataSource::class
  single<AddJobApplicationRepositoryImpl>() bind AddJobApplicationRepository::class
}
