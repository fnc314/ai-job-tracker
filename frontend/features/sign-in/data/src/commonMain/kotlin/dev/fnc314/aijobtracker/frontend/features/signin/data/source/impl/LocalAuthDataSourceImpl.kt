package dev.fnc314.aijobtracker.frontend.features.signin.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.LocalAuthDataSource

/** In-memory [LocalAuthDataSource] implementation caching the active [UserAccount]. */
internal class LocalAuthDataSourceImpl : LocalAuthDataSource {
  private var cachedUser: UserAccount? = null

  override suspend fun getCachedUser(): UserAccount? = cachedUser.also {
    AppLogger.d(TAG) { "getCachedUser present=${it != null}" }
  }

  override suspend fun saveCachedUser(user: UserAccount?) {
    cachedUser = user
    AppLogger.d(TAG) { "saveCachedUser present=${user != null}" }
  }

  private companion object {
    private const val TAG = "LocalAuthDS"
  }
}
