package dev.fnc314.aijobtracker.frontend.features.signin.data

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount

/** Placeholder iOS [PlatformSignInHandler] implementation. */
internal actual class PlatformSignInHandler {
  /** Fails with [UnsupportedOperationException] until native iOS sign-in is implemented. */
  internal actual suspend fun signIn(): Result<UserAccount> =
    Result.failure(UnsupportedOperationException("Sign in not supported on iOS directly yet"))

  /** Returns `null` because native iOS session persistence is not yet implemented. */
  internal actual suspend fun getCurrentUser(): UserAccount? = null

  /** No-op sign-out implementation for iOS. */
  internal actual suspend fun signOut(): Result<Unit> = Result.success(Unit)
}

/** Creates an iOS [PlatformSignInHandler] instance. */
internal actual fun createPlatformSignInHandler(): PlatformSignInHandler = PlatformSignInHandler()
