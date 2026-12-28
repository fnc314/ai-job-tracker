package dev.fnc314.aijobtracker.frontend.features.settings.ui

import platform.Foundation.NSBundle

/**
 * iOS implementation of [AppBuildInfo] reading `CFBundleShortVersionString` and `CFBundleVersion` from [NSBundle].
 */
public actual object AppBuildInfo {
  /** Returns iOS [BuildVersionInfo] with `CFBundleShortVersionString` and `CFBundleVersion`. */
  public actual fun current(): BuildVersionInfo {
    val bundle = NSBundle.mainBundle
    val versionName =
      (bundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String) ?: REPO_VERSION
    val buildNumber =
      (bundle.objectForInfoDictionaryKey("CFBundleVersion") as? String) ?: "1"
    return BuildVersionInfo(
      versionName = versionName,
      platformName = "iOS",
      buildIdLabel = "CFBundleVersion",
      buildIdValue = buildNumber,
    )
  }
}
