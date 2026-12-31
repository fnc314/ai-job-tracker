package dev.fnc314.aijobtracker.frontend.app.core

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import co.touchlab.kermit.platformLogWriter
import dev.fnc314.aijobtracker.frontend.app.core.impl.AppNavigatorImpl
import dev.fnc314.aijobtracker.frontend.app.core.ui.AppScaffold
import dev.fnc314.aijobtracker.frontend.core.auth.model.AuthState
import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncSchedulePolicy
import dev.fnc314.aijobtracker.frontend.core.designsystem.JobTrackerTheme
import dev.fnc314.aijobtracker.frontend.core.designsystem.ProvideWindowSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.SeedColors
import dev.fnc314.aijobtracker.frontend.core.designsystem.toColorOrNull
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.core.logging.kmpInspectorLogWriter
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.Navigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ProvideAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.TopLevelDestination
import dev.fnc314.aijobtracker.frontend.core.remoteconfig.RemoteConfigRepository
import dev.fnc314.aijobtracker.frontend.core.widgets.ProvideImageLoader
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.AiApplyRoute
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.JobApplicationCompaniesRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationListRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeRoute
import dev.fnc314.aijobtracker.frontend.features.settings.ui.JobApplicationSettingsRoute
import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInRoute
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.JobApplicationEditsRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.koin.compose.koinInject
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI
import kotlin.time.Duration.Companion.minutes

/**
 * Root multiplatform application entry composable.
 *
 * Expects Koin to be initialized before composition via platform startup (`initApp()`) or
 * `KoinIsolatedContext` in previews and tests. Loads visual appearance settings, monitors
 * authentication status, and coordinates navigation across all feature modules.
 *
 * @param openSettingsRequests Optional event stream requesting navigation to Settings.
 */
