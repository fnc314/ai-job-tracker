package dev.fnc314.aijobtracker.frontend.core.data.platform

/** Kotlin/Wasm placeholder [PlatformPushTokenProvider] implementation returning no push token. */
internal class WasmJsPlatformPushTokenProvider : PlatformPushTokenProvider {
  override suspend fun getPushToken(): String? = null
}

/** Creates the Kotlin/Wasm [PlatformPushTokenProvider] implementation. */
public actual fun createPlatformPushTokenProvider(): PlatformPushTokenProvider = WasmJsPlatformPushTokenProvider()
