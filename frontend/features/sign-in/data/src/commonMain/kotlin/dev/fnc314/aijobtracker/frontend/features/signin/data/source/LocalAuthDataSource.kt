package dev.fnc314.aijobtracker.frontend.features.signin.data.source

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount

/** Local cache data source for storing the currently authenticated [UserAccount]. */
internal interface LocalAuthDataSource {
  /** Returns the locally cached [UserAccount], or `null` if none is cached. */
  suspend fun getCachedUser(): UserAccount?

  /** Saves or clears the locally cached [user] account. */
  suspend fun saveCachedUser(user: UserAccount?)
}
