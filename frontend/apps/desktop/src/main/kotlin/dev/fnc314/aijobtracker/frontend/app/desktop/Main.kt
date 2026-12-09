package dev.fnc314.aijobtracker.frontend.app.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import dev.fnc314.aijobtracker.frontend.app.core.App
import dev.fnc314.aijobtracker.frontend.app.core.di.initApp

/**
 * Entry point for the Compose Multiplatform desktop application window.
 */
public fun main() {
  initApp()
  application {
    Window(
      onCloseRequest = ::exitApplication,
      title = "AI Job Tracker",
    ) {
      App()
    }
  }
}
