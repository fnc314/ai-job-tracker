package dev.fnc314.aijobtracker.frontend.features.companieslist.domain.di

import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.FilterCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.LoadAllCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.SortCompaniesUseCase
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

/** Koin dependency injection module providing companies list domain use cases. */
public val companiesListDomainModule: Module = module {
  factory<LoadAllCompaniesUseCase>()
  factory<FilterCompaniesUseCase>()
  factory<SortCompaniesUseCase>()
}
