package dev.fnc314.aijobtracker.frontend.core.data.platform

/** Kotlin/JS placeholder [PlatformPushTokenProvider] implementation returning no push token. */
internal class JsPlatformPushTokenProvider : PlatformPushTokenProvider {
  override suspend fun getPushToken(): String? = null
}

/** Creates the Kotlin/JS [PlatformPushTokenProvider] implementation. */
public actual fun createPlatformPushTokenProvider(): PlatformPushTokenProvider = JsPlatformPushTokenProvider()
