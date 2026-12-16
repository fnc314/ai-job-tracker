package dev.fnc314.aijobtracker.frontend.core.auth

/** JVM desktop placeholder [AuthTokenProvider] implementation returning no ID token. */
internal class JvmAuthTokenProvider : AuthTokenProvider {
  override suspend fun getIdToken(forceRefresh: Boolean): String? = null
}

/** Creates the JVM desktop [AuthTokenProvider] implementation. */
public actual fun createPlatformAuthTokenProvider(): AuthTokenProvider = JvmAuthTokenProvider()
