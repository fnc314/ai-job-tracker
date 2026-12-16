package dev.fnc314.aijobtracker.frontend.core.auth

import kotlinx.coroutines.await
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsString
import kotlin.js.Promise

@OptIn(ExperimentalWasmJsInterop::class)
private fun getWebIdTokenPromise(forceRefresh: Boolean): Promise<JsString?> =
  js("window.__aiJobTrackerAuth ? window.__aiJobTrackerAuth.getIdToken(forceRefresh) : Promise.resolve(null)")

/** Kotlin/Wasm [AuthTokenProvider] implementation delegating to the Web Firebase Auth bridge. */
@OptIn(ExperimentalWasmJsInterop::class)
internal class WasmJsAuthTokenProvider : AuthTokenProvider {
  override suspend fun getIdToken(forceRefresh: Boolean): String? =
    runCatching { getWebIdTokenPromise(forceRefresh).await<JsString?>()?.toString() }.getOrNull()
}

/** Creates the Kotlin/Wasm [AuthTokenProvider] backed by the Web Firebase Auth bridge. */
public actual fun createPlatformAuthTokenProvider(): AuthTokenProvider = WasmJsAuthTokenProvider()
