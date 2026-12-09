package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.di

import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.GetArtifactSignedUrlUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.GetEventsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.LoadArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.LoadCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.LoadJobApplicationUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.RecordEventUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.UpdateApplicationStatusUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.GetArtifactSignedUrlUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.GetEventsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.LoadArtifactsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.LoadCompaniesUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.LoadJobApplicationUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.RecordEventUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.UpdateApplicationStatusUseCaseImpl
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

/**
 * Koin module declaring domain use case bindings for the job application details feature.
 */
public val jobApplicationsDetailsDomainModule: Module = module {
  factory<GetArtifactSignedUrlUseCaseImpl>() bind GetArtifactSignedUrlUseCase::class
  factory<GetEventsUseCaseImpl>() bind GetEventsUseCase::class
  factory<LoadArtifactsUseCaseImpl>() bind LoadArtifactsUseCase::class
  factory<LoadCompaniesUseCaseImpl>() bind LoadCompaniesUseCase::class
  factory<LoadJobApplicationUseCaseImpl>() bind LoadJobApplicationUseCase::class
  factory<RecordEventUseCaseImpl>() bind RecordEventUseCase::class
  factory<UpdateApplicationStatusUseCaseImpl>() bind UpdateApplicationStatusUseCase::class
}
