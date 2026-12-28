package dev.fnc314.aijobtracker.frontend.apps.android.previews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.fnc314.aijobtracker.frontend.core.designsystem.LocalWindowSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.AppPreviewSurface
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.CompactPhonePreviews
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.DesktopWebPreviews
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.ExpandedTabletPreviews
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.MediumFoldablePreviews
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing

/**
 * Step 1 of a narrow-to-wide adaptive user flow: starts on a Compact phone viewport.
 */
@CompactPhonePreviews
@Composable
internal fun FlowStep01CompactEntryPreview() {
  AppPreviewSurface {
    AdaptiveFlowStageCard(
      stepLabel = "Step 1 · Compact Phone",
      headline = "Job Applications List",
      detail = "User browses open applications on a narrow portrait phone.",
    )
  }
}

/**
 * Step 2 of a narrow-to-wide adaptive user flow: unfolds to a Medium foldable viewport.
 */
@MediumFoldablePreviews
@Composable
internal fun FlowStep02MediumDetailsPreview() {
  AppPreviewSurface {
    AdaptiveFlowStageCard(
      stepLabel = "Step 2 · Medium Foldable",
      headline = "Application Details (2-Column)",
      detail = "User opens Zebra Technologies details with side-by-side summary and artifacts.",
    )
  }
}

/**
 * Step 3 of a narrow-to-wide adaptive user flow: transitions to an Expanded tablet viewport.
 */
@ExpandedTabletPreviews
@Composable
internal fun FlowStep03ExpandedDocumentPreview() {
  AppPreviewSurface {
    AdaptiveFlowStageCard(
      stepLabel = "Step 3 · Expanded Tablet",
      headline = "Framed PDF Resume Preview",
      detail = "User inspects the tailored 2-page PDF inside a crisp white paper sheet container.",
    )
  }
}

/**
 * Step 4 of a narrow-to-wide adaptive user flow: concludes on a Desktop / Web viewport.
 */
@DesktopWebPreviews
@Composable
internal fun FlowStep04DesktopWebReviewPreview() {
  AppPreviewSurface {
    AdaptiveFlowStageCard(
      stepLabel = "Step 4 · Desktop / Web",
      headline = "Full Workspace Review",
      detail = "User verifies the application record and interview timeline on a 1440x900 desktop viewport.",
    )
  }
}

@Composable
private fun AdaptiveFlowStageCard(
  stepLabel: String,
  headline: String,
  detail: String,
  modifier: Modifier = Modifier,
) {
  val sizeClass = LocalWindowSizeClass.current
  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(MaterialTheme.spacing.large),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text(
      text = "$stepLabel (${sizeClass.widthSizeClass})",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = headline,
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
      text = detail,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
