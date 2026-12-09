package dev.fnc314.aijobtracker.frontend.features.signin.data.di

import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.data.createPlatformSignInHandler
import dev.fnc314.aijobtracker.frontend.features.signin.data.repository.impl.AuthRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.LocalAuthDataSource
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.RemoteAuthDataSource
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.impl.LocalAuthDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.impl.RemoteAuthDataSourceImpl
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Koin module declaring data layer dependencies for the sign-in feature.
 */
public val signInDataModule: Module = module {
  single { createPlatformSignInHandler() }
  single<RemoteAuthDataSourceImpl>() bind RemoteAuthDataSource::class
  single<LocalAuthDataSourceImpl>() bind LocalAuthDataSource::class
  single<AuthRepositoryImpl>() bind AuthRepository::class
}
