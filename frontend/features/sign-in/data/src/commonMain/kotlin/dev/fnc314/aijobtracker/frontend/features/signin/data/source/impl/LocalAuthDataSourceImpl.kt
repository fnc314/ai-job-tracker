package dev.fnc314.aijobtracker.frontend.features.signin.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import dev.fnc314.aijobtracker.frontend.core.data.source.LocalDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.LocalAuthDataSource

internal class LocalAuthDataSourceImpl(private val localDataSource: LocalDataSource? = null) : LocalAuthDataSource {
  private var cachedUser: UserAccount? = null

  override suspend fun getCachedUser(): UserAccount? = cachedUser.also {
    AppLogger.d(TAG) { "getCachedUser present=${it != null}" }
  }

  override suspend fun saveCachedUser(user: UserAccount?) {
    cachedUser = user
    AppLogger.d(TAG) { "saveCachedUser present=${user != null}" }
  }

  private companion object {
    const val TAG = "LocalAuthDS"
  }
}
