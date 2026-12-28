package dev.fnc314.aijobtracker.frontend.features.settings.ui

/**
 * Web JS implementation of [AppBuildInfo].
 */
public actual object AppBuildInfo {
  /** Returns Web JS [BuildVersionInfo] with [REPO_VERSION] and Kotlin/JS runtime label. */
  public actual fun current(): BuildVersionInfo = BuildVersionInfo(
    versionName = REPO_VERSION,
    platformName = "Web (JS)",
    buildIdLabel = "Runtime",
    buildIdValue = "Kotlin/JS",
  )
}
