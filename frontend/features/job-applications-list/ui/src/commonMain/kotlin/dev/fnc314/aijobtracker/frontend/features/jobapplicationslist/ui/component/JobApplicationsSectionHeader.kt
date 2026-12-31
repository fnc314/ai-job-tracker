package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import dev.fnc314.aijobtracker.frontend.core.designsystem.iconSize
import dev.fnc314.aijobtracker.frontend.core.designsystem.iconSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_section_applied
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_section_collapse_section
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_section_drafting
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_section_expand_section
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_section_interviewing
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_section_pulled
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_section_ranked
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_section_rejected
import org.jetbrains.compose.resources.stringResource

private object ApplicationSectionOrder {
  /** Section order for active interviewing applications. */
  internal const val INTERVIEWING: Int = 1

  /** Section order for drafting and in-progress applications. */
  internal const val DRAFTING: Int = 2

  /** Section order for ranked/lead applications without drafted assets. */
  internal const val RANKED: Int = 3

  /** Section order for submitted applications awaiting feedback. */
  internal const val APPLIED: Int = 4

  /** Section order for rejected applications. */
  internal const val REJECTED: Int = 5

  /** Section order for withdrawn or pulled applications. */
  internal const val PULLED: Int = 6
}

/**
 * Resolves the localized display title for a section order (1..5).
 */
@Composable
public fun resolveSectionTitle(sectionOrder: Int): String = when (sectionOrder) {
  ApplicationSectionOrder.INTERVIEWING -> stringResource(Res.string.list_section_interviewing)
  ApplicationSectionOrder.DRAFTING -> stringResource(Res.string.list_section_drafting)
  ApplicationSectionOrder.APPLIED -> stringResource(Res.string.list_section_applied)
  ApplicationSectionOrder.REJECTED -> stringResource(Res.string.list_section_rejected)
  ApplicationSectionOrder.PULLED -> stringResource(Res.string.list_section_pulled)
  ApplicationSectionOrder.RANKED -> stringResource(Res.string.list_section_ranked)
  else -> stringResource(Res.string.list_section_applied)
}

/**
 * Resolves the category icon for a section order.
 */
public fun resolveSectionIcon(sectionOrder: Int): ImageVector = when (sectionOrder) {
  ApplicationSectionOrder.INTERVIEWING -> Icons.Default.Star
  ApplicationSectionOrder.DRAFTING -> Icons.Default.Edit
  ApplicationSectionOrder.APPLIED -> Icons.Default.CheckCircle
  ApplicationSectionOrder.REJECTED -> Icons.Default.Cancel
  ApplicationSectionOrder.PULLED -> Icons.Default.Bookmark
  ApplicationSectionOrder.RANKED -> Icons.Default.Star
  else -> Icons.Default.Bookmark
}

/**
 * Section header composable for the Job Applications list.
 *
 * When rendered in a `LazyColumn.stickyHeader`, sticks beneath the `CenterAlignedTopAppBar`
 * and provides a clickable jump action to quickly scroll to any other active section.
 *
 * @param sectionOrder Section index (1=Interviewing, 2=In Draft, 3=Ranked, 4=Applied, 5=Rejected, 6=Pulled).
 * @param count Number of application items contained in this section.
 * @param isExpanded Whether this section's application list is currently expanded.
 * @param onToggleExpand Callback invoked to expand or collapse this section.
 * @param modifier Composable layout modifier.
 */
@Composable
public fun JobApplicationsSectionHeader(
  sectionOrder: Int,
  count: Int,
  modifier: Modifier = Modifier,
  isExpanded: Boolean = true,
  onToggleExpand: (() -> Unit),
) {
  val title = resolveSectionTitle(sectionOrder)
  val icon = resolveSectionIcon(sectionOrder)
  val chevronRotation by animateFloatAsState(
    targetValue = if (isExpanded) {
      90f
    } else {
      0f
    },
  )

  val containerColor = when (sectionOrder) {
    ApplicationSectionOrder.INTERVIEWING -> MaterialTheme.colorScheme.primaryContainer
    ApplicationSectionOrder.DRAFTING -> MaterialTheme.colorScheme.tertiaryContainer
    ApplicationSectionOrder.APPLIED -> MaterialTheme.colorScheme.surfaceContainerHigh
    ApplicationSectionOrder.REJECTED -> MaterialTheme.colorScheme.surfaceContainerLow
    ApplicationSectionOrder.PULLED -> MaterialTheme.colorScheme.surfaceContainerLowest
    ApplicationSectionOrder.RANKED -> MaterialTheme.colorScheme.secondaryContainer
    else -> MaterialTheme.colorScheme.surfaceContainer
  }

  val contentColor = when (sectionOrder) {
    ApplicationSectionOrder.INTERVIEWING -> MaterialTheme.colorScheme.onPrimaryContainer
    ApplicationSectionOrder.DRAFTING -> MaterialTheme.colorScheme.onTertiaryContainer
    ApplicationSectionOrder.APPLIED -> MaterialTheme.colorScheme.onSurface
    ApplicationSectionOrder.REJECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    ApplicationSectionOrder.PULLED -> MaterialTheme.colorScheme.outline
    ApplicationSectionOrder.RANKED -> MaterialTheme.colorScheme.onSecondaryContainer
    else -> MaterialTheme.colorScheme.onSurface
  }

  Surface(
    color = containerColor,
    contentColor = contentColor,
    tonalElevation = if (sectionOrder == ApplicationSectionOrder.INTERVIEWING) {
      MaterialTheme.spacing.extraSmall
    } else {
      MaterialTheme.spacing.micro
    },
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = MaterialTheme.spacing.extraSmall),
    shape = MaterialTheme.shapes.small,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clickable(
          role = Role.Button,
          onClick = onToggleExpand,
        )
        .padding(
          horizontal = MaterialTheme.spacing.medium,
          vertical = MaterialTheme.spacing.small,
        ),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier
          .clip(MaterialTheme.shapes.small)
          .padding(
            vertical = MaterialTheme.spacing.micro,
            horizontal = MaterialTheme.spacing.micro,
          ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = if (isExpanded) {
            Res.string.list_section_collapse_section
          } else {
            Res.string.list_section_expand_section
          }.let { stringResource(it) },
          modifier = Modifier
            .size(MaterialTheme.iconSize.standard)
            .rotate(degrees = chevronRotation),
          tint = contentColor,
        )
        Icon(
          imageVector = icon,
          contentDescription = null,
          modifier = Modifier.size(
            size = MaterialTheme.iconSizes.standard,
          ),
          tint = contentColor,
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = contentColor,
        )
        Surface(
          shape = CircleShape,
          color = contentColor.copy(alpha = 0.15f),
          modifier = Modifier.padding(
            start = MaterialTheme.spacing.extraSmall,
          ),
        ) {
          Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            modifier = Modifier.padding(
              horizontal = MaterialTheme.spacing.small,
              vertical = MaterialTheme.spacing.micro,
            ),
          )
        }
      }
    }
  }
}
