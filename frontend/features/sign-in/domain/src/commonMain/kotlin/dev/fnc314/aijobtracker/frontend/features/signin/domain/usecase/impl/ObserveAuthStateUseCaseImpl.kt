package dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.auth.model.AuthState
import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.ObserveAuthStateUseCase
import kotlinx.coroutines.flow.StateFlow

/** Default [ObserveAuthStateUseCase] exposing authentication state from [AuthRepository]. */
internal class ObserveAuthStateUseCaseImpl(private val authRepository: AuthRepository) : ObserveAuthStateUseCase {
  override fun invoke(): StateFlow<AuthState> = authRepository.authState
}
