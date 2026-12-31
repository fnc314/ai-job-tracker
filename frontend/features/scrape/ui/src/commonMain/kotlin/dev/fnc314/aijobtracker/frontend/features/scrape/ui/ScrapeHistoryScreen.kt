@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalTopBarActionsSlot
import dev.fnc314.aijobtracker.frontend.core.widgets.ErrorBannerWidget
import dev.fnc314.aijobtracker.frontend.core.widgets.FitBadgeText
import dev.fnc314.aijobtracker.frontend.core.widgets.LoadingWidget
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeDateSortOrder
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary

private const val ISO_HOUR_LENGTH = 2
private const val ISO_MINUTE_START_INDEX = 3
private const val ISO_MINUTE_LENGTH = 2
private const val HOURS_PER_CYCLE = 12
private const val FIRST_MONTH_INDEX = 0

/** Screen listing historical scrape sessions with date sorting, selection, and animated archive deletion. */
@Composable
public fun ScrapeHistoryScreen(
  viewModel: ScrapeHistoryViewModel,
  modifier: Modifier = Modifier,
  onSelectSession: (String) -> Unit = {},
) {
  val state by viewModel.uiState.collectAsState()
  val actionSlot = LocalTopBarActionsSlot.current
  var sortOrder by remember { mutableStateOf(ScrapeDateSortOrder.NEWEST_FIRST) }
  var sessionPendingDelete by remember { mutableStateOf<ScrapeSessionSummary?>(null) }
  var removingSessionId by remember { mutableStateOf<String?>(null) }

  SideEffect {
    actionSlot.render.value = {
      IconButton(
        modifier = Modifier.minimumInteractiveComponentSize(),
        onClick = {
          sortOrder = if (sortOrder == ScrapeDateSortOrder.NEWEST_FIRST) {
            ScrapeDateSortOrder.OLDEST_FIRST
          } else {
            ScrapeDateSortOrder.NEWEST_FIRST
          }
        },
      ) {
        Text(
          if (sortOrder == ScrapeDateSortOrder.NEWEST_FIRST) {
            "Date ↓"
          } else {
            "Date ↑"
          },
        )
      }
    }
  }

  PullToRefreshBox(
    isRefreshing = (state as? ScrapeHistoryUiState.Content)?.isRefreshing == true,
    onRefresh = { viewModel.onIntent(ScrapeHistoryUiIntent.Refresh) },
    modifier = modifier.fillMaxSize(),
  ) {
    when (val current = state) {
      ScrapeHistoryUiState.Loading -> {
        LoadingWidget(modifier = Modifier.fillMaxSize(), message = "Loading scrape history…")
      }

      is ScrapeHistoryUiState.Error -> {
        ErrorBannerWidget(
          message = current.message,
          onRetry = { viewModel.onIntent(ScrapeHistoryUiIntent.Refresh) },
          modifier = Modifier.padding(MaterialTheme.spacing.medium),
        )
      }

      is ScrapeHistoryUiState.Content -> {
        val sessions = current.sessions.sortedBy { it.createdAtIso.substringBefore('T') }.let { ordered ->
          if (sortOrder == ScrapeDateSortOrder.NEWEST_FIRST) {
            ordered.reversed()
          } else {
            ordered
          }
        }
        if (sessions.isEmpty()) {
          Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Text("No saved scrape sessions yet.", modifier = Modifier.padding(MaterialTheme.spacing.medium))
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            items(sessions, key = { it.sessionId }) { session ->
              CrtDismissibleHistoryCard(
                session = session,
                isRemoving = session.sessionId == removingSessionId,
                onClick = { onSelectSession(session.sessionId) },
                onDelete = { sessionPendingDelete = session },
                onAnimationFinished = {
                  viewModel.onIntent(ScrapeHistoryUiIntent.Archive(session.sessionId))
                },
                modifier = Modifier.animateItem(),
              )
            }
          }
        }
      }
    }

    sessionPendingDelete?.let { session ->
      DeleteScrapeConfirmDialog(
        session = session,
        onDismiss = { sessionPendingDelete = null },
        onConfirm = {
          sessionPendingDelete = null
          removingSessionId = session.sessionId
        },
      )
    }
  }
}

