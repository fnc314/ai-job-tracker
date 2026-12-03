package dev.fnc314.aijobtracker.frontend.app.android.navgraph

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.fnc314.aijobtracker.frontend.core.designsystem.JobTrackerTheme
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.LaunchScrapeSheetPreviewContent
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeEmptyStatePreviewContent
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeFeedPreviewContent
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryDeleteDialogPreviewContent
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryPreviewContent
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeSwipeActionPreviewContent
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultPreviewContent

@Preview(name = "Scrape feed · light", showBackground = true)
@Composable
private fun ScrapeFeedLightPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeFeedPreviewContent() }
}

@Preview(name = "Scrape feed · dark", showBackground = true)
@Composable
private fun ScrapeFeedDarkPreview() {
  JobTrackerTheme(darkTheme = true) { ScrapeFeedPreviewContent() }
}

@Preview(name = "Scrape feed · large text", showBackground = true, fontScale = 1.5f)
@Composable
private fun ScrapeFeedLargeFontPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeFeedPreviewContent() }
}

@Preview(name = "Scrape feed · extra large text", showBackground = true, fontScale = 2f)
@Composable
private fun ScrapeFeedExtraLargeFontPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeFeedPreviewContent() }
}

@Preview(name = "Swipe actions · 4×1", showBackground = true, widthDp = 568)
@Composable
private fun SwipeActionSurfaceFlowPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeSwipeActionPreviewContent() }
}

@Preview(name = "Swipe actions · 3+1", showBackground = true, widthDp = 432)
@Composable
private fun SwipeActionSurfaceThreePlusOnePreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeSwipeActionPreviewContent() }
}

@Preview(name = "Swipe actions · 2×2", showBackground = true, widthDp = 296)
@Composable
private fun SwipeActionSurfaceTwoByTwoPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeSwipeActionPreviewContent() }
}

@Preview(name = "Swipe actions · 1×4", showBackground = true, widthDp = 160)
@Composable
private fun SwipeActionSurfaceOneByFourPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeSwipeActionPreviewContent() }
}


@Preview(name = "Scrape history · light", showBackground = true)
@Composable
private fun ScrapeHistoryScreenPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeHistoryPreviewContent() }
}

@Preview(name = "Scrape history · dark", showBackground = true)
@Composable
private fun ScrapeHistoryScreenDarkPreview() {
  JobTrackerTheme(darkTheme = true) { ScrapeHistoryPreviewContent() }
}

@Preview(name = "History delete confirmation", showBackground = true)
@Composable
private fun ScrapeHistoryDeleteDialogPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeHistoryDeleteDialogPreviewContent() }
}

@Preview(name = "Launch scrape sheet", showBackground = true, widthDp = 400, heightDp = 900)
@Composable
private fun LaunchScrapeSheetPreview() {
  JobTrackerTheme(darkTheme = false) { LaunchScrapeSheetPreviewContent() }
}

@Preview(name = "Scrape empty state", showBackground = true)
@Composable
private fun ScrapeFeedEmptyPreview() {
  JobTrackerTheme(darkTheme = false) { ScrapeEmptyStatePreviewContent() }
}

@Preview(name = "Scrape feed and details · expanded", showBackground = true, widthDp = 1200, heightDp = 900)
@Composable
private fun ScrapeExpandedTwoPanePreview() {
  JobTrackerTheme(darkTheme = false) {
    Row(modifier = Modifier.fillMaxSize()) {
      ScrapeFeedPreviewContent(Modifier.weight(1f))
      ScrapeResultPreviewContent(Modifier.weight(1.25f))
    }
  }
}
