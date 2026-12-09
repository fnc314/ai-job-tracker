package dev.fnc314.aijobtracker.frontend.features.signin.ui.di

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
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
 * Koin module declaring UI layer dependencies and Navigation 3 entries for the sign-in feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val signInUiModule: Module = module {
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

/**
 * Aggregate Koin module uniting data, domain, and UI definitions for the sign-in feature.
 */
public val signInFeatureModule: Module = module {
}
