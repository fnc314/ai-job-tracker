package dev.fnc314.aijobtracker.frontend.core.widgets

import android.content.ClipData
import androidx.compose.ui.platform.ClipEntry

internal actual fun createPlainTextClipEntry(text: String): ClipEntry =
  ClipEntry(ClipData.newPlainText(null, text))