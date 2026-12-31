package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.designsystem.BrandPalette
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationItemUiModel
import kotlinx.collections.immutable.ImmutableList

/**
 * Summary dropdown popup content for the Job Applications list screen.
 *
 * Displays total counts broken down by Interviewing, Draft, Ranked, Applied, Rejected, and Pulled.
 *
 * @param applications Immutable application items included in the summary counts.
 * @param onDismiss Callback invoked when the summary menu is dismissed.
 */
@Composable
public fun JobApplicationsSummaryMenu(
  applications: ImmutableList<JobApplicationItemUiModel>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interviewingCount = applications.count {
    it.status == TrackerStatus.Known.INTERVIEW ||
      it.status == TrackerStatus.Known.OFFER_EXPECTED ||
      it.status == TrackerStatus.Known.HIRED
  }
  val draftCount = applications.count {
    it.status == TrackerStatus.Known.DRAFTING ||
      it.status == TrackerStatus.Known.DRAFTED
  }
  val rankedCount = applications.count {
    it.status == TrackerStatus.Known.RANKED ||
      it.status == TrackerStatus.Known.LEAD
  }
  val appliedCount = applications.count {
    it.status == TrackerStatus.Known.SUBMITTED
  }
  val rejectedCount = applications.count {
    it.status == TrackerStatus.Known.REJECTED ||
      it.status == TrackerStatus.Known.NO_RESPONSE ||
      it.status == TrackerStatus.Known.APPLICATION_WITHDRAWN ||
      it.status == TrackerStatus.Known.OFFER_DECLINED
  }
  val pulledCount = applications.count {
    it.status == TrackerStatus.Known.PULLED
  }

  Column(
    modifier = modifier.padding(MaterialTheme.spacing.medium),
  ) {
    Text(
      text = "Applications Summary",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = "${applications.size} total tracked applications",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.spacing.subMedium))
    HorizontalDivider(color = DividerDefaults.color.copy(alpha = 0.5f))
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.subMedium))

    SummaryRow(
      label = "Interviewing",
      count = interviewingCount,
      dotColor = BrandPalette.GreenInterviewing,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
    SummaryRow(
      label = "Draft / Saved",
      count = draftCount,
      dotColor = BrandPalette.AmberDraft,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
    SummaryRow(
      label = "Ranked",
      count = rankedCount,
      dotColor = MaterialTheme.colorScheme.secondary,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
    SummaryRow(
      label = "Applied / Submitted",
      count = appliedCount,
      dotColor = BrandPalette.BlueApplied,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
    SummaryRow(
      label = "Rejected / Archived",
      count = rejectedCount,
      dotColor = BrandPalette.RedRejected,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
    SummaryRow(
      label = "Pulled",
      count = pulledCount,
      dotColor = BrandPalette.PurplePulled,
    )
  }
}

@Composable
private fun SummaryRow(
  label: String,
  count: Int,
  dotColor: Color,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Surface(
        modifier = Modifier.size(MaterialTheme.spacing.small),
        shape = CircleShape,
        color = dotColor,
      ) {}
      Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
      )
    }
    Surface(
      shape = MaterialTheme.shapes.medium,
      color = dotColor.copy(alpha = 0.12f),
    ) {
      Text(
        text = "$count",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = dotColor,
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.micro),
      )
    }
  }
}
