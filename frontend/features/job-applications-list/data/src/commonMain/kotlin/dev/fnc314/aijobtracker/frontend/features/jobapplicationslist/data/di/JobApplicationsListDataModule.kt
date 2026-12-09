package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.di

import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.repository.impl.JobApplicationsListRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.LocalJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.RemoteJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl.LocalJobApplicationsListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl.RemoteJobApplicationsListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.sync.ApplicationsBackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository.JobApplicationsListRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/** Koin dependency injection module providing job applications list data repositories and sources. */
public val jobApplicationsListDataModule: Module = module {
  single<RemoteJobApplicationsListDataSourceImpl>() bind RemoteJobApplicationsListDataSource::class
  single<LocalJobApplicationsListDataSourceImpl>() bind LocalJobApplicationsListDataSource::class
  single<JobApplicationsListRepositoryImpl>() bind JobApplicationsListRepository::class
  single<ApplicationsBackgroundSyncTask>() bind BackgroundSyncTask::class
}
