package dev.fnc314.aijobtracker.frontend.features.signin.data.source

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount

/** Remote authentication data source delegating sign-in and session queries to the platform. */
internal interface RemoteAuthDataSource {
  /** Performs an interactive sign-in flow and returns the resulting [UserAccount]. */
  suspend fun signIn(): Result<UserAccount>

  /** Retrieves the currently authenticated [UserAccount], or `null` if not signed in. */
  suspend fun getCurrentUser(): UserAccount?

  /** Signs out the active remote authentication session. */
  suspend fun signOut(): Result<Unit>
}
