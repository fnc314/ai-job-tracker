package dev.fnc314.aijobtracker.frontend.features.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationScoringConfig
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_action_auto_balance
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_action_reset
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_action_save
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_add_destination_button
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_add_destination_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_bucket_islands
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_bucket_mod_red
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_bucket_strong_red
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_bucket_tier1
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_bucket_tier2
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_bucket_tier3
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_chip_move_prefix
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_chip_remove
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_dimension_behavioral
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_dimension_career
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_dimension_experience
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_dimension_technical
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_dimensions_title
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_hybrid_factor
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_location_override_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_location_override_subtitle
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_location_title
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_max_penalty_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_moderate_conservative_penalty
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_multiplier_location
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_multiplier_role_level
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_multiplier_sector
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_multipliers_title
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_saved_banner
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_saving
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_small_city_penalty
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_strong_conservative_penalty
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_sum_invalid
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_sum_status
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_tier1_bonus
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_tier2_bonus
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_tier3_bonus
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_tiers_collapse
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_tiers_editor_title
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_scoring_tiers_expand
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_section_scoring_weights
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive Settings section for configuring dynamic ranking weights, multipliers,
 * location penalty cap, override toggle, and editable destination/state tiers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScoringWeightsSettingsCard(
  model: SettingsUiModel,
  onIntent: (SettingsUiIntent) -> Unit,
  modifier: Modifier = Modifier,
) {
  val draft = model.draftScoringWeights
  val dims = draft.dimensions
  val multipliers = draft.multipliers
  val location = draft.location

  val sumPercent = ((dims.technical + dims.experience + dims.behavioral + dims.career) * 100.0).roundToInt()
  val isSumValid = abs((dims.technical + dims.experience + dims.behavioral + dims.career) - 1.0) <= 0.01

  var showDestinationsEditor by remember { mutableStateOf(false) }
  var selectedBucket by remember { mutableStateOf(LocationDestinationBucket.TIER_1) }
  var newDestinationInput by remember { mutableStateOf("") }

  OutlinedCard(
    shape = MaterialTheme.shapes.medium,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier =
      Modifier
        .fillMaxWidth()
        .padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      Text(
        text = stringResource(Res.string.settings_section_scoring_weights),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
      )

      // 1. Dimension Weights
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(Res.string.settings_scoring_dimensions_title),
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          text = stringResource(Res.string.settings_scoring_sum_status, sumPercent),
          style = MaterialTheme.typography.labelLarge,
          color = if (isSumValid) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.error
          },
        )
      }

      WeightPercentSlider(
        label =
        stringResource(
          Res.string.settings_scoring_dimension_technical,
          (dims.technical * 100).roundToInt(),
        ),
        value = dims.technical.toFloat(),
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateDimensionWeights(
              technical = updated.toDouble(),
              experience = dims.experience,
              behavioral = dims.behavioral,
              career = dims.career,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      WeightPercentSlider(
        label =
        stringResource(
          Res.string.settings_scoring_dimension_experience,
          (dims.experience * 100).roundToInt(),
        ),
        value = dims.experience.toFloat(),
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateDimensionWeights(
              technical = dims.technical,
              experience = updated.toDouble(),
              behavioral = dims.behavioral,
              career = dims.career,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      WeightPercentSlider(
        label =
        stringResource(
          Res.string.settings_scoring_dimension_behavioral,
          (dims.behavioral * 100).roundToInt(),
        ),
        value = dims.behavioral.toFloat(),
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateDimensionWeights(
              technical = dims.technical,
              experience = dims.experience,
              behavioral = updated.toDouble(),
              career = dims.career,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      WeightPercentSlider(
        label =
        stringResource(
          Res.string.settings_scoring_dimension_career,
          (dims.career * 100).roundToInt(),
        ),
        value = dims.career.toFloat(),
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateDimensionWeights(
              technical = dims.technical,
              experience = dims.experience,
              behavioral = dims.behavioral,
              career = updated.toDouble(),
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )

      if (!isSumValid) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(Res.string.settings_scoring_sum_invalid, sumPercent),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = { onIntent(SettingsUiIntent.AutoBalanceDimensionWeights) }) {
            Text(stringResource(Res.string.settings_scoring_action_auto_balance))
          }
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = MaterialTheme.spacing.extraSmall))

      // 2. Scaling Multipliers
      Text(
        text = stringResource(Res.string.settings_scoring_multipliers_title),
        style = MaterialTheme.typography.titleSmall,
      )

      LabeledFloatSlider(
        label =
        stringResource(
          Res.string.settings_scoring_multiplier_role_level,
          formatTwoDecimals(multipliers.roleLevel),
        ),
        value = multipliers.roleLevel.toFloat(),
        valueRange = 0f..2f,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateMultipliers(
              roleLevel = updated.toDouble(),
              sector = multipliers.sector,
              location = multipliers.location,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label =
        stringResource(
          Res.string.settings_scoring_multiplier_sector,
          formatTwoDecimals(multipliers.sector),
        ),
        value = multipliers.sector.toFloat(),
        valueRange = 0f..2f,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateMultipliers(
              roleLevel = multipliers.roleLevel,
              sector = updated.toDouble(),
              location = multipliers.location,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label =
        stringResource(
          Res.string.settings_scoring_multiplier_location,
          formatTwoDecimals(multipliers.location),
        ),
        value = multipliers.location.toFloat(),
        valueRange = 0f..2f,
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateMultipliers(
              roleLevel = multipliers.roleLevel,
              sector = multipliers.sector,
              location = updated.toDouble(),
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )

      HorizontalDivider(modifier = Modifier.padding(vertical = MaterialTheme.spacing.extraSmall))

      // 3. Location Preferences
      Text(
        text = stringResource(Res.string.settings_scoring_location_title),
        style = MaterialTheme.typography.titleSmall,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(Res.string.settings_scoring_location_override_label),
            style = MaterialTheme.typography.labelLarge,
          )
          Text(
            text = stringResource(Res.string.settings_scoring_location_override_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = location.override,
          onCheckedChange = { enabled ->
            onIntent(SettingsUiIntent.ToggleLocationOverride(enabled))
          },
        )
      }

      LabeledFloatSlider(
        label = stringResource(Res.string.settings_scoring_max_penalty_label, location.maxPenalty),
        value = location.maxPenalty.toFloat(),
        valueRange = 0f..LocationScoringConfig.MAX_PENALTY_CAP.toFloat(),
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(SettingsUiIntent.UpdateMaxLocationPenalty(updated.roundToInt()))
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label = stringResource(Res.string.settings_scoring_tier1_bonus, location.bonuses.tier1),
        value = location.bonuses.tier1.toFloat(),
        valueRange = 0f..15f,
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateLocationBonuses(
              tier1 = updated.roundToInt(),
              tier2 = location.bonuses.tier2,
              tier3 = location.bonuses.tier3,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label = stringResource(Res.string.settings_scoring_tier2_bonus, location.bonuses.tier2),
        value = location.bonuses.tier2.toFloat(),
        valueRange = 0f..15f,
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateLocationBonuses(
              tier1 = location.bonuses.tier1,
              tier2 = updated.roundToInt(),
              tier3 = location.bonuses.tier3,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label = stringResource(Res.string.settings_scoring_tier3_bonus, location.bonuses.tier3),
        value = location.bonuses.tier3.toFloat(),
        valueRange = 0f..15f,
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateLocationBonuses(
              tier1 = location.bonuses.tier1,
              tier2 = location.bonuses.tier2,
              tier3 = updated.roundToInt(),
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label =
        stringResource(
          Res.string.settings_scoring_moderate_conservative_penalty,
          location.penalties.moderateConservative,
        ),
        value = (-location.penalties.moderateConservative).toFloat(),
        valueRange = 0f..15f,
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateLocationPenalties(
              moderateConservative = -updated.roundToInt(),
              strongConservative = location.penalties.strongConservative,
              smallCityHighCol = location.penalties.smallCityHighCol,
              hybridPenaltyFactor = location.hybridPenaltyFactor,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label =
        stringResource(
          Res.string.settings_scoring_strong_conservative_penalty,
          location.penalties.strongConservative,
        ),
        value = (-location.penalties.strongConservative).toFloat(),
        valueRange = 0f..15f,
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateLocationPenalties(
              moderateConservative = location.penalties.moderateConservative,
              strongConservative = -updated.roundToInt(),
              smallCityHighCol = location.penalties.smallCityHighCol,
              hybridPenaltyFactor = location.hybridPenaltyFactor,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label =
        stringResource(
          Res.string.settings_scoring_small_city_penalty,
          location.penalties.smallCityHighCol,
        ),
        value = (-location.penalties.smallCityHighCol).toFloat(),
        valueRange = 0f..15f,
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateLocationPenalties(
              moderateConservative = location.penalties.moderateConservative,
              strongConservative = location.penalties.strongConservative,
              smallCityHighCol = -updated.roundToInt(),
              hybridPenaltyFactor = location.hybridPenaltyFactor,
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )
      LabeledFloatSlider(
        label =
        stringResource(
          Res.string.settings_scoring_hybrid_factor,
          (location.hybridPenaltyFactor * 100).roundToInt(),
        ),
        value = location.hybridPenaltyFactor.toFloat(),
        valueRange = 0f..1f,
        enabled = !location.override,
        onValueChange = { updated ->
          onIntent(
            SettingsUiIntent.UpdateLocationPenalties(
              moderateConservative = location.penalties.moderateConservative,
              strongConservative = location.penalties.strongConservative,
              smallCityHighCol = location.penalties.smallCityHighCol,
              hybridPenaltyFactor = updated.toDouble(),
            ),
          )
        },
        modifier = Modifier.fillMaxWidth(),
      )

      // 4. Expandable Location Tiers & Destinations Editor
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(Res.string.settings_scoring_tiers_editor_title),
          style = MaterialTheme.typography.titleSmall,
        )
        TextButton(onClick = { showDestinationsEditor = !showDestinationsEditor }) {
          Text(
            text =
            stringResource(
              if (showDestinationsEditor) {
                Res.string.settings_scoring_tiers_collapse
              } else {
                Res.string.settings_scoring_tiers_expand
              },
            ),
          )
        }
      }

      if (showDestinationsEditor) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          LocationDestinationBucket.entries.forEach { bucket ->
            FilterChip(
              selected = selectedBucket == bucket,
              onClick = { selectedBucket = bucket },
              label = { Text(stringResource(bucketLabelResource(bucket))) },
            )
          }
        }

        val currentItems = bucketItems(draft.location, selectedBucket)
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          currentItems.forEach { destination ->
            DestinationTokenChip(
              token = destination,
              currentBucket = selectedBucket,
              onRemove = {
                onIntent(SettingsUiIntent.RemoveDestinationFromTier(selectedBucket, destination))
              },
              onMove = { targetBucket ->
                onIntent(
                  SettingsUiIntent.MoveDestinationTier(selectedBucket, targetBucket, destination),
                )
              },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = newDestinationInput,
            onValueChange = { newDestinationInput = it },
            label = { Text(stringResource(Res.string.settings_scoring_add_destination_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = {
              onIntent(SettingsUiIntent.AddDestinationToTier(selectedBucket, newDestinationInput))
              newDestinationInput = ""
            },
            enabled = newDestinationInput.isNotBlank(),
          ) {
            Text(stringResource(Res.string.settings_scoring_add_destination_button))
          }
        }
      }

      // 5. Status & Action Row
      if (model.weightsErrorMessage != null) {
        Text(
          text = model.weightsErrorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      } else if (model.weightsSavedBanner) {
        Text(
          text = stringResource(Res.string.settings_scoring_saved_banner),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = { onIntent(SettingsUiIntent.ResetScoringWeights) },
          enabled = !model.isSavingWeights,
          modifier = Modifier.weight(1f),
        ) {
          Text(stringResource(Res.string.settings_scoring_action_reset))
        }
        Button(
          onClick = { onIntent(SettingsUiIntent.SaveScoringWeights) },
          enabled = model.hasUnsavedWeightChanges && isSumValid && !model.isSavingWeights,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            stringResource(
              if (model.isSavingWeights) {
                Res.string.settings_scoring_saving
              } else {
                Res.string.settings_scoring_action_save
              },
            ),
          )
        }
      }
    }
  }
}

@Composable
private fun WeightPercentSlider(
  label: String,
  value: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val sliderState = rememberSliderState(value = value, trackRange = 0f..1f)
  LaunchedEffect(value) {
    sliderState.value = value
  }

  Column(modifier = modifier) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
    )
    Slider(
      state = sliderState,
      onValueChange = { newValue ->
        sliderState.value = newValue
        onValueChange(newValue)
      },
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun LabeledFloatSlider(
  label: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val sliderState = rememberSliderState(value = value, trackRange = valueRange)
  LaunchedEffect(value) {
    sliderState.value = value
  }

  Column(modifier = modifier) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = if (enabled) {
        MaterialTheme.colorScheme.onSurface
      } else {
        MaterialTheme.colorScheme.onSurfaceVariant
      },
    )
    Slider(
      state = sliderState,
      onValueChange = { newValue ->
        sliderState.value = newValue
        onValueChange(newValue)
      },
      enabled = enabled,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun DestinationTokenChip(
  token: String,
  currentBucket: LocationDestinationBucket,
  onRemove: () -> Unit,
  onMove: (LocationDestinationBucket) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    AssistChip(
      onClick = { expanded = true },
      label = { Text(token) },
    )
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      LocationDestinationBucket.entries
        .filter { it != currentBucket }
        .forEach { targetBucket ->
          val targetLabel = stringResource(bucketLabelResource(targetBucket))
          DropdownMenuItem(
            text = { Text(stringResource(Res.string.settings_scoring_chip_move_prefix, targetLabel)) },
            onClick = {
              expanded = false
              onMove(targetBucket)
            },
          )
        }
      DropdownMenuItem(
        text = { Text(stringResource(Res.string.settings_scoring_chip_remove, token)) },
        onClick = {
          expanded = false
          onRemove()
        },
      )
    }
  }
}

private fun bucketLabelResource(bucket: LocationDestinationBucket): StringResource = when (bucket) {
  LocationDestinationBucket.TIER_1 -> Res.string.settings_scoring_bucket_tier1
  LocationDestinationBucket.TIER_2 -> Res.string.settings_scoring_bucket_tier2
  LocationDestinationBucket.TIER_3 -> Res.string.settings_scoring_bucket_tier3
  LocationDestinationBucket.PROGRESSIVE_ISLANDS -> Res.string.settings_scoring_bucket_islands
  LocationDestinationBucket.MODERATE_CONSERVATIVE_STATES -> Res.string.settings_scoring_bucket_mod_red
  LocationDestinationBucket.STRONG_CONSERVATIVE_STATES -> Res.string.settings_scoring_bucket_strong_red
}

private fun bucketItems(location: LocationScoringConfig, bucket: LocationDestinationBucket): List<String> =
  when (bucket) {
    LocationDestinationBucket.TIER_1 -> location.tiers.tier1
    LocationDestinationBucket.TIER_2 -> location.tiers.tier2
    LocationDestinationBucket.TIER_3 -> location.tiers.tier3
    LocationDestinationBucket.PROGRESSIVE_ISLANDS -> location.regions.progressiveIslands
    LocationDestinationBucket.MODERATE_CONSERVATIVE_STATES -> location.regions.moderateConservativeStates
    LocationDestinationBucket.STRONG_CONSERVATIVE_STATES -> location.regions.strongConservativeStates
  }

private const val PERCENT_SCALE_DOUBLE = 100.0
private const val PERCENT_SCALE_INT = 100

private fun formatTwoDecimals(value: Double): String {
  val hundredths = (value * PERCENT_SCALE_DOUBLE).roundToInt()
  val whole = hundredths / PERCENT_SCALE_INT
  val frac = abs(hundredths % PERCENT_SCALE_INT).toString().padStart(2, '0')
  return "$whole.$frac"
}
