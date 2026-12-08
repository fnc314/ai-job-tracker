package dev.fnc314.aijobtracker.frontend.features.signin.ui

import androidx.navigation3.runtime.EntryProviderScope
import dev.fnc314.aijobtracker.frontend.core.navigation.FeatureEntryRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistrar
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActions
import dev.fnc314.aijobtracker.frontend.features_sign_in_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_sign_in_ui.generated.resources.sign_in_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/**
 * Navigation destination route for authentication and sign in.
 */
@Serializable
public data object SignInRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.sign_in_route_title

  @Transient
  override val topBarActions: TopBarActions = TopBarActions.None
}

/**
 * Navigation entry registry providing routes for the sign-in feature.
 */
public class SignInEntryRegistry :
  FeatureEntryRegistry,
  ToolbarRegistrar {
  override fun invoke(registry: ToolbarRegistry) {
    registry.register(
      SignInRoute::class,
      ToolbarConfig(
        title = { dest -> stringResource(dest.titleRes) },
        showBackButton = false,
      ),
    )
  }

  override operator fun invoke(scope: EntryProviderScope<PlatformNavKey>) {
    scope.entry<SignInRoute> {
      val viewModel = koinViewModel<SignInViewModel>()
      val navigator = LocalAppNavigator.current
      SignInScreen(
        viewModel = viewModel,
        onSignInSuccess = navigator::login,
      )
    }
  }
}
