package dev.fnc314.aijobtracker.frontend.core.auth

/** iOS placeholder [AuthTokenProvider] implementation returning no ID token. */
internal class IosAuthTokenProvider : AuthTokenProvider {
  override suspend fun getIdToken(forceRefresh: Boolean): String? = null
}

/** Creates the iOS [AuthTokenProvider] implementation. */
public actual fun createPlatformAuthTokenProvider(): AuthTokenProvider = IosAuthTokenProvider()
