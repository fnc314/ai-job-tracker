package dev.fnc314.aijobtracker.frontend.features.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import dev.fnc314.aijobtracker.frontend.core.data.model.DeviceRegistrationStatus
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.data.settings.UiMode
import dev.fnc314.aijobtracker.frontend.core.designsystem.SeedColors
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.iconSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.designsystem.toColor
import dev.fnc314.aijobtracker.frontend.core.designsystem.toColorOrNull
import dev.fnc314.aijobtracker.frontend.core.designsystem.toHexString
import dev.fnc314.aijobtracker.frontend.core.designsystem.toRgbaChannels
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalTopBarTitleSummarySlot
import dev.fnc314.aijobtracker.frontend.core.navigation.NavBackStackBehavior
import dev.fnc314.aijobtracker.frontend.core.widgets.LoadingWidget
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_about_build_id
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_about_platform
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_about_version
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_action_sign_out
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_interval_15m
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_interval_1h
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_interval_2h
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_interval_30m
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_interval_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_interval_minutes
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_subtitle
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_title
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_background_sync_toggle_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_cd_custom_seed_hex
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_cd_theme_color
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_in_app_text_viewer_disabled
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_in_app_text_viewer_enabled
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_in_app_text_viewer_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_in_app_text_viewer_subtitle
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_kmp_inspector_toggle_disabled
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_kmp_inspector_toggle_enabled
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_kmp_inspector_toggle_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_label_accent_seed
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_label_custom_seed_hex
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_label_theme
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_navigation_back_stack_add
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_navigation_back_stack_deduplicate
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_navigation_back_stack_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_notifications_deregister_button
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_notifications_deregistered_status
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_notifications_deregistering_status
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_notifications_failed_status
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_notifications_permission_denied_status
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_notifications_register_button
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_notifications_registered_status
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_notifications_registering_status
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_section_about
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_section_account
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_section_appearance
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_section_navigation
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_section_notifications
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_theme_dark
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_theme_light
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_theme_system
import org.jetbrains.compose.resources.stringResource

/**
* Top-level Stateful composable hosting the application settings screen.
*
* @param onNavigateBack Callback invoked when exiting settings.
* @param onSignOut Callback invoked upon user sign out.
* @param modifier Composable layout modifier.
* @param viewModel [SettingsViewModel] driving presentation state.
*/
@Composable
public fun SettingsScreen(
  onNavigateBack: () -> Unit,
  onSignOut: () -> Unit,
  viewModel: SettingsViewModel,
  modifier: Modifier = Modifier,
) {
  val uiState: SettingsUiState by viewModel.uiState.collectAsState()

  LaunchedEffect(uiState) {
    when (uiState) {
      is SettingsUiState.NavigateBack -> {
        onNavigateBack()
      }

      is SettingsUiState.NavigateToSignIn -> {
        onSignOut()
      }

      else -> {}
    }
  }

  SettingsScreen(
    uiState = uiState,
    onIntent = viewModel::onIntent,
    modifier = modifier,
  )
}

