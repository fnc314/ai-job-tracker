package dev.fnc314.aijobtracker.frontend.core.network

import io.ktor.client.HttpClientConfig

public actual fun HttpClientConfig<*>.installInspector() {
  // Ktor network inspector is not supported on WasmJS target.
}
