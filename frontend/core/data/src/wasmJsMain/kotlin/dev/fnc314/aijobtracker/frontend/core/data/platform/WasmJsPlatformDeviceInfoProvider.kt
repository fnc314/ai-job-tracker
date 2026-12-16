package dev.fnc314.aijobtracker.frontend.core.data.platform

import dev.fnc314.aijobtracker.frontend.core.data.model.DevicePlatform
import dev.fnc314.aijobtracker.frontend.core.data.model.PlatformDeviceInfo

/** Kotlin/Wasm [PlatformDeviceInfoProvider] implementation returning web client metadata. */
internal class WasmJsPlatformDeviceInfoProvider : PlatformDeviceInfoProvider {
  override fun getDeviceInfo(): PlatformDeviceInfo = PlatformDeviceInfo(
    installationId = "wasm-client",
    platform = DevicePlatform.DEVICE_PLATFORM_WEB,
    make = "Web Browser",
    model = "WebAssembly",
    osVersion = "Web",
    appVersion = "1.0.0",
  )
}

/** Creates the Kotlin/Wasm [PlatformDeviceInfoProvider] implementation. */
public actual fun createPlatformDeviceInfoProvider(): PlatformDeviceInfoProvider = WasmJsPlatformDeviceInfoProvider()
