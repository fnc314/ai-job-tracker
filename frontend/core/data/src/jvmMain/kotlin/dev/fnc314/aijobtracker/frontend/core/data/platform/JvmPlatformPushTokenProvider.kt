package dev.fnc314.aijobtracker.frontend.core.data.platform

/** JVM desktop placeholder [PlatformPushTokenProvider] implementation returning no push token. */
internal class JvmPlatformPushTokenProvider : PlatformPushTokenProvider {
  override suspend fun getPushToken(): String? = null
}

/** Creates the JVM desktop [PlatformPushTokenProvider] implementation. */
public actual fun createPlatformPushTokenProvider(): PlatformPushTokenProvider = JvmPlatformPushTokenProvider()
