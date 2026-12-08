package dev.fnc314.aijobtracker.frontend.core.network

import io.ktor.client.HttpClientConfig

/**
 * Does not install the Inspector plugin because its JVM artifact requires Java 25.
 *
 * @receiver Client configuration left unchanged on desktop.
 * @return `Unit` after leaving the configuration unchanged.
 */
public actual fun HttpClientConfig<*>.installInspector() {
  // No-op on JVM
}
