package dev.fnc314.aijobtracker.frontend.features.signin.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.auth.model.AuthState
import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.LocalAuthDataSource
import dev.fnc314.aijobtracker.frontend.features.signin.data.source.RemoteAuthDataSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Default [AuthRepository] coordinating [RemoteAuthDataSource] and [LocalAuthDataSource]. */
internal class AuthRepositoryImpl(
  private val remoteDataSource: RemoteAuthDataSource,
  private val localDataSource: LocalAuthDataSource,
) : AuthRepository {
  private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
  override val authState: StateFlow<AuthState> = _authState.asStateFlow()

  override val currentUser: UserAccount?
    get() = (_authState.value as? AuthState.Authenticated)?.user

  override suspend fun signIn(): Result<UserAccount> {
    _authState.value = AuthState.Loading
    val result = remoteDataSource.signIn()
    return result.fold(
      onSuccess = { user ->
        _authState.value = AuthState.Authenticated(user)
        localDataSource.saveCachedUser(user)
        Result.success(user)
      },
      onFailure = { error ->
        _authState.value =
          AuthState.Error(
            error.message
              ?: "Authentication failed",
            error,
          )
        Result.failure(error)
      },
    )
  }

  override suspend fun signOut(): Result<Unit> {
    val result = remoteDataSource.signOut()
    _authState.value = AuthState.Unauthenticated
    localDataSource.saveCachedUser(null)
    return result
  }

  override suspend fun initAuthState() {
    val cached = localDataSource.getCachedUser()
    if (cached != null) {
      _authState.value = AuthState.Authenticated(cached)
      return
    }
    val user = remoteDataSource.getCurrentUser()
    if (user != null) {
      _authState.value = AuthState.Authenticated(user)
      localDataSource.saveCachedUser(user)
    } else {
      _authState.value = AuthState.Unauthenticated
    }
  }
}
