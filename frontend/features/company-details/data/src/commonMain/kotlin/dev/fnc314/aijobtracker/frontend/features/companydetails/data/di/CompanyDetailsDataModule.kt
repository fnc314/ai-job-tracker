package dev.fnc314.aijobtracker.frontend.features.companydetails.data.di

import dev.fnc314.aijobtracker.frontend.features.companydetails.data.repository.impl.CompanyDetailsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.companydetails.domain.repository.CompanyDetailsRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/** Koin dependency injection module providing company details data repositories. */
public val companyDetailsDataModule: Module = module {
  single<CompanyDetailsRepositoryImpl>() bind CompanyDetailsRepository::class
}
