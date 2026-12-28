package dev.fnc314.aijobtracker.frontend.apps.android.navgraph

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.fnc314.aijobtracker.frontend.core.designsystem.JobTrackerTheme
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.widgets.FitBadge
import dev.fnc314.aijobtracker.frontend.core.widgets.FitBadgeText
import dev.fnc314.aijobtracker.frontend.core.widgets.FitTier

@Preview(name = "Fit badge prominence · light", showBackground = true)
@Composable
private fun FitBadgeProminencePreview() {
  JobTrackerTheme(darkTheme = false) { FitBadgeSamples() }
}

@Preview(name = "Fit badge prominence · dark", showBackground = true)
@Composable
private fun FitBadgeProminenceDarkPreview() {
  JobTrackerTheme(darkTheme = true) { FitBadgeSamples() }
}

@Composable
private fun FitBadgeSamples() {
  Column(
    modifier = Modifier.padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text("Fit score tiers", style = MaterialTheme.typography.titleMedium)
    listOf(91, 76, 61, 48).forEach { score ->
      Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        FitBadge(score)
        FitBadgeText(FitTier.fromScore(score), "$score match")
      }
    }
  }
}
