package dev.fnc314.aijobtracker.frontend.features.settings.ui

import android.os.Build
import dev.fnc314.aijobtracker.frontend.core.data.ApplicationContextHolder

/**
 * Android implementation of [AppBuildInfo] reading `versionName` and `versionCode` from [android.content.pm.PackageInfo].
 */
public actual object AppBuildInfo {
  /** Returns Android [BuildVersionInfo] with `versionName` and `versionCode`. */
  public actual fun current(): BuildVersionInfo {
    val context = ApplicationContextHolder.application
    val packageInfo = context?.runCatching {
      packageManager.getPackageInfo(packageName, 0)
    }?.getOrNull()
    val versionName = packageInfo?.versionName ?: REPO_VERSION
    val versionCode = packageInfo?.let { info ->
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode.toString()
      } else {
        @Suppress("DEPRECATION")
        info.versionCode.toString()
      }
    } ?: "unknown"
    return BuildVersionInfo(
      versionName = versionName,
      platformName = "Android",
      buildIdLabel = "versionCode",
      buildIdValue = versionCode,
    )
  }
}
