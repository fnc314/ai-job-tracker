package dev.fnc314.aijobtracker.frontend.core.widgets

import androidx.compose.ui.platform.ClipEntry

internal actual fun createPlainTextClipEntry(text: String): ClipEntry =
  ClipEntry.withPlainText(text)