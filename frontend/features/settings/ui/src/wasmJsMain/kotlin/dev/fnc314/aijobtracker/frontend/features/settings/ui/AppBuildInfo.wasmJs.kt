package dev.fnc314.aijobtracker.frontend.features.settings.ui

/**
 * Web WasmJS implementation of [AppBuildInfo].
 */
public actual object AppBuildInfo {
  /** Returns Web WasmJS [BuildVersionInfo] with [REPO_VERSION] and Kotlin/WasmJS runtime label. */
  public actual fun current(): BuildVersionInfo = BuildVersionInfo(
    versionName = REPO_VERSION,
    platformName = "Web (WasmJS)",
    buildIdLabel = "Runtime",
    buildIdValue = "Kotlin/WasmJS",
  )
}