@Composable
private fun CrtDismissibleHistoryCard(
  session: ScrapeSessionSummary,
  isRemoving: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit,
  onAnimationFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
    var scaleY by remember(session.sessionId) { mutableFloatStateOf(1f) }
    var translationX by remember(session.sessionId) { mutableFloatStateOf(0f) }
    var alpha by remember(session.sessionId) { mutableFloatStateOf(1f) }

    LaunchedEffect(isRemoving, session.sessionId) {
      if (isRemoving) {
        Animatable(scaleY).animateTo(0.06f, tween(durationMillis = 180)) { scaleY = value }
        Animatable(translationX).animateTo(widthPx, tween(durationMillis = 200)) { translationX = value }
        Animatable(alpha).animateTo(0f, tween(durationMillis = 200)) { alpha = value }
        onAnimationFinished()
      }
    }

    Card(
      onClick = onClick,
      modifier = Modifier
        .fillMaxWidth()
        .graphicsLayer {
          this.scaleY = scaleY
          this.translationX = translationX
          this.alpha = alpha
          transformOrigin = TransformOrigin.Center
        },
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            formatSessionTimestamp(session.createdAtIso),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
          )
          Text(
            if (session.isImported) {
              "Imported"
            } else {
              "Viewing"
            },
            style = MaterialTheme.typography.bodySmall,
          )
          IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete scrape session")
          }
        }
        Text("${session.portalCount} portals", style = MaterialTheme.typography.bodyMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro),
        ) {
          Text("${session.discoveredCount} discovered", style = MaterialTheme.typography.bodySmall)
          FitBadgeText(
            tier = dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Primary,
            text = "· ${session.highFitCount} High",
          )
          Text("|", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          FitBadgeText(
            tier = dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Tertiary,
            text = "${session.mediumFitCount} Medium",
          )
          Text("|", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          FitBadgeText(
            tier = dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Error,
            text = "${session.lowFitCount} Low",
          )
        }
      }
    }
  }
}

@Composable
private fun DeleteScrapeConfirmDialog(
  session: ScrapeSessionSummary,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Delete scrape session?") },
    text = {
      Text(
        "The ${formatSessionTimestamp(session.createdAtIso)} run will be removed from your active history.",
      )
    },
    confirmButton = { TextButton(onClick = onConfirm) { Text("Delete") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/**
 * Displays the history deletion confirmation state for Compose preview review.
 *
 * @param modifier Layout modifier applied to the preview container.
 */
@Composable
public fun ScrapeHistoryDeleteDialogPreviewContent(modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxSize()) {
    DeleteScrapeConfirmDialog(
      session = ScrapeSessionSummary("preview-delete", "2026-12-02T14:15:00Z", false, 8, 248, 12, 44, 192),
      onDismiss = {},
      onConfirm = {},
    )
  }
}

private fun formatSessionTimestamp(createdAtIso: String): String {
  val (year, month, day) = createdAtIso.substringBefore('T').split('-')
  val monthName = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    .getOrElse(month.toIntOrNull()?.minus(1) ?: FIRST_MONTH_INDEX) { "Jan" }
  val isoTime = createdAtIso.substringAfter('T', "00:00")
  val hour = isoTime.take(ISO_HOUR_LENGTH).toIntOrNull() ?: FIRST_MONTH_INDEX
  val minute = isoTime.drop(ISO_MINUTE_START_INDEX).take(ISO_MINUTE_LENGTH)
  val displayHour = when (hour % HOURS_PER_CYCLE) {
    FIRST_MONTH_INDEX -> HOURS_PER_CYCLE
    else -> hour % HOURS_PER_CYCLE
  }
  val period = if (hour < HOURS_PER_CYCLE) {
    "AM"
  } else {
    "PM"
  }
  val time = "$displayHour:$minute $period"
  return "$monthName ${day.toIntOrNull() ?: day}, $year · $time"
}

/**
 * Deterministic scrape-history content used by Android Compose previews.
 *
 * @param modifier Layout modifier applied to the preview content.
 */
@Composable
public fun ScrapeHistoryPreviewContent(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxSize().padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    listOf(
      ScrapeSessionSummary("preview-1", "2026-12-02T14:15:00Z", false, 8, 248, 12, 44, 192),
      ScrapeSessionSummary("preview-2", "2026-11-28T09:30:00Z", true, 5, 93, 7, 29, 57),
    ).forEach { session ->
      HistoryPreviewCard(session)
    }
  }
}

@Composable
private fun HistoryPreviewCard(session: ScrapeSessionSummary) {
  Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatSessionTimestamp(session.createdAtIso), style = MaterialTheme.typography.titleSmall)
        Text(
          if (session.isImported) {
            "Imported"
          } else {
            "Viewing"
          },
          style = MaterialTheme.typography.bodySmall,
        )
      }
      Text("${session.portalCount} portals", style = MaterialTheme.typography.bodyMedium)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
        Text("${session.discoveredCount} discovered")
        FitBadgeText(dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Primary, "· ${session.highFitCount} High")
        FitBadgeText(
          dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Tertiary,
          "| ${session.mediumFitCount} Medium",
        )
        FitBadgeText(dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Error, "| ${session.lowFitCount} Low")
      }
    }
  }
}
