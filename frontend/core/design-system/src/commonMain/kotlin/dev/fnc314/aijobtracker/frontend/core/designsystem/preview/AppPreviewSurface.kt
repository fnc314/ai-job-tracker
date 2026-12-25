package dev.fnc314.aijobtracker.frontend.core.designsystem.preview

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import dev.fnc314.aijobtracker.frontend.core.designsystem.JobTrackerTheme
import dev.fnc314.aijobtracker.frontend.core.designsystem.LocalWindowSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.WindowHeightSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.WindowSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.WindowWidthSizeClass

/**
 * Shared preview wrapper that applies [JobTrackerTheme] and derives [LocalWindowSizeClass]
 * from the preview viewport's actual [BoxWithConstraints] dimensions.
 *
 * Using this wrapper ensures adaptive layouts (such as 1-column Compact vs. 2-column Medium/Expanded)
 * switch accurately under multi-size Compose previews and headless `android preview render`.
 *
 * @param modifier Composable layout modifier.
 * @param darkTheme Whether to render dark mode. Defaults to [isSystemInDarkTheme].
 * @param content The composable content to preview.
 */
@Composable
public fun AppPreviewSurface(
  modifier: Modifier = Modifier,
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  JobTrackerTheme(darkTheme = darkTheme) {
    Surface(
      modifier = modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.background,
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val windowSizeClass = WindowSizeClass(
          widthSizeClass = WindowWidthSizeClass.fromWidth(maxWidth),
          heightSizeClass = WindowHeightSizeClass.fromHeight(maxHeight),
        )
        CompositionLocalProvider(LocalWindowSizeClass provides windowSizeClass) {
          content()
        }
      }
    }
  }
}
