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

/** Browser WasmJS [PlatformSignInHandler] bridging to the window Firebase auth helper. */
@OptIn(ExperimentalWasmJsInterop::class)
internal actual class PlatformSignInHandler {
  /** Launches browser Google Sign-In via the WasmJS auth bridge and decodes the [UserAccount]. */
  internal actual suspend fun signIn(): Result<UserAccount> = runCatching {
    val raw = signInWithGooglePromise().await<JsString?>()?.toString()
      ?: error("Google Sign-In returned an empty user payload.")
    authJson.decodeFromString<UserAccount>(raw)
  }

  /** Queries the WasmJS auth bridge for the currently authenticated user, or returns `null`. */
  internal actual suspend fun getCurrentUser(): UserAccount? = runCatching {
    val raw = getCurrentUserPromise().await<JsString?>()?.toString() ?: return null
    authJson.decodeFromString<UserAccount>(raw)
  }.getOrNull()

  /** Invokes sign-out on the browser WasmJS auth bridge. */
  internal actual suspend fun signOut(): Result<Unit> = runCatching {
    signOutPromise().await<JsAny?>()
    Unit
  }
}

/** Creates a WasmJS [PlatformSignInHandler] instance. */
internal actual fun createPlatformSignInHandler(): PlatformSignInHandler = PlatformSignInHandler()
