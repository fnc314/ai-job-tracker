package dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.SignOutUseCase

/** Default [SignOutUseCase] delegating session sign-out to [AuthRepository]. */
internal class SignOutUseCaseImpl(private val authRepository: AuthRepository) : SignOutUseCase {
  override suspend fun invoke(): Result<Unit> = authRepository.signOut()
}
