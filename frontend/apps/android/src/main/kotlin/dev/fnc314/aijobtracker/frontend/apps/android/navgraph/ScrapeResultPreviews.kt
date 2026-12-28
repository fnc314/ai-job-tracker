package dev.fnc314.aijobtracker.frontend.apps.android.navgraph

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.fnc314.aijobtracker.frontend.core.designsystem.JobTrackerTheme
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultPreviewContent

@Preview(name = "Posting investigation · light", showBackground = true)
@Composable
private fun ScrapeResultLightPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeResultPreviewContent() }
}

@Preview(name = "Posting investigation · dark", showBackground = true)
@Composable
private fun ScrapeResultDarkPreview() {
  JobTrackerTheme(darkTheme = true) { ScrapeResultPreviewContent() }
}
