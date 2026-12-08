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
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Koin module declaring data layer dependencies for the job application details feature.
 */
public val jobApplicationDetailsDataModule: Module = module {
  single<RemoteJobApplicationDetailsDataSource> {
    RemoteJobApplicationDetailsDataSourceImpl(remoteDataSource = get())
  }
  single<NetworkJobApplicationDetailsDataSource> {
    NetworkJobApplicationDetailsDataSourceImpl(networkDataSource = get())
  }
  single<LocalJobApplicationDetailsDataSource> {
    LocalJobApplicationDetailsDataSourceImpl(databaseHolder = get())
  }
  single<JobApplicationDetailsRepository> {
    JobApplicationDetailsRepositoryImpl(
      remoteDataSource = get(),
      networkDataSource = get(),
      localDataSource = get(),
    )
  }
}
