package dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.impl.GetCurrentUserUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.impl.ObserveAuthStateUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.impl.SignInUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.impl.SignOutUseCaseImpl

/**
 * Creates a [SignInUseCase] backed by [authRepository].
 *
 * @param authRepository Authentication repository.
 * @return A configured [SignInUseCase] instance.
 */
public fun createSignInUseCase(authRepository: AuthRepository): SignInUseCase =
  SignInUseCaseImpl(authRepository = authRepository)

/**
 * Creates a [SignOutUseCase] backed by [authRepository].
 *
 * @param authRepository Authentication repository.
 * @return A configured [SignOutUseCase] instance.
 */
public fun createSignOutUseCase(authRepository: AuthRepository): SignOutUseCase =
  SignOutUseCaseImpl(authRepository = authRepository)

/**
 * Creates an [ObserveAuthStateUseCase] backed by [authRepository].
 *
 * @param authRepository Authentication repository.
 * @return A configured [ObserveAuthStateUseCase] instance.
 */
public fun createObserveAuthStateUseCase(authRepository: AuthRepository): ObserveAuthStateUseCase =
  ObserveAuthStateUseCaseImpl(authRepository = authRepository)

/**
 * Creates a [GetCurrentUserUseCase] backed by [authRepository].
 *
 * @param authRepository Authentication repository.
 * @return A configured [GetCurrentUserUseCase] instance.
 */
public fun createGetCurrentUserUseCase(authRepository: AuthRepository): GetCurrentUserUseCase =
  GetCurrentUserUseCaseImpl(authRepository = authRepository)
