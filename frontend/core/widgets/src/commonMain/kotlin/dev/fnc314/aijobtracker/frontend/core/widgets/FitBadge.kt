package dev.fnc314.aijobtracker.frontend.core.widgets

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing


/**
 * Material 3 pill badge displaying a numerical candidate-to-role fit rating score (0 to 100).
 *
 * Automatically applies the semantic color pair associated with [FitTier.fromScore]:
 * - Scores 85–100 use the primary surface and content colors.
 * - Scores 70–84 use the secondary container and content colors.
 * - Scores 55–69 use the tertiary container and content colors.
 * - Scores 0–54 use the error container and content colors.
 *
 * @param score Calculated fit rating (0..100).
 * @param modifier Layout modifier applied to the outer badge [Surface].
 * @param textAlign Text alignment within the badge container. Defaults to [TextAlign.Start].
 * @param maxLines Maximum text lines. Defaults to `1`.
 */
@Composable
public fun FitBadge(
    score: Int,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = 1,
): Unit {
    val (containerColor, contentColor) = when (FitTier.fromScore(score)) {
        FitTier.Primary -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        FitTier.Secondary -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        FitTier.Tertiary -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        FitTier.Error -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
          .border(
            width = MaterialTheme.spacing.hairline,
            color = contentColor,
            shape = MaterialTheme.shapes.extraSmall
          ),
    ) {
        Text(
            text = "Fit $score",
            style = MaterialTheme.typography.labelMedium,
            textAlign = textAlign,
            maxLines = maxLines,
            modifier = Modifier.padding(
                horizontal = MaterialTheme.componentSizes.badgePaddingHorizontal,
                vertical = MaterialTheme.componentSizes.badgePaddingVertical,
            ),
        )
    }
}

/**
 * Displays borderless, color-coded fit text for compact summaries.
 *
 * @param tier Semantic fit category used to select the text color.
 * @param text Text to render beside other inline summary values.
 * @param modifier Layout modifier applied to the text.
 */
@Composable
public fun FitBadgeText(
    tier: FitTier,
    text: String,
    modifier: Modifier = Modifier,
): Unit {
    val color = when (tier) {
        FitTier.Primary -> MaterialTheme.colorScheme.primary
        FitTier.Secondary -> MaterialTheme.colorScheme.secondary
        FitTier.Tertiary -> MaterialTheme.colorScheme.tertiary
        FitTier.Error -> MaterialTheme.colorScheme.error
    }
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier,
    )
}

/**
 * Displays a score followed by its semantic tier color without a surrounding badge.
 *
 * @param score Candidate-to-role fit score.
 * @param text Text label to display with the score.
 * @param modifier Layout modifier applied to the text.
 */
@Composable
public fun FitBadgeText(
    score: Int,
    text: String,
    modifier: Modifier = Modifier,
): Unit = FitBadgeText(
    tier = FitTier.fromScore(score),
    text = text,
    modifier = modifier,
)
