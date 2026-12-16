@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalTopBarActionsSlot
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalTopBarTitleSummarySlot
import dev.fnc314.aijobtracker.frontend.core.widgets.ErrorBannerWidget
import dev.fnc314.aijobtracker.frontend.core.widgets.ExpressiveWaveformIndicator
import dev.fnc314.aijobtracker.frontend.core.widgets.FitBadge
import dev.fnc314.aijobtracker.frontend.core.widgets.LoadingWidget
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features_scrape_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_scrape_ui.generated.resources.scrape_dismiss_error
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Screen displaying scraped job postings, fit filters, launch controls, and swipe triage actions. */
@Composable
internal fun ScrapeScreen(
  onOpenHistory: () -> Unit,
  onInvestigate: (String) -> Unit,
  onApply: (ScrapedPostingCard) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: ScrapeViewModel = koinViewModel(),
) {
  val state by viewModel.uiState.collectAsState()
  val actionSlot = LocalTopBarActionsSlot.current
  val summarySlot = LocalTopBarTitleSummarySlot.current
  var showLaunchSheet by remember { mutableStateOf(false) }
  var minimumFitScore by remember { mutableStateOf<Int?>(null) }

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    if (viewModel.uiState.value is ScrapeUiState.Error) {
      viewModel.onIntent(ScrapeUiIntent.Refresh)
    }
  }

  SideEffect {
    actionSlot.render.value = {
      IconButton(onClick = onOpenHistory) {
        Icon(Icons.Filled.History, contentDescription = "Scrape history")
      }
    }
    val session = (state as? ScrapeUiState.Content)?.sessions?.firstOrNull()
    summarySlot.summary.value = session?.let {
      { onDismiss -> ScrapeSessionSummaryMenu(it, onDismiss) }
    }
  }

  PullToRefreshBox(
    isRefreshing = (state as? ScrapeUiState.Content)?.isRefreshing == true,
    onRefresh = { viewModel.onIntent(ScrapeUiIntent.Refresh) },
    modifier = modifier.fillMaxSize(),
  ) {
    when (val current = state) {
      ScrapeUiState.Loading -> {
        LoadingWidget(modifier = Modifier.fillMaxSize(), message = "Loading scraped roles…")
      }

      is ScrapeUiState.Error -> {
        ErrorBannerWidget(
          message = current.message,
          onRetry = { viewModel.onIntent(ScrapeUiIntent.Refresh) },
          modifier = Modifier.padding(MaterialTheme.spacing.medium),
        )
      }

      is ScrapeUiState.Content -> {
        val postings = current.postings.filter { posting ->
          posting.status !=
            dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus.Ignored &&
            when (minimumFitScore) {
              null -> true
              85 -> posting.fitScore >= 85
              70 -> posting.fitScore in 70..84
              55 -> posting.fitScore in 55..69
              else -> posting.fitScore < 55
            }
        }
        val contentModifier = if (postings.isEmpty()) {
          Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        } else {
          Modifier.fillMaxSize()
        }
        Column(modifier = contentModifier) {
          if (current.isScraping) {
            ExpressiveWaveformIndicator(
              modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium),
              message = current.scrapingProgressMessage ?: "Scraping job portals…",
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "${current.sessions.firstOrNull()?.discoveredCount ?: 0} roles discovered",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                "Cached results · ${current.sessions.firstOrNull()?.portalCount ?: 0} portals",
                style = MaterialTheme.typography.bodySmall,
              )
            }
            Button(onClick = { showLaunchSheet = true }, enabled = !current.isScraping) {
              Text("+ New Scrape")
            }
          }
          FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
          ) {
            listOf(null to "All", 85 to "High", 70 to "Good", 55 to "Fair", 0 to "Low").forEach { (score, label) ->
              FilterChip(
                selected = minimumFitScore == score,
                onClick = { minimumFitScore = score },
                label = { Text(label) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              )
            }
          }
          current.errorMessage?.let { message ->
            ErrorBannerWidget(
              message = message,
              onRetry = { viewModel.onIntent(ScrapeUiIntent.Refresh) },
              secondaryAction = stringResource(Res.string.scrape_dismiss_error) to {
                viewModel.onIntent(ScrapeUiIntent.DismissError)
              },
              modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
            )
          }
          if (postings.isEmpty()) {
            Text("No postings match this filter.", modifier = Modifier.padding(MaterialTheme.spacing.medium))
          } else {
            LazyColumn(
              modifier = Modifier.weight(1f),
              contentPadding = androidx.compose.foundation.layout.PaddingValues(MaterialTheme.spacing.medium),
              verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
              items(postings, key = { it.postingId }) { posting ->
                SwipeRevealPostingCard(
                  posting = posting,
                  onAction = { action ->
                    viewModel.onIntent(
                      ScrapeUiIntent.ApplyPostingAction(posting.postingId, action),
                    )
                  },
                  onInvestigate = { onInvestigate(posting.postingId) },
                  onApply = {
                    viewModel.onIntent(ScrapeUiIntent.ApplyPostingAction(posting.postingId, PostingAction.Apply))
                    onApply(posting)
                  },
                )
              }
            }
          }
        }
        if (showLaunchSheet) {
          LaunchScrapeSheet(
            portalOptions = current.portalOptions.toImmutableList(),
            onDismiss = { showLaunchSheet = false },
            onLaunch = { keywords, portals, includeRemote ->
              viewModel.onIntent(ScrapeUiIntent.Launch(keywords, portals, includeRemote))
              showLaunchSheet = false
            },
          )
        }
      }
    }
  }
}

@Composable
private fun ScrapeSessionSummaryMenu(
  session: dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary,
  onDismiss: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
  ) {
    Text("Latest scrape", style = MaterialTheme.typography.titleSmall)
    Text(
      "${session.discoveredCount} discovered · ${session.portalCount} portals",
      style = MaterialTheme.typography.bodySmall,
    )
    Button(onClick = onDismiss) { Text("Close") }
  }
}

/**
 * Deterministic feed sample used by Android Compose previews.
 *
 * @param modifier Layout modifier applied to the preview content.
 */
@Composable
public fun ScrapeFeedPreviewContent(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxSize().padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text("248 roles discovered · 8 portals", style = MaterialTheme.typography.titleMedium)
    listOf(
      previewPosting("Senior Android Engineer", "Duolingo", "Pittsburgh, PA · Hybrid", 91, "Greenhouse"),
      previewPosting("Staff Mobile Platform Engineer", "Stripe", "Remote · United States", 76, "Lever"),
      previewPosting("Product Engineer, Mobile", "Duolingo", "New York, NY · Hybrid", 61, "Ashby"),
    ).forEach { posting ->
      SwipeRevealPostingCard(
        posting = posting,
        onAction = {},
        onInvestigate = {},
        onApply = {},
      )
    }
  }
}

/**
 * Displays the empty scrape feed state for Compose preview review.
 *
 * @param modifier Layout modifier applied to the empty-state content.
 */
@Composable
public fun ScrapeEmptyStatePreviewContent(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxSize().padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text("No saved scrape sessions yet.", style = MaterialTheme.typography.titleMedium)
    Text("Start a scrape to discover roles matching your target profile.", style = MaterialTheme.typography.bodyMedium)
  }
}

private fun previewPosting(
  role: String,
  employer: String,
  location: String,
  score: Int,
  source: String,
) = ScrapedPostingCard(
  postingId = role,
  role = role,
  employer = employer,
  location = location,
  fitScore = score,
  source = source,
  isNew = true,
  url = "https://jobs.example.com/preview",
  description = "Fixture posting preview.",
)
