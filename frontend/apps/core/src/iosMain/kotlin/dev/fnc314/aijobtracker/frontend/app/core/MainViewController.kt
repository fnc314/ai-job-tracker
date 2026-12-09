package dev.fnc314.aijobtracker.frontend.app.core

import androidx.compose.ui.window.ComposeUIViewController
import dev.fnc314.aijobtracker.frontend.app.core.di.initApp
import org.koin.core.Koin
import org.koin.dsl.KoinAppDeclaration
import platform.UIKit.UIViewController

/**
 * Zero-argument Swift-friendly entry point initializing the shared Koin graph on iOS.
 *
 * Idempotent: safe to invoke from `iOSApp.init()`, `AppDelegate`, push-notification lifecycle
 * callbacks, `BGTaskScheduler` handlers, and [MainViewController].
 *
 * @return The active [Koin] container instance.
 */
public fun initIosApp(): Koin = initApp()

/**
 * Initializes the shared Koin graph on iOS with platform-specific Koin configuration.
 *
 * Idempotent: safe to call from Swift `AppDelegate` / notification lifecycle hooks and
 * [MainViewController].
 *
 * @param platformConfig iOS-specific Koin configuration block for platform bindings such as
 *   push notification delegates.
 * @return The active [Koin] container instance.
 */
public fun initIosApp(platformConfig: KoinAppDeclaration): Koin = initApp(platformConfig)

/**
 * iOS entry point creating the root [UIViewController] hosting the Compose Multiplatform [App].
 *
 * Ensures the shared Koin graph is initialized prior to composing [App].
 */
public fun MainViewController(): UIViewController {
  initIosApp()
  return ComposeUIViewController { App() }
}
