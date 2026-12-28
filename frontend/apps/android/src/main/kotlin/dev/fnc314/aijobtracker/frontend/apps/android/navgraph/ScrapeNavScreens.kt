package dev.fnc314.aijobtracker.frontend.apps.android.navgraph

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.github.skydoves.navgraph.annotations.NavDestination
import com.github.skydoves.navgraph.annotations.NavEdge
import com.github.skydoves.navgraph.annotations.NavPreview
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeFeedPreviewContent
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryPreviewContent
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultPreviewContent

/** Navigation graph representation of the scrape feed destination. */
@NavEdge(to = ScrapeHistoryKey::class, label = "History")
@NavEdge(to = ScrapeResultKey::class, label = "Investigate role")
@NavDestination(route = ScrapeKey::class)
@Composable
public fun ScrapeNavScreen() {
  ScrapeFeedPreviewContent()
}

/** Navigation preview for [ScrapeNavScreen]. */
@NavPreview(route = ScrapeKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun ScrapeNavPreview() {
  AppNavPreviewTheme { ScrapeNavScreen() }
}

/** Navigation graph representation of scrape session history. */
@NavDestination(route = ScrapeHistoryKey::class)
@Composable
public fun ScrapeHistoryNavScreen() {
  ScrapeHistoryPreviewContent()
}

/** Navigation preview for [ScrapeHistoryNavScreen]. */
@NavPreview(route = ScrapeHistoryKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun ScrapeHistoryNavPreview() {
  AppNavPreviewTheme { ScrapeHistoryNavScreen() }
}

/** Navigation graph representation of a scraped posting investigation. */
@NavDestination(route = ScrapeResultKey::class)
@Composable
public fun ScrapeResultNavScreen() {
  ScrapeResultPreviewContent()
}

/** Navigation preview for [ScrapeResultNavScreen]. */
@NavPreview(route = ScrapeResultKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun ScrapeResultNavPreview() {
  AppNavPreviewTheme { ScrapeResultNavScreen() }
}