@Composable
public fun App(openSettingsRequests: Flow<Unit> = emptyFlow()) {
  // Initialize Kermit once to route logs to both platform loggers and KMP Inspector
  remember { AppLogger.init(platformLogWriter(), kmpInspectorLogWriter()) }
  val settingsRepository = koinInject<AppSettingsRepository>()
  val remoteConfigRepository = koinInject<RemoteConfigRepository>()
  val databaseHolder = koinInject<DatabaseHolder>()
  val settings by settingsRepository.settings.collectAsState()
  val remoteConfig by remoteConfigRepository.config.collectAsState()
  val systemDark = isSystemInDarkTheme()
  val isDark = settings.isDark(systemDark)

  val effectiveSeedColorHex =
    if (AppSettings.KEY_THEME_SEED_COLOR_HEX in settings.userOverriddenKeys) {
      settings.seedColorHex
    } else {
      remoteConfig.themeSeedColorHex
    }
  val seedColor =
    effectiveSeedColorHex.toColorOrNull()
      ?: SeedColors.ProfessionalBlue

  // Observe auth state from the AuthRepository singleton
  val authRepository = koinInject<AuthRepository>()
  val backgroundSyncScheduler = koinInject<BackgroundSyncScheduler>()
  val cacheFreshness = koinInject<CacheFreshnessTracker>()
  val isInspectionMode = LocalInspectionMode.current

  // Initialize auth state on app start (restores Firebase auth session)
  // Use rememberSaveable so auth init is skipped on config-change recompositions
  var authInitialized by rememberSaveable { mutableStateOf(isInspectionMode) }
  LaunchedEffect(isInspectionMode) {
    if (!isInspectionMode) {
      remoteConfigRepository.refresh()
      authRepository.initAuthState()
    }
    authInitialized = true
  }
  if (!authInitialized) {
    return
  }

  val authState by authRepository.authState.collectAsState()
  val isAuthenticated = authState is AuthState.Authenticated

  // Track whether login() has been called for the current auth session
  // to prevent switchRoot from firing on config-change recompositions
  var loginCalled by rememberSaveable { mutableStateOf(isAuthenticated) }

  val initialRoute: JobApplicationsTrackerNavKey =
    if (isAuthenticated) {
      JobApplicationListRoute
    } else {
      SignInRoute
    }
  val savedStateConfig = koinInject<SavedStateConfiguration>()
  val backStack = rememberNavBackStack(savedStateConfig, initialRoute)
  val navigator = remember(backStack) { Navigator(backStack) }

  // Route resolver maps TopLevelDestination to actual JobApplicationsTrackerNavKey instances
  val routeResolver: (TopLevelDestination) -> JobApplicationsTrackerNavKey = { dest ->
    when (dest) {
      TopLevelDestination.Applications -> JobApplicationListRoute
      TopLevelDestination.Companies -> JobApplicationCompaniesRoute
      TopLevelDestination.Scrape -> ScrapeRoute
      TopLevelDestination.Apply -> AiApplyRoute()
      TopLevelDestination.Edits -> JobApplicationEditsRoute
      TopLevelDestination.Settings -> JobApplicationSettingsRoute
    }
  }
  val effectiveNavBehavior =
    if (AppSettings.KEY_NAV_BACK_STACK_BEHAVIOR in settings.userOverriddenKeys) {
      settings.navBackStackBehavior
    } else {
      remoteConfig.navBackStackBehavior
    }
  val navBackStackBehavior by rememberUpdatedState(effectiveNavBehavior)
  val appNavigator =
    remember(navigator) {
      AppNavigatorImpl(
        navigator = navigator,
        routeResolver = routeResolver,
        topLevelBackStackBehavior = { navBackStackBehavior },
      )
    }

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(openSettingsRequests, appNavigator, isAuthenticated) {
    openSettingsRequests.collect {
      if (isAuthenticated) {
        appNavigator.navigateToSettings()
      }
    }
  }

  // React to authentication changes
  // Guard login() so it only fires during the initial auth transition, not on
  // every config-change recomposition when authState re-emits.
  LaunchedEffect(isAuthenticated) {
    if (isAuthenticated) {
      if (!loginCalled && navigator.backStack.lastOrNull() == SignInRoute) {
        appNavigator.login()
      }
      loginCalled = true
    } else {
      loginCalled = false
      if (navigator.backStack.lastOrNull() != SignInRoute) {
        appNavigator.logout()
      }
    }
  }

  LaunchedEffect(
    isInspectionMode,
    isAuthenticated,
    settings.backgroundSyncEnabled,
    settings.backgroundSyncIntervalMinutes,
  ) {
    if (isInspectionMode) {
      return@LaunchedEffect
    }
    if (isAuthenticated && settings.backgroundSyncEnabled) {
      backgroundSyncScheduler.schedulePeriodicSync(
        SyncSchedulePolicy(interval = settings.backgroundSyncIntervalMinutes.minutes),
      )
    } else {
      backgroundSyncScheduler.cancelAll()
      if (!isAuthenticated) {
        cacheFreshness.invalidateAll()
      }
    }
  }

  JobTrackerTheme(
    darkTheme = isDark,
    seedColor = seedColor,
  ) {
    ProvideImageLoader {
      ProvideWindowSizeClass {
        ProvideAppNavigator(appNavigator) {
          val appContent: @Composable () -> Unit = {
            Surface(
              modifier = Modifier.fillMaxSize(),
              color = MaterialTheme.colorScheme.background,
            ) {
              AppScaffold(
                navigator = navigator,
                isAuthenticated = isAuthenticated,
                snackbarHostState = snackbarHostState,
              ) { innerPadding ->
                Box(
                  modifier =
                  Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                ) {
                  AppNavDisplay(
                    navigator = navigator,
                    onBack = { appNavigator.popBackStack() },
                    modifier = Modifier.fillMaxSize(),
                  )
                }
              }
            }
          }

          LaunchedEffect(settings.enableKmpInspector) {
            setInspectorEnabled(settings.enableKmpInspector)
            databaseHolder.syncInspectorAttachment(settings.enableKmpInspector)
          }
          KmpInspector(enabled = settings.enableKmpInspector, content = appContent)
        }
      }
    }
  }
}

@OptIn(KoinExperimentalAPI::class)
@Composable
private fun AppNavDisplay(
  navigator: Navigator,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  NavDisplay(
    backStack = navigator.backStack,
    onBack = onBack,
    entryProvider = koinEntryProvider(),
    modifier = modifier,
  )
}
