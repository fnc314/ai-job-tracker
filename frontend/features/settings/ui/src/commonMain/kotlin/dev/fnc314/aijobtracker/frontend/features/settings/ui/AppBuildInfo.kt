package dev.fnc314.aijobtracker.frontend.features.settings.ui

/**
 * Cross-platform application version and build-tracking metadata.
 *
 * @property versionName Semantic version string (`X.Y.Z`).
 * @property platformName Human-readable target platform name.
 * @property buildIdLabel Platform-specific build identifier label (e.g. `versionCode`, `CFBundleVersion`).
 * @property buildIdValue Platform-specific build identifier value.
 */
public data class BuildVersionInfo(
  public val versionName: String,
  public val platformName: String,
  public val buildIdLabel: String,
  public val buildIdValue: String,
)

/**
 * Provides the active target's [BuildVersionInfo].
 */
public expect object AppBuildInfo {
  /** Returns the [BuildVersionInfo] for the running platform target. */
  public fun current(): BuildVersionInfo
}
