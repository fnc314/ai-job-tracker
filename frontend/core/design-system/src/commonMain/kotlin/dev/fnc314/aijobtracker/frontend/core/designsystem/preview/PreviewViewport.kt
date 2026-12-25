package dev.fnc314.aijobtracker.frontend.core.designsystem.preview

/**
 * Canonical device viewport specifications for Compose MultiPreview and headless screenshot rendering.
 *
 * Covers Compact phones, Medium foldables, Expanded tablets, and Desktop/Web layouts so every
 * adaptive breakpoint in the application can be verified without physical hardware.
 *
 * @property displayName Human-readable viewport label.
 * @property group Preview group name corresponding to the adaptive layout tier.
 * @property widthDp Viewport width in density-independent pixels.
 * @property heightDp Viewport height in density-independent pixels.
 */
public enum class PreviewViewport(
  public val displayName: String,
  public val group: String,
  public val widthDp: Int,
  public val heightDp: Int,
) {
  /** Compact portrait phone viewport (412 x 915 dp). */
  COMPACT_PHONE(
    displayName = "Phone",
    group = "Compact",
    widthDp = 412,
    heightDp = 915,
  ),

  /** Medium foldable / small tablet viewport (700 x 840 dp). */
  MEDIUM_FOLDABLE(
    displayName = "Foldable",
    group = "Medium",
    widthDp = 700,
    heightDp = 840,
  ),

  /** Expanded landscape tablet viewport (1280 x 800 dp). */
  EXPANDED_TABLET(
    displayName = "Tablet",
    group = "Expanded",
    widthDp = 1280,
    heightDp = 800,
  ),

  /** Desktop and Web browser viewport (1440 x 900 dp). */
  DESKTOP_WEB(
    displayName = "Desktop / Web",
    group = "Desktop",
    widthDp = 1440,
    heightDp = 900,
  ),
}

/**
 * Canonical Light and Dark theme modes for Compose previews.
 *
 * @property displayName Human-readable theme label.
 * @property isDark Whether this mode represents dark theme.
 */
public enum class PreviewThemeMode(public val displayName: String, public val isDark: Boolean) {
  /** Standard light mode. */
  LIGHT(displayName = "Light", isDark = false),

  /** Standard dark mode. */
  DARK(displayName = "Dark", isDark = true),
}
