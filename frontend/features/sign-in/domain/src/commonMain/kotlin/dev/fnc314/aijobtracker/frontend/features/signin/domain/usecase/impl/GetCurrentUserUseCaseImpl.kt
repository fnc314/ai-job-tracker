package dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.GetCurrentUserUseCase

/** Default [GetCurrentUserUseCase] returning the current user from [AuthRepository]. */
internal class GetCurrentUserUseCaseImpl(private val authRepository: AuthRepository) : GetCurrentUserUseCase {
  override fun invoke(): UserAccount? = authRepository.currentUser
}
