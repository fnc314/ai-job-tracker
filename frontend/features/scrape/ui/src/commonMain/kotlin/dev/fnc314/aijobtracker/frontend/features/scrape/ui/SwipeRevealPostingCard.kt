@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.iconSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.widgets.FitBadge
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Swipe-to-reveal posting card exposing Apply, Investigate, Rank, and Ignore triage actions. */
@Composable
internal fun SwipeRevealPostingCard(
  posting: ScrapedPostingCard,
  onAction: (PostingAction) -> Unit,
  onInvestigate: () -> Unit,
  onApply: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Column(
      modifier = Modifier
        .matchParentSize()
        .clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      Text(posting.role, style = MaterialTheme.typography.titleLarge, maxLines = 2)
      Text(
        posting.employer,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      PostingActionsFlowRow(
        modifier = Modifier.fillMaxWidth(),
        onApply = onApply,
        onInvestigate = onInvestigate,
        onRank = { onAction(PostingAction.Rank) },
        onIgnore = { onAction(PostingAction.Ignore) },
      )
    }

    Card(
      onClick = onInvestigate,
      modifier = Modifier
        .fillMaxWidth()
        .offset { IntOffset(offset.value.roundToInt(), 0) }
        .pointerInput(widthPx) {
          detectHorizontalDragGestures(
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              scope.launch {
                offset.snapTo((offset.value + dragAmount).coerceIn(-widthPx, widthPx))
              }
            },
            onDragEnd = {
              val revealTarget = if (kotlin.math.abs(offset.value) > widthPx * 0.3f) {
                kotlin.math.sign(offset.value) * widthPx
              } else {
                0f
              }
              scope.launch { offset.animateTo(revealTarget, tween(durationMillis = 180)) }
            },
          )
        },
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        Text(posting.role, style = MaterialTheme.typography.titleLarge, maxLines = 2)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro),
        ) {
          Text(posting.employer, style = MaterialTheme.typography.titleSmall)
          if (posting.isNew) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
              Text(
                "NEW",
                modifier = Modifier.padding(
                  horizontal = MaterialTheme.spacing.extraSmall,
                  vertical = MaterialTheme.spacing.micro,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
        Text(posting.location, style = MaterialTheme.typography.bodySmall)
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          FitBadge(posting.fitScore)
          Text(
            posting.source,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun androidx.compose.foundation.layout.FlowRowScope.PostingActionButton(
  icon: ImageVector,
  label: String,
  tier: dev.fnc314.aijobtracker.frontend.core.widgets.FitTier,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  val colors = when (tier) {
    dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Primary -> {
      ButtonDefaults.buttonColors(
        containerColor = colorScheme.primary,
        contentColor = colorScheme.onPrimary,
      )
    }

    dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Secondary -> {
      ButtonDefaults.buttonColors(
        containerColor = colorScheme.secondaryContainer,
        contentColor = colorScheme.onSecondaryContainer,
      )
    }

    dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Tertiary -> {
      ButtonDefaults.buttonColors(
        containerColor = colorScheme.tertiaryContainer,
        contentColor = colorScheme.onTertiaryContainer,
      )
    }

    dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Error -> {
      ButtonDefaults.buttonColors(
        containerColor = colorScheme.errorContainer,
        contentColor = colorScheme.onErrorContainer,
      )
    }
  }
  Button(
    onClick = onClick,
    modifier = modifier.widthIn(min = MaterialTheme.componentSizes.actionTargetSize)
      .minimumInteractiveComponentSize(),
    colors = colors,
    contentPadding = PaddingValues(
      horizontal = MaterialTheme.spacing.small,
      vertical = MaterialTheme.spacing.extraSmall,
    ),
  ) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(MaterialTheme.iconSizes.small))
    Spacer(modifier = Modifier.width(MaterialTheme.spacing.extraSmall))
    Text(label, maxLines = 1)
  }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PostingActionsFlowRow(
  onApply: () -> Unit,
  onInvestigate: () -> Unit,
  onRank: () -> Unit,
  modifier: Modifier = Modifier,
  onIgnore: () -> Unit,
) {
  BoxWithConstraints(modifier = modifier) {
    val buttonWidth = MaterialTheme.componentSizes.scrapeActionButtonWidth
    val gap = MaterialTheme.spacing.small
    val itemsPerRow = when {
      maxWidth >= buttonWidth * 4 + gap * 3 -> 4
      maxWidth >= buttonWidth * 3 + gap * 2 -> 3
      maxWidth >= buttonWidth * 2 + gap -> 2
      else -> 1
    }
    val width = if (itemsPerRow == 1) {
      maxWidth
    } else {
      buttonWidth
    }
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      maxItemsInEachRow = itemsPerRow,
      horizontalArrangement = Arrangement.Center,
      verticalArrangement = Arrangement.spacedBy(gap),
    ) {
      PostingActionButton(
        Icons.Filled.Check,
        "Apply",
        dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Primary,
        Modifier.width(width),
        onApply,
      )
      PostingActionButton(
        Icons.Filled.Search,
        "Investigate",
        dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Secondary,
        Modifier.width(width),
        onInvestigate,
      )
      PostingActionButton(
        Icons.Filled.Star,
        "Rank",
        dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Tertiary,
        Modifier.width(width),
        onRank,
      )
      PostingActionButton(
        Icons.Filled.Close,
        "Ignore",
        dev.fnc314.aijobtracker.frontend.core.widgets.FitTier.Error,
        Modifier.width(width),
        onIgnore,
      )
    }
  }
}

/**
 * Previews the responsive swipe action surface using the same button flow as posting cards.
 *
 * @param modifier Layout modifier applied to the preview content.
 */
@Composable
public fun ScrapeSwipeActionPreviewContent(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text("Senior Android Engineer", style = MaterialTheme.typography.titleLarge)
    Text("Duolingo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Normal)
    PostingActionsFlowRow(
      modifier = Modifier.fillMaxWidth(),
      onApply = {},
      onInvestigate = {},
      onRank = {},
      onIgnore = {},
    )
  }
}
