package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.di

import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.repository.impl.JobApplicationDetailsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.LocalJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.NetworkJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.RemoteJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl.LocalJobApplicationDetailsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl.NetworkJobApplicationDetailsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl.RemoteJobApplicationDetailsDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.repository.JobApplicationDetailsRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Koin module declaring data layer dependencies for the job application details feature.
 */
public val jobApplicationDetailsDataModule: Module = module {
  single<RemoteJobApplicationDetailsDataSourceImpl>() bind RemoteJobApplicationDetailsDataSource::class
  single<NetworkJobApplicationDetailsDataSourceImpl>() bind NetworkJobApplicationDetailsDataSource::class
  single<LocalJobApplicationDetailsDataSourceImpl>() bind LocalJobApplicationDetailsDataSource::class
  single<JobApplicationDetailsRepositoryImpl>() bind JobApplicationDetailsRepository::class
}
