package dev.fnc314.aijobtracker.frontend.core.auth

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

/** Android [AuthTokenProvider] implementation backed by Firebase Authentication. */
internal class AndroidAuthTokenProvider : AuthTokenProvider {
  override suspend fun getIdToken(forceRefresh: Boolean): String? {
    val user = FirebaseAuth.getInstance().currentUser ?: return null
    return try {
      user.getIdToken(forceRefresh).await()?.token
    } catch (_: Throwable) {
      null
    }
  }
}

/** Creates the Android [AuthTokenProvider] backed by Firebase Authentication. */
public actual fun createPlatformAuthTokenProvider(): AuthTokenProvider = AndroidAuthTokenProvider()
