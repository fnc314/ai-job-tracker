package dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.SignInUseCase

/** Default [SignInUseCase] delegating interactive authentication to [AuthRepository]. */
internal class SignInUseCaseImpl(private val authRepository: AuthRepository) : SignInUseCase {
  override suspend fun invoke(): Result<UserAccount> = authRepository.signIn()
}
