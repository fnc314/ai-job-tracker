package dev.fnc314.aijobtracker.frontend.features.companieslist.data.di

import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.repository.impl.CompaniesListRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.LocalCompaniesListDataSource
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.RemoteCompaniesListDataSource
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.impl.LocalCompaniesListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.impl.RemoteCompaniesListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.sync.CompaniesBackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.repository.CompaniesListRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/** Koin dependency injection module providing companies list data repositories and sources. */
public val companiesListDataModule: Module = module {
  single<RemoteCompaniesListDataSourceImpl>() bind RemoteCompaniesListDataSource::class
  single<LocalCompaniesListDataSourceImpl>() bind LocalCompaniesListDataSource::class
  single<CompaniesListRepositoryImpl>() bind CompaniesListRepository::class
  single<CompaniesBackgroundSyncTask>() bind BackgroundSyncTask::class
}
