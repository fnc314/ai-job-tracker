package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.designsystem.iconSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.FilterJobApplicationsUseCase.ApplicationAge
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_active_cd
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_all_statuses
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_all_time
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_cd
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_clear_all
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_label_age
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_label_all
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_label_status
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_label_status_age
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_section_age
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_section_status
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_filter_tooltip
import org.jetbrains.compose.resources.stringResource

/** Toolbar dropdown menu for filtering job applications by status and recency age. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterMenu(
  selectedStatus: TrackerStatus,
  selectedAge: ApplicationAge,
  onFilterChange: (TrackerStatus, ApplicationAge) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  val filterLabel: String = when {
    selectedStatus != TrackerStatus.NONE && selectedAge != ApplicationAge.NONE -> {
      stringResource(
        Res.string.list_filter_label_status_age,
        selectedStatus.localizedDisplayName(),
        selectedAge.displayName,
      )
    }

    selectedStatus != TrackerStatus.NONE -> {
      stringResource(Res.string.list_filter_label_status, selectedStatus.localizedDisplayName())
    }

    selectedAge != ApplicationAge.NONE -> {
      stringResource(Res.string.list_filter_label_age, selectedAge.displayName)
    }

    else -> {
      stringResource(Res.string.list_filter_label_all)
    }
  }
  val activeCd: String = stringResource(Res.string.list_filter_active_cd)
  val filterCd: String = stringResource(Res.string.list_filter_cd, filterLabel)

  Box(modifier = modifier) {
    TooltipBox(
      positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
        positioning = TooltipAnchorPosition.Above,
      ),
      tooltip = {
        PlainTooltip {
          Text(stringResource(Res.string.list_filter_tooltip))
        }
      },
      state = rememberTooltipState(),
    ) {
      FilledTonalButton(
        onClick = { expanded = true },
        modifier = Modifier.semantics {
          contentDescription = filterCd
        },
        contentPadding = PaddingValues(
          horizontal = MaterialTheme.spacing.subMedium,
          vertical = MaterialTheme.spacing.subSmall,
        ),
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.List,
          contentDescription = null,
          modifier = Modifier.size(MaterialTheme.iconSizes.medium),
        )
        Spacer(modifier = Modifier.width(MaterialTheme.spacing.extraSmall))
        Text(
          text = filterLabel,
          style = MaterialTheme.typography.labelMedium,
        )
        Spacer(modifier = Modifier.width(MaterialTheme.spacing.extraSmall))
        Icon(
          imageVector = Icons.Default.KeyboardArrowDown,
          contentDescription = null,
          modifier = Modifier.size(MaterialTheme.iconSizes.small),
        )
      }
    }

    // Layered Dropdown Menu
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      // Reset option
      if (selectedStatus != TrackerStatus.NONE || selectedAge != ApplicationAge.NONE) {
        DropdownMenuItem(
          text = {
            Text(
              text = stringResource(Res.string.list_filter_clear_all),
              color = MaterialTheme.colorScheme.primary,
            )
          },
          onClick = {
            onFilterChange(TrackerStatus.NONE, ApplicationAge.NONE)
            expanded = false
          },
        )
        HorizontalDivider()
      }

      // Status Section
      Text(
        text = stringResource(Res.string.list_filter_section_status),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
          horizontal = MaterialTheme.spacing.medium,
          vertical = MaterialTheme.spacing.extraSmall,
        ),
      )

      DropdownMenuItem(
        text = { Text(stringResource(Res.string.list_filter_all_statuses)) },
        trailingIcon = {
          if (selectedStatus == TrackerStatus.NONE) {
            Icon(
              imageVector = Icons.Default.Check,
              contentDescription = activeCd,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(MaterialTheme.iconSizes.medium),
            )
          }
        },
        onClick = {
          onFilterChange(TrackerStatus.NONE, selectedAge)
        },
      )

      val statuses = listOf(
        TrackerStatus.RANKED,
        TrackerStatus.DRAFTING,
        TrackerStatus.DRAFTED,
        TrackerStatus.SUBMITTED,
        TrackerStatus.INTERVIEW,
        TrackerStatus.OFFER_EXPECTED,
        TrackerStatus.HIRED,
        TrackerStatus.REJECTED,
        TrackerStatus.NO_RESPONSE,
        TrackerStatus.OFFER_DECLINED,
        TrackerStatus.APPLICATION_WITHDRAWN,
      )

      statuses.forEach { status ->
        val isSelected = selectedStatus == status
        DropdownMenuItem(
          text = { Text(status.localizedDisplayName()) },
          trailingIcon = {
            if (isSelected) {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = activeCd,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(MaterialTheme.iconSizes.medium),
              )
            }
          },
          onClick = {
            onFilterChange(status, selectedAge)
          },
        )
      }

      HorizontalDivider()

      // Age Section
      Text(
        text = stringResource(Res.string.list_filter_section_age),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
          horizontal = MaterialTheme.spacing.medium,
          vertical = MaterialTheme.spacing.extraSmall,
        ),
      )

      DropdownMenuItem(
        text = { Text(stringResource(Res.string.list_filter_all_time)) },
        trailingIcon = {
          if (selectedAge == ApplicationAge.NONE) {
            Icon(
              imageVector = Icons.Default.Check,
              contentDescription = activeCd,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(MaterialTheme.iconSizes.medium),
            )
          }
        },
        onClick = {
          onFilterChange(selectedStatus, ApplicationAge.NONE)
        },
      )

      ApplicationAge.entries.filter { it != ApplicationAge.NONE }.forEach { age ->
        val isSelected = selectedAge == age
        DropdownMenuItem(
          text = { Text(age.displayName) },
          trailingIcon = {
            if (isSelected) {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = activeCd,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(MaterialTheme.iconSizes.medium),
              )
            }
          },
          onClick = {
            onFilterChange(selectedStatus, age)
          },
        )
      }
    }
  }
}
