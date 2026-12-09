package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.di

import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.FilterJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.LoadAllJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.ObserveJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.SortJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.FilterJobApplicationsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.LoadAllJobApplicationsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.ObserveJobApplicationsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.SortJobApplicationsUseCaseImpl
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

/** Koin dependency injection module providing job applications list domain use cases. */
public val jobApplicationsListDomainModule: Module = module {
  factory<LoadAllJobApplicationsUseCaseImpl>() bind LoadAllJobApplicationsUseCase::class
  factory<ObserveJobApplicationsUseCaseImpl>() bind ObserveJobApplicationsUseCase::class
  factory<FilterJobApplicationsUseCaseImpl>() bind FilterJobApplicationsUseCase::class
  factory<SortJobApplicationsUseCaseImpl>() bind SortJobApplicationsUseCase::class
}
