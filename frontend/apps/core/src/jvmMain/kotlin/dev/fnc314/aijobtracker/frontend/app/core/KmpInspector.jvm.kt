package dev.fnc314.aijobtracker.frontend.app.core

import androidx.compose.runtime.Composable

/**
 * Renders [content] unchanged because the desktop Inspector artifact requires a newer Java runtime.
 *
 * @param enabled Whether the Inspector overlay is enabled; ignored on desktop.
 * @param content Application content to render.
 * @return `Unit` after rendering [content].
 */
@Composable
public actual fun KmpInspector(enabled: Boolean, content: @Composable () -> Unit) {
  content()
}

/**
 * Does nothing because the Inspector overlay is unavailable on the Java 21 desktop runtime.
 *
 * @param enabled Whether the Inspector overlay should be enabled; ignored on desktop.
 * @return `Unit` after doing nothing.
 */
public actual fun setInspectorEnabled(enabled: Boolean) {
  // No-op on JVM
}
