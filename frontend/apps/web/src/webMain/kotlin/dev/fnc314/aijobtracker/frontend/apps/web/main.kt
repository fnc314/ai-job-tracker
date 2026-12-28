package dev.fnc314.aijobtracker.frontend.apps.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.fnc314.aijobtracker.frontend.app.core.App
import dev.fnc314.aijobtracker.frontend.app.core.di.initApp

/**
 * Web application entry point initializing dependency injection and mounting [App] in [ComposeViewport].
 */
@OptIn(ExperimentalComposeUiApi::class)
public fun main() {
  initApp()
  ComposeViewport {
    App()
  }
}
