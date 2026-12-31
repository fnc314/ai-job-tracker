package dev.fnc314.aijobtracker.frontend.apps.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import dev.fnc314.aijobtracker.frontend.app.core.App
import dev.fnc314.aijobtracker.frontend.app.core.di.initApp
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTrigger
import dev.fnc314.aijobtracker.frontend.features.settings.ui.AppIconSwitcher
import kotlinx.coroutines.flow.MutableSharedFlow
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener

/**
 * Entry point for the Compose Multiplatform desktop application window.
 *
 * Initializes the shared Koin graph, triggers foreground cache revalidation whenever the window
 * regains focus, and cancels background sync jobs cleanly upon application exit.
 */
public fun main() {
  val koin = initApp()
  val syncScheduler = koin.get<BackgroundSyncScheduler>()
  val settingsRepository = koin.get<AppSettingsRepository>()
  AppIconSwitcher.applyIcon(settingsRepository.settings.value.appIconVariant)
  application {
    val openSettingsRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    Window(
      onCloseRequest = {
        syncScheduler.cancelAll()
        exitApplication()
      },
      title = "AI Job Tracker",
      onPreviewKeyEvent = { event ->
        val isMacOs = System.getProperty("os.name").orEmpty().contains("mac", ignoreCase = true)
        if (isMacOs && event.type == KeyEventType.KeyDown && event.isMetaPressed && event.key == Key.Comma) {
          openSettingsRequests.tryEmit(Unit)
          true
        } else {
          false
        }
      },
    ) {
      DisposableEffect(window) {
        val listener = object : WindowFocusListener {
          override fun windowGainedFocus(e: WindowEvent?) {
            syncScheduler.triggerImmediateSync(SyncTrigger.APP_FOREGROUND)
          }

          override fun windowLostFocus(e: WindowEvent?) = Unit
        }
        window.addWindowFocusListener(listener)
        onDispose {
          window.removeWindowFocusListener(listener)
        }
      }
      App(openSettingsRequests = openSettingsRequests)
    }
  }
}
