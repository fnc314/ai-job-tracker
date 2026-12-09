package dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.di

import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.usecase.CreateJobApplicationUseCase
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.usecase.CreateLeadUseCase
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.usecase.impl.CreateJobApplicationUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.usecase.impl.CreateLeadUseCaseImpl
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

/**
 * Koin module declaring domain use case bindings for the add job application feature.
 */
public val addJobApplicationDomainModule: Module = module {
  factory<CreateJobApplicationUseCaseImpl>() bind CreateJobApplicationUseCase::class
  factory<CreateLeadUseCaseImpl>() bind CreateLeadUseCase::class
}
