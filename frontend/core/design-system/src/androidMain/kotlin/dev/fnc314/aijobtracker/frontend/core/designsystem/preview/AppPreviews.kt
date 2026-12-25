package dev.fnc314.aijobtracker.frontend.core.designsystem.preview

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/**
 * Compile-time constants mirroring [PreviewViewport] and [PreviewThemeMode] for `@Preview` annotations.
 *
 * Kotlin annotation parameters require compile-time constants; keep these values synchronized
 * with [PreviewViewport].
 */
public object PreviewViewportConstants {
  /** Compact phone preview group. */
  public const val GROUP_COMPACT: String = "Compact"

  /** Compact phone width in dp. */
  public const val COMPACT_WIDTH_DP: Int = 412

  /** Compact phone height in dp. */
  public const val COMPACT_HEIGHT_DP: Int = 915

  /** Medium foldable preview group. */
  public const val GROUP_MEDIUM: String = "Medium"

  /** Medium foldable width in dp. */
  public const val MEDIUM_WIDTH_DP: Int = 700

  /** Medium foldable height in dp. */
  public const val MEDIUM_HEIGHT_DP: Int = 840

  /** Expanded tablet preview group. */
  public const val GROUP_EXPANDED: String = "Expanded"

  /** Expanded tablet width in dp. */
  public const val EXPANDED_WIDTH_DP: Int = 1280

  /** Expanded tablet height in dp. */
  public const val EXPANDED_HEIGHT_DP: Int = 800

  /** Desktop and Web preview group. */
  public const val GROUP_DESKTOP: String = "Desktop"

  /** Desktop and Web width in dp. */
  public const val DESKTOP_WIDTH_DP: Int = 1440

  /** Desktop and Web height in dp. */
  public const val DESKTOP_HEIGHT_DP: Int = 900
}

/**
 * MultiPreview rendering a composable in both Light and Dark themes with `showBackground = true`.
 */
@Preview(
  name = "Light",
  group = "Theme",
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
  name = "Dark",
  group = "Theme",
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
public annotation class ThemePreviews

/**
 * MultiPreview rendering a composable on a Compact phone viewport (412 x 915 dp) in Light and Dark themes.
 */
@Preview(
  name = "Phone - Light",
  group = PreviewViewportConstants.GROUP_COMPACT,
  widthDp = PreviewViewportConstants.COMPACT_WIDTH_DP,
  heightDp = PreviewViewportConstants.COMPACT_HEIGHT_DP,
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
  name = "Phone - Dark",
  group = PreviewViewportConstants.GROUP_COMPACT,
  widthDp = PreviewViewportConstants.COMPACT_WIDTH_DP,
  heightDp = PreviewViewportConstants.COMPACT_HEIGHT_DP,
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
public annotation class CompactPhonePreviews

/**
 * MultiPreview rendering a composable on a Medium foldable viewport (700 x 840 dp) in Light and Dark themes.
 */
@Preview(
  name = "Foldable - Light",
  group = PreviewViewportConstants.GROUP_MEDIUM,
  widthDp = PreviewViewportConstants.MEDIUM_WIDTH_DP,
  heightDp = PreviewViewportConstants.MEDIUM_HEIGHT_DP,
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
  name = "Foldable - Dark",
  group = PreviewViewportConstants.GROUP_MEDIUM,
  widthDp = PreviewViewportConstants.MEDIUM_WIDTH_DP,
  heightDp = PreviewViewportConstants.MEDIUM_HEIGHT_DP,
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
public annotation class MediumFoldablePreviews

/**
 * MultiPreview rendering a composable on an Expanded tablet viewport (1280 x 800 dp) in Light and Dark themes.
 */
@Preview(
  name = "Tablet - Light",
  group = PreviewViewportConstants.GROUP_EXPANDED,
  widthDp = PreviewViewportConstants.EXPANDED_WIDTH_DP,
  heightDp = PreviewViewportConstants.EXPANDED_HEIGHT_DP,
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
  name = "Tablet - Dark",
  group = PreviewViewportConstants.GROUP_EXPANDED,
  widthDp = PreviewViewportConstants.EXPANDED_WIDTH_DP,
  heightDp = PreviewViewportConstants.EXPANDED_HEIGHT_DP,
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
public annotation class ExpandedTabletPreviews

/**
 * MultiPreview rendering a composable on a Desktop / Web viewport (1440 x 900 dp) in Light and Dark themes.
 */
@Preview(
  name = "Desktop / Web - Light",
  group = PreviewViewportConstants.GROUP_DESKTOP,
  widthDp = PreviewViewportConstants.DESKTOP_WIDTH_DP,
  heightDp = PreviewViewportConstants.DESKTOP_HEIGHT_DP,
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
  name = "Desktop / Web - Dark",
  group = PreviewViewportConstants.GROUP_DESKTOP,
  widthDp = PreviewViewportConstants.DESKTOP_WIDTH_DP,
  heightDp = PreviewViewportConstants.DESKTOP_HEIGHT_DP,
  showBackground = true,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
public annotation class DesktopWebPreviews

/**
 * Composite MultiPreview rendering Compact Phone, Medium Foldable, Expanded Tablet, and Desktop/Web
 * viewports in both Light and Dark themes.
 */
@CompactPhonePreviews
@MediumFoldablePreviews
@ExpandedTabletPreviews
@DesktopWebPreviews
public annotation class AdaptiveDevicePreviews
