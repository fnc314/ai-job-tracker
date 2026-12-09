package dev.fnc314.aijobtracker.frontend

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.fnc314.aijobtracker.frontend.app.core.App
import dev.fnc314.aijobtracker.frontend.app.core.di.initApp

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
  initApp()
  ComposeViewport {
    App()
  }
}
