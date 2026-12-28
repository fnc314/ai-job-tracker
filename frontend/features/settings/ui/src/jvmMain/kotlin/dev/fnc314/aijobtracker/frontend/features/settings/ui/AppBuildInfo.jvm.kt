package dev.fnc314.aijobtracker.frontend.features.settings.ui

/**
 * Desktop JVM implementation of [AppBuildInfo].
 */
public actual object AppBuildInfo {
  /** Returns Desktop JVM [BuildVersionInfo] with [REPO_VERSION] and `java.version`. */
  public actual fun current(): BuildVersionInfo = BuildVersionInfo(
    versionName = REPO_VERSION,
    platformName = "Desktop (JVM)",
    buildIdLabel = "JVM",
    buildIdValue = System.getProperty("java.version") ?: "unknown",
  )
}
