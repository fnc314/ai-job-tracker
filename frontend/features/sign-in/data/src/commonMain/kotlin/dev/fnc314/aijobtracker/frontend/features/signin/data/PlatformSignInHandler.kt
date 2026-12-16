package dev.fnc314.aijobtracker.frontend.features.signin.data

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount

/** Platform-specific authentication handler executing interactive sign-in and session lookup. */
internal expect class PlatformSignInHandler {
  /** Initiates platform-native sign-in and returns the authenticated [UserAccount]. */
  internal suspend fun signIn(): Result<UserAccount>

  /** Returns the currently signed-in [UserAccount], or `null` when unauthenticated. */
  internal suspend fun getCurrentUser(): UserAccount?

  /** Signs out the current user and clears platform session state. */
  internal suspend fun signOut(): Result<Unit>
}

/** Instantiates the platform-appropriate [PlatformSignInHandler]. */
internal expect fun createPlatformSignInHandler(): PlatformSignInHandler
