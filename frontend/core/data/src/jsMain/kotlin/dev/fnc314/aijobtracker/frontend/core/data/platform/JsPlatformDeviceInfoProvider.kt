package dev.fnc314.aijobtracker.frontend.core.data.platform

import dev.fnc314.aijobtracker.frontend.core.data.model.DevicePlatform
import dev.fnc314.aijobtracker.frontend.core.data.model.PlatformDeviceInfo

/** Kotlin/JS [PlatformDeviceInfoProvider] implementation returning web client metadata. */
internal class JsPlatformDeviceInfoProvider : PlatformDeviceInfoProvider {
  override fun getDeviceInfo(): PlatformDeviceInfo = PlatformDeviceInfo(
    installationId = "web-client",
    platform = DevicePlatform.DEVICE_PLATFORM_WEB,
    make = "Web Browser",
    model = "JavaScript",
    osVersion = "Web",
    appVersion = "1.0.0",
  )
}

/** Creates the Kotlin/JS [PlatformDeviceInfoProvider] implementation. */
public actual fun createPlatformDeviceInfoProvider(): PlatformDeviceInfoProvider = JsPlatformDeviceInfoProvider()
