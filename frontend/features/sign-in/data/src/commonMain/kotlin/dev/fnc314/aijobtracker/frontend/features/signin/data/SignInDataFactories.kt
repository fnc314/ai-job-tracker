package dev.fnc314.aijobtracker.frontend.features.signin.data

import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.data.repository.impl.AuthRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.impl.LocalAuthDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.impl.RemoteAuthDataSourceImpl

/**
 * Creates an [AuthRepository] wired with the platform sign-in handler, a remote auth source,
 * and an in-memory local auth cache.
 *
 * @return A configured [AuthRepository] instance.
 */
public fun createAuthRepository(): AuthRepository = AuthRepositoryImpl(
  remoteDataSource = RemoteAuthDataSourceImpl(signInHandler = createPlatformSignInHandler()),
  localDataSource = LocalAuthDataSourceImpl(),
)
