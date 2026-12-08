package dev.fnc314.aijobtracker.frontend.features.signin.data

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import kotlinx.coroutines.await
import kotlinx.serialization.json.Json
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsString
import kotlin.js.Promise

private val authJson = Json { ignoreUnknownKeys = true }

@OptIn(ExperimentalWasmJsInterop::class)
private fun signInWithGooglePromise(): Promise<JsString?> = js(
  "window.__aiJobTrackerAuth ? window.__aiJobTrackerAuth.signInWithGoogleJson() " +
    ": Promise.reject(new Error('Auth bridge unavailable'))",
)

@OptIn(ExperimentalWasmJsInterop::class)
private fun getCurrentUserPromise(): Promise<JsString?> =
  js("window.__aiJobTrackerAuth ? window.__aiJobTrackerAuth.getCurrentUserJson() : Promise.resolve(null)")

@OptIn(ExperimentalWasmJsInterop::class)
private fun signOutPromise(): Promise<JsAny?> =
  js("window.__aiJobTrackerAuth ? window.__aiJobTrackerAuth.signOut() : Promise.resolve(null)")

@OptIn(ExperimentalWasmJsInterop::class)
internal actual class PlatformSignInHandler {
  actual suspend fun signIn(): Result<UserAccount> = runCatching {
    val raw = signInWithGooglePromise().await<JsString?>()?.toString()
      ?: error("Google Sign-In returned an empty user payload.")
    authJson.decodeFromString<UserAccount>(raw)
  }

  actual suspend fun getCurrentUser(): UserAccount? = runCatching {
    val raw = getCurrentUserPromise().await<JsString?>()?.toString() ?: return null
    authJson.decodeFromString<UserAccount>(raw)
  }.getOrNull()

  actual suspend fun signOut(): Result<Unit> = runCatching {
    signOutPromise().await<JsAny?>()
    Unit
  }
}

internal actual fun createPlatformSignInHandler(): PlatformSignInHandler = PlatformSignInHandler()
