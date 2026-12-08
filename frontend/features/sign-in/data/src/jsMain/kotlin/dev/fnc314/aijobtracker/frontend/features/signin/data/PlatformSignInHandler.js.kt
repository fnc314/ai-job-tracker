package dev.fnc314.aijobtracker.frontend.features.signin.data

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import kotlinx.coroutines.await
import kotlinx.serialization.json.Json
import kotlin.js.Promise

private val authJson = Json { ignoreUnknownKeys = true }

private fun signInWithGooglePromise(): Promise<String?> = js(
  "window.__aiJobTrackerAuth ? window.__aiJobTrackerAuth.signInWithGoogleJson() " +
    ": Promise.reject(new Error('Auth bridge unavailable'))",
)

private fun getCurrentUserPromise(): Promise<String?> =
  js("window.__aiJobTrackerAuth ? window.__aiJobTrackerAuth.getCurrentUserJson() : Promise.resolve(null)")

private fun signOutPromise(): Promise<Any?> =
  js("window.__aiJobTrackerAuth ? window.__aiJobTrackerAuth.signOut() : Promise.resolve(null)")

internal actual class PlatformSignInHandler {
  actual suspend fun signIn(): Result<UserAccount> = runCatching {
    val raw = signInWithGooglePromise().await()
      ?: error("Google Sign-In returned an empty user payload.")
    authJson.decodeFromString<UserAccount>(raw)
  }

  actual suspend fun getCurrentUser(): UserAccount? = runCatching {
    val raw = getCurrentUserPromise().await() ?: return null
    authJson.decodeFromString<UserAccount>(raw)
  }.getOrNull()

  actual suspend fun signOut(): Result<Unit> = runCatching {
    signOutPromise().await()
    Unit
  }
}

internal actual fun createPlatformSignInHandler(): PlatformSignInHandler = PlatformSignInHandler()
