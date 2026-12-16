package dev.fnc314.aijobtracker.frontend.core.auth

import kotlinx.coroutines.await
import kotlin.js.Promise

private fun getWebIdTokenPromise(forceRefresh: Boolean): Promise<String?> =
  js("window.__aiJobTrackerAuth ? window.__aiJobTrackerAuth.getIdToken(forceRefresh) : Promise.resolve(null)")

/** Kotlin/JS [AuthTokenProvider] implementation delegating to the Web Firebase Auth bridge. */
internal class JsAuthTokenProvider : AuthTokenProvider {
  override suspend fun getIdToken(forceRefresh: Boolean): String? =
    runCatching { getWebIdTokenPromise(forceRefresh).await() }.getOrNull()
}

/** Creates the Kotlin/JS [AuthTokenProvider] backed by the Web Firebase Auth bridge. */
public actual fun createPlatformAuthTokenProvider(): AuthTokenProvider = JsAuthTokenProvider()
