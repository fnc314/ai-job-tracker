package dev.fnc314.aijobtracker.frontend.features.signin.module

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.signin.data.createAuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.createGetCurrentUserUseCase
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.createObserveAuthStateUseCase
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.createSignInUseCase
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.createSignOutUseCase
import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInRoute
import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInScreen
import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Top-level Koin dependency injection module assembling the sign-in feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val signInModule: Module = module {
  single { createAuthRepository() }
  factory { createSignInUseCase(authRepository = get()) }
  factory { createSignOutUseCase(authRepository = get()) }
  factory { createObserveAuthStateUseCase(authRepository = get()) }
  factory { createGetCurrentUserUseCase(authRepository = get()) }
  viewModel<SignInViewModel>()
  navigation<SignInRoute> {
    val viewModel = koinViewModel<SignInViewModel>()
    val navigator = LocalAppNavigator.current
    SignInScreen(
      viewModel = viewModel,
      onSignInSuccess = navigator::login,
    )
  }
}
