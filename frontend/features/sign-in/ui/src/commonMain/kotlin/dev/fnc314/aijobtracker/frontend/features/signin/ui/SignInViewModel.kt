package dev.fnc314.aijobtracker.frontend.features.signin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.core.auth.model.AuthState
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.ObserveAuthStateUseCase
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.SignInUseCase
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.SignOutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Timeout used in [kotlinx.coroutines.flow.Flow.stateIn] */
private const val STOP_TIMEOUT_MILLIS = 5000L

/**
 * Presentation ViewModel managing authentication flows and session monitoring.
 *
 * @param signInUseCase Use case triggering authentication.
 * @param signOutUseCase Use case clearing authenticated credentials.
 * @param observeAuthStateUseCase Use case observing realtime session states.
 */
public class SignInViewModel(
  private val signInUseCase: SignInUseCase,
  private val signOutUseCase: SignOutUseCase,
  observeAuthStateUseCase: ObserveAuthStateUseCase,
) : ViewModel() {
  private val isSigningIn: MutableStateFlow<Boolean> = MutableStateFlow(false)
  private val errorMessage: MutableStateFlow<String?> = MutableStateFlow(null)

  /**
   * Observable stream of [SignInUiState] reflecting current session credentials, in-progress signs, and errors.
   */
  public val uiState: StateFlow<SignInUiState> =
    combine(
      observeAuthStateUseCase(),
      isSigningIn,
      errorMessage,
    ) { authState, isSigningIn, errorMessage ->
      when {
        isSigningIn -> SignInUiState.SigningIn
        errorMessage != null -> SignInUiState.Error(errorMessage)
        authState is AuthState.Authenticated -> SignInUiState.Authenticated(authState.user.toUiModel())
        authState is AuthState.Error -> SignInUiState.Error(authState.message)
        authState is AuthState.Loading -> SignInUiState.SigningIn
        else -> SignInUiState.Unauthenticated
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = SignInUiState.Unauthenticated,
    )

  /**
   * Dispatches a user intent to be processed by this ViewModel.
   *
   * @param intent The [SignInUiIntent] to process.
   */
  public fun onIntent(intent: SignInUiIntent) {
    when (intent) {
      is SignInUiIntent.ClickSignIn -> handleSignIn()
      is SignInUiIntent.ClickSignOut -> handleSignOut()
      is SignInUiIntent.ClearError -> clearError()
    }
  }

  private fun handleSignIn() {
    println("[SignInViewModel] handleSignIn: Starting sign-in")
    viewModelScope.launch {
      isSigningIn.value = true
      errorMessage.value = null
      val result = signInUseCase()
      result.onSuccess { user ->
        println("[SignInViewModel] handleSignIn: Success - ${user.displayName ?: user.email}")
      }
      result.onFailure { error ->
        println("[SignInViewModel] handleSignIn: Failed - ${error.message}")
        errorMessage.value = error.message ?: "Sign-in failed"
      }
      isSigningIn.value = false
    }
  }

  private fun handleSignOut() {
    println("[SignInViewModel] handleSignOut: Signing out")
    viewModelScope.launch {
      signOutUseCase()
      println("[SignInViewModel] handleSignOut: Complete")
    }
  }

  private fun clearError() {
    errorMessage.value = null
  }
}