/**
* Stateless composable displaying settings configuration options.
*
* @param uiState Current [SettingsUiState] to render.
* @param onIntent Event handler for user interaction intents.
* @param modifier Composable layout modifier.
*/
@Composable
public fun SettingsScreen(
  uiState: SettingsUiState,
  onIntent: (SettingsUiIntent) -> Unit,
  modifier: Modifier = Modifier,
) {
  val titleSummarySlot = LocalTopBarTitleSummarySlot.current
  val buildInfo = remember { AppBuildInfo.current() }
  DisposableEffect(titleSummarySlot, buildInfo) {
    titleSummarySlot.summary.value = { _ ->
      Column(
        modifier = Modifier.padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        Text(
          text = stringResource(Res.string.settings_section_about),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(Res.string.settings_about_version, buildInfo.versionName),
          style = MaterialTheme.typography.bodyMedium,
        )
        Text(
          text = stringResource(
            Res.string.settings_about_build_id,
            buildInfo.buildIdLabel,
            buildInfo.buildIdValue,
          ),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = stringResource(Res.string.settings_about_platform, buildInfo.platformName),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    onDispose {
      titleSummarySlot.summary.value = null
    }
  }

  when (uiState) {
    is SettingsUiState.Loading -> {
      LoadingWidget(modifier = modifier)
    }

    is SettingsUiState.NavigateBack,
    is SettingsUiState.NavigateToSignIn,
    -> {
      Box(modifier = modifier.fillMaxSize())
    }

    is SettingsUiState.Content -> {
      SettingsContent(
        model = uiState.model,
        onIntent = onIntent,
        modifier = modifier,
      )
    }
  }
}

/**
 * Renders the scrollable settings cards for appearance, sync, account, notifications, and scoring weights.
 *
 * @param model Presentation model containing current settings values.
 * @param onIntent Callback invoked when the user interacts with a setting control.
 * @param modifier Composable layout modifier.
 */
@Composable
internal fun SettingsContent(
  model: SettingsUiModel,
  onIntent: (SettingsUiIntent) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showColorPickerDialog by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = MaterialTheme.componentSizes.formMaxWidth)
        .verticalScroll(rememberScrollState())
        .padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      // Section 1: Appearance & Theme
      if (model.supportsAppIconSwitching) {
        AppIconSettingsCard(
          selectedVariant = model.appIconVariant,
          onSelectVariant = { variant -> onIntent(SettingsUiIntent.ChangeAppIcon(variant)) },
        )
      }

      OutlinedCard(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.spacing.medium),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
          Text(
            text = stringResource(Res.string.settings_section_appearance),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )

          Text(
            text = stringResource(Res.string.settings_label_theme, model.uiMode.name),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth(),
          ) {
            val modes = listOf(
              UiMode.SYSTEM to Res.string.settings_theme_system,
              UiMode.LIGHT to Res.string.settings_theme_light,
              UiMode.DARK to Res.string.settings_theme_dark,
            )
            modes.forEachIndexed { index, (mode, stringRes) ->
              SegmentedButton(
                selected = model.uiMode == mode,
                onClick = { onIntent(SettingsUiIntent.ChangeUiMode(mode)) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
              ) {
                Text(stringResource(stringRes))
              }
            }
          }

          Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))

          Text(
            text = stringResource(Res.string.settings_label_accent_seed),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            SeedColors.All.forEach { (name, color) ->
              val hexString: String = color.toHexString()
              val isSelected: Boolean = model.seedColorHex.equals(hexString, ignoreCase = true)
              val colorCd: String = stringResource(Res.string.settings_cd_theme_color, name)
              Box(
                modifier = Modifier
                  .size(MaterialTheme.componentSizes.iconButtonSize)
                  .clip(CircleShape)
                  .background(color)
                  .clickable {
                    onIntent(SettingsUiIntent.ChangeSeedColor(hex = hexString))
                  }
                  .semantics { contentDescription = colorCd }
                  .then(
                    if (isSelected) {
                      Modifier.border(
                        width = MaterialTheme.spacing.compact,
                        color = MaterialTheme.colorScheme.onSurface,
                        shape = CircleShape,
                      )
                    } else {
                      Modifier
                    },
                  ),
              )
            }
          }

          val customSeedCd: String = stringResource(Res.string.settings_cd_custom_seed_hex)
          val currentPreviewColor = model.seedColorHex.toColorOrNull()

          Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

          OutlinedCard(
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showColorPickerDialog = true }
              .semantics { contentDescription = customSeedCd },
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.small),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
              Box(
                modifier = Modifier
                  .size(MaterialTheme.componentSizes.iconButtonSize)
                  .clip(CircleShape)
                  .then(
                    if (currentPreviewColor != null) {
                      Modifier.background(currentPreviewColor)
                    } else {
                      Modifier.background(
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                      )
                    },
                  ),
              )
              Column(
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
              ) {
                Text(
                  text = stringResource(Res.string.settings_label_custom_seed_hex),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = model.seedColorHex.toColorOrNull()?.toHexString() ?: model.seedColorHex,
                  style = MaterialTheme.typography.bodyLarge,
                )
              }
            }
          }

          if (showColorPickerDialog) {
            ColorPickerDialog(
              currentHex = model.seedColorHex,
              onConfirm = { hex: String ->
                showColorPickerDialog = false
                onIntent(SettingsUiIntent.ChangeSeedColor(hex = hex))
              },
              onDismiss = { showColorPickerDialog = false },
            )
          }
        }
      }

      // Section: Navigation
      OutlinedCard(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.spacing.medium),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
          Text(
            text = stringResource(Res.string.settings_section_navigation),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )

          Text(
            text = stringResource(Res.string.settings_navigation_back_stack_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth(),
          ) {
            val behaviors = listOf(
              NavBackStackBehavior.DEDUPLICATE to Res.string.settings_navigation_back_stack_deduplicate,
              NavBackStackBehavior.ADD to Res.string.settings_navigation_back_stack_add,
            )
            behaviors.forEachIndexed { index, (behavior, stringRes) ->
              SegmentedButton(
                selected = model.navBackStackBehavior == behavior,
                onClick = { onIntent(SettingsUiIntent.ChangeNavBackStackBehavior(behavior)) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = behaviors.size),
              ) {
                Text(stringResource(stringRes))
              }
            }
          }
        }
      }

      OutlinedCard(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.spacing.medium),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
          Text(
            text = stringResource(Res.string.settings_background_sync_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )

          Text(
            text = stringResource(Res.string.settings_background_sync_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .toggleable(
                value = model.backgroundSyncEnabled,
                onValueChange = { enabled ->
                  onIntent(SettingsUiIntent.ToggleBackgroundSync(enabled = enabled))
                },
                role = Role.Switch,
              ),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(Res.string.settings_background_sync_toggle_label),
              style = MaterialTheme.typography.labelLarge,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = model.backgroundSyncEnabled,
              onCheckedChange = null,
            )
          }

          Text(
            text = stringResource(Res.string.settings_background_sync_interval_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth(),
          ) {
            AppSettings.SUPPORTED_SYNC_INTERVAL_MINUTES.forEachIndexed { index, intervalMinutes ->
              SegmentedButton(
                selected = model.backgroundSyncIntervalMinutes == intervalMinutes,
                onClick = {
                  onIntent(SettingsUiIntent.ChangeBackgroundSyncInterval(intervalMinutes))
                },
                enabled = model.backgroundSyncEnabled,
                shape = SegmentedButtonDefaults.itemShape(
                  index = index,
                  count = AppSettings.SUPPORTED_SYNC_INTERVAL_MINUTES.size,
                ),
              ) {
                Text(
                  text = when (intervalMinutes) {
                    15 -> {
                      stringResource(Res.string.settings_background_sync_interval_15m)
                    }

                    30 -> {
                      stringResource(Res.string.settings_background_sync_interval_30m)
                    }

                    60 -> {
                      stringResource(Res.string.settings_background_sync_interval_1h)
                    }

                    120 -> {
                      stringResource(Res.string.settings_background_sync_interval_2h)
                    }

                    else -> {
                      stringResource(
                        Res.string.settings_background_sync_interval_minutes,
                        intervalMinutes,
                      )
                    }
                  },
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
          }
        }
      }

      // Section 2: Account & Session
      OutlinedCard(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.spacing.medium),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
          Text(
            text = stringResource(Res.string.settings_section_account),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )

          FilledTonalButton(
            shape = MaterialTheme.shapes.medium,
            onClick = { onIntent(SettingsUiIntent.ClickSignOut) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(stringResource(Res.string.settings_action_sign_out))
          }
        }
      }

      OutlinedCard(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.spacing.medium),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
          Text(
            text = stringResource(Res.string.settings_kmp_inspector_toggle_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .toggleable(
                value = model.kmpInspectorEnabled,
                onValueChange = { isChecked: Boolean ->
                  onIntent(SettingsUiIntent.ToggleKmpInspector(enabled = isChecked))
                },
                role = Role.Checkbox,
              ),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              modifier = Modifier,
              checked = model.kmpInspectorEnabled,
              onCheckedChange = null,
            )
            Text(
              text = if (model.kmpInspectorEnabled) {
                stringResource(Res.string.settings_kmp_inspector_toggle_enabled)
              } else {
                stringResource(Res.string.settings_kmp_inspector_toggle_disabled)
              },
              style = MaterialTheme.typography.labelLarge,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      // Section: In-App Document Viewer (Mobile only)
      if (model.showInAppTextViewerSetting) {
        OutlinedCard(
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            Text(
              text = stringResource(Res.string.settings_in_app_text_viewer_label),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = stringResource(Res.string.settings_in_app_text_viewer_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                  value = model.inAppTextViewerEnabled,
                  onValueChange = { isChecked: Boolean ->
                    onIntent(SettingsUiIntent.ToggleInAppTextViewer(enabled = isChecked))
                  },
                  role = Role.Checkbox,
                ),
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                modifier = Modifier,
                checked = model.inAppTextViewerEnabled,
                onCheckedChange = null,
              )
              Text(
                text = if (model.inAppTextViewerEnabled) {
                  stringResource(Res.string.settings_in_app_text_viewer_enabled)
                } else {
                  stringResource(Res.string.settings_in_app_text_viewer_disabled)
                },
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }

      // Section: Push Notifications (Mobile / supported platforms)
      if (model.supportsPushNotifications) {
        OutlinedCard(
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            Text(
              text = stringResource(Res.string.settings_section_notifications),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            when (val status = model.notificationStatus) {
              is DeviceNotificationUiState.Settled -> {
                when (status.status) {
                  DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_ACTIVE -> {
                    Text(
                      text = stringResource(Res.string.settings_notifications_registered_status),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }

                  DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_DEREGISTERED -> {
                    Text(
                      text = stringResource(Res.string.settings_notifications_deregistered_status),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.tertiary,
                    )
                  }

                  DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_BANNED,
                  DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_BLOCKED,
                  -> {
                    Text(
                      text = stringResource(Res.string.settings_notifications_failed_status),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.error,
                    )
                  }

                  DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_UNSPECIFIED -> {
                    // Initial or unqueried state
                  }
                }
              }

              is DeviceNotificationUiState.Registering -> {
                Text(
                  text = stringResource(Res.string.settings_notifications_registering_status),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }

              is DeviceNotificationUiState.Deregistering -> {
                Text(
                  text = stringResource(Res.string.settings_notifications_deregistering_status),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }

              is DeviceNotificationUiState.PermissionDenied -> {
                Text(
                  text = stringResource(Res.string.settings_notifications_permission_denied_status),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                )
              }

              is DeviceNotificationUiState.Failed -> {
                Text(
                  text = stringResource(Res.string.settings_notifications_failed_status),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }

            val isRegistered = when (val status = model.notificationStatus) {
              is DeviceNotificationUiState.Settled -> {
                status.status == DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_ACTIVE
              }

              else -> {
                false
              }
            }

            PermissionNotificationControl(
              isRegistered = isRegistered,
              onRegisterRequested = { onIntent(SettingsUiIntent.RegisterNotifications) },
              onDeregisterRequested = { onIntent(SettingsUiIntent.DeregisterNotifications) },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      // Section: Dynamic Job Scoring Weights & Multi-Factor Location Preferences
      ScoringWeightsSettingsCard(
        model = model,
        onIntent = onIntent,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

/**
* Color picker dialog allowing the user to adjust R, G, and B channels independently.
*
* Inspired by Android's TimePickerDialog — large preview, channel inputs, and Submit/Cancel.
* Uses dropdown-based inputs: filterable 0-255 dropdowns for decimal mode (horizontal layout),
* paired 0-F digit dropdowns for hex mode (vertical layout).
*
* @param currentHex The current seed color hex (`#RRGGBB`).
* @param onConfirm Called when the user submits a valid color. Receives the hex string.
* @param onDismiss Called when the user cancels or dismisses the dialog.
*/
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColorPickerDialog(
  currentHex: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // Parse initial RGB values from the current hex
  val initialColor = currentHex.toColorOrNull() ?: SeedColors.ProfessionalBlue
  val initialChannels = initialColor.toRgbaChannels()

  // Canonical integer values (0-255) — always valid
  var r by remember { mutableStateOf(initialChannels[0]) }
  var g by remember { mutableStateOf(initialChannels[1]) }
  var b by remember { mutableStateOf(initialChannels[2]) }

  // Hex digit state (0-15 each) for hex mode dropdowns
  var rHigh by remember { mutableStateOf(r.shr(4) and 0xF) }
  var rLow by remember { mutableStateOf(r and 0xF) }
  var gHigh by remember { mutableStateOf(g.shr(4) and 0xF) }
  var gLow by remember { mutableStateOf(g and 0xF) }
  var bHigh by remember { mutableStateOf(b.shr(4) and 0xF) }
  var bLow by remember { mutableStateOf(b and 0xF) }

  // Decimal vs Hex mode toggle
  var isHexMode by remember { mutableStateOf(false) }

  // When mode changes, sync the display values
  val wasHexMode = remember { mutableStateOf(isHexMode) }
  if (isHexMode != wasHexMode.value) {
    wasHexMode.value = isHexMode
    if (isHexMode) {
      rHigh = r.shr(4) and 0xF
      rLow = r and 0xF
      gHigh = g.shr(4) and 0xF
      gLow = g and 0xF
      bHigh = b.shr(4) and 0xF
      bLow = b and 0xF
    } else {
      r = (rHigh * 16) + rLow
      g = (gHigh * 16) + gLow
      b = (bHigh * 16) + bLow
    }
  }

  // Preview color is always derived from canonical int values
  val previewColor = intArrayOf(r, g, b).toColor()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Custom Theme Color") },
    text = {
      Column(
        modifier = modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
      ) {
        // Large color preview region (≥50% of dialog)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(MaterialTheme.componentSizes.formBottomClearance)
            .clip(MaterialTheme.shapes.medium)
            .background(
              MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
            ),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .clip(MaterialTheme.shapes.medium)
              .background(previewColor),
          )
        }

        // Decimal/Hex mode toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (isHexMode) {
              "Hex (00–FF)"
            } else {
              "Decimal (0–255)"
            },
            style = MaterialTheme.typography.labelLarge,
          )
          Switch(
            checked = isHexMode,
            onCheckedChange = { isHexMode = it },
          )
        }

        // Channel inputs: horizontal dropdowns for decimal, vertical hex rows for hex
        if (isHexMode) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            HexChannelRow(
              label = "R",
              highDigit = rHigh,
              lowDigit = rLow,
              onHighDigit = { digit ->
                rHigh = digit
                r = (rHigh * 16) + rLow
              },
              onLowDigit = { digit ->
                rLow = digit
                r = (rHigh * 16) + rLow
              },
            )
            HexChannelRow(
              label = "G",
              highDigit = gHigh,
              lowDigit = gLow,
              onHighDigit = { digit ->
                gHigh = digit
                g = (gHigh * 16) + gLow
              },
              onLowDigit = { digit ->
                gLow = digit
                g = (gHigh * 16) + gLow
              },
            )
            HexChannelRow(
              label = "B",
              highDigit = bHigh,
              lowDigit = bLow,
              onHighDigit = { digit ->
                bHigh = digit
                b = (bHigh * 16) + bLow
              },
              onLowDigit = { digit ->
                bLow = digit
                b = (bHigh * 16) + bLow
              },
            )
          }
        } else {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            DecimalChannelDropdown(
              label = "Red",
              selected = r,
              onSelected = { r = it },
            )
            DecimalChannelDropdown(
              label = "Green",
              selected = g,
              onSelected = { g = it },
            )
            DecimalChannelDropdown(
              label = "Blue",
              selected = b,
              onSelected = { b = it },
              isLastInput = true,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(buildHexString(r, g, b)) },
      ) {
        Text("Submit")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

private const val HEX_RADIX: Int = 16
private const val HEX_CHANNEL_WIDTH: Int = 2

private fun buildHexString(
  r: Int,
  g: Int,
  b: Int,
): String = "#" + r.toString(HEX_RADIX).padStart(HEX_CHANNEL_WIDTH, '0').uppercase() +
  g.toString(HEX_RADIX).padStart(HEX_CHANNEL_WIDTH, '0').uppercase() +
  b.toString(HEX_RADIX).padStart(HEX_CHANNEL_WIDTH, '0').uppercase()

/**
* Filterable dropdown for selecting a decimal channel value (0-255).
*
* Uses [ExposedDropdownMenuBox] with an editable anchor so the user can type to filter
* the list of 256 values.
*/
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DecimalChannelDropdown(
  label: String,
  selected: Int,
  onSelected: (Int) -> Unit,
  modifier: Modifier = Modifier,
  isLastInput: Boolean = false,
) {
  var expanded by remember { mutableStateOf(false) }
  var filterText by remember(selected) { mutableStateOf(selected.toString()) }

  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = !expanded },
    modifier = modifier,
  ) {
    OutlinedTextField(
      value = filterText,
      onValueChange = { newText ->
        filterText = newText
        // If the input is a valid number in range, select it immediately
        newText.toIntOrNull()?.let { value ->
          if (value in 0..255) {
            onSelected(value)
          }
        }
      },
      label = { Text(label) },
      modifier = Modifier
        .fillMaxWidth()
        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true),
      trailingIcon = {
        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
      },
      singleLine = true,
      keyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Number,
        imeAction = if (isLastInput) {
          ImeAction.Done
        } else {
          ImeAction.Next
        },
      ),
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      // Filter items based on user input to avoid rendering all 256 items
      val filtered = (0..255).filter { value ->
        value.toString().contains(filterText, ignoreCase = true)
      }
      filtered.forEach { value ->
        DropdownMenuItem(
          text = { Text(value.toString()) },
          onClick = {
            onSelected(value)
            filterText = value.toString()
            expanded = false
          },
        )
      }
    }
  }
}

/**
* Compact dropdown for selecting a single hex digit (0-F).
*/
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HexDigitDropdown(
  selected: Int, // 0-15
  onSelected: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val hexChars = listOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B', 'C', 'D', 'E', 'F')
  var expanded by remember { mutableStateOf(false) }

  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = !expanded },
    modifier = modifier,
  ) {
    OutlinedTextField(
      value = hexChars[selected].toString(),
      onValueChange = {},
      readOnly = true,
      modifier = Modifier
        .fillMaxWidth()
        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true),
      trailingIcon = {
        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
      },
      singleLine = true,
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      hexChars.forEachIndexed { index, char ->
        DropdownMenuItem(
          text = { Text(char.toString()) },
          onClick = {
            onSelected(index)
            expanded = false
          },
        )
      }
    }
  }
}

/**
* Two hex digit dropdowns side-by-side forming a single channel value.
*/
@Composable
private fun HexChannelRow(
  label: String,
  highDigit: Int, // 0-15
  lowDigit: Int, // 0-15
  onHighDigit: (Int) -> Unit,
  onLowDigit: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      modifier = Modifier.widthIn(MaterialTheme.iconSizes.default),
    )
    HexDigitDropdown(
      selected = highDigit,
      onSelected = onHighDigit,
      modifier = Modifier.weight(1f),
    )
    HexDigitDropdown(
      selected = lowDigit,
      onSelected = onLowDigit,
      modifier = Modifier.weight(1f),
    )
  }
}
