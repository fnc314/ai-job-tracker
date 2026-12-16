package dev.fnc314.aijobtracker.frontend.features.signin.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.signin.data.PlatformSignInHandler
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.RemoteAuthDataSource

/** Default [RemoteAuthDataSource] delegating authentication operations to [PlatformSignInHandler]. */
internal class RemoteAuthDataSourceImpl(private val signInHandler: PlatformSignInHandler) : RemoteAuthDataSource {
  override suspend fun signIn(): Result<UserAccount> = signInHandler.signIn().also { result ->
    result.onSuccess { AppLogger.i(TAG) { "signIn succeeded" } }
      .onFailure { AppLogger.e(TAG, it) { "signIn failed" } }
  }

  override suspend fun getCurrentUser(): UserAccount? = signInHandler.getCurrentUser().also {
    AppLogger.d(TAG) { "getCurrentUser signedIn=${it != null}" }
  }

  override suspend fun signOut(): Result<Unit> = signInHandler.signOut().also { result ->
    result.onSuccess { AppLogger.i(TAG) { "signOut succeeded" } }
      .onFailure { AppLogger.e(TAG, it) { "signOut failed" } }
  }

  private companion object {
    private const val TAG = "RemoteAuthDS"
  }
}
