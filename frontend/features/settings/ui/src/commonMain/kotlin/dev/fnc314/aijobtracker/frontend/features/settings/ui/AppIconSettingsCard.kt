package dev.fnc314.aijobtracker.frontend.features.settings.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.iconSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.app_icon_inverted_original
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.app_icon_inverted_red
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.app_icon_monotone_tintable
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.app_icon_original
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.app_icon_pride_rainbow_field
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.app_icon_pride_rainbow_letters
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.app_icon_red_on_black
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_app_name
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_inverted_original
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_inverted_red
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_monotone_tintable
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_original
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_preview_label
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_pride_rainbow_field
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_pride_rainbow_letters
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_red_on_black
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_subtitle
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_app_icon_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val ICONS_PER_ROW: Int = 4

private val ORDERED_APP_ICON_VARIANTS: List<AppIconVariant> = listOf(
  AppIconVariant.ORIGINAL,
  AppIconVariant.INVERTED_ORIGINAL,
  AppIconVariant.RED_ON_BLACK,
  AppIconVariant.INVERTED_RED,
  AppIconVariant.PRIDE_RAINBOW_LETTERS,
  AppIconVariant.PRIDE_RAINBOW_FIELD,
  AppIconVariant.MONOTONE_TINTABLE,
)

/**
 * Settings card allowing users to preview and switch the application icon across all targets.
 *
 * @param selectedVariant Currently active [AppIconVariant].
 * @param onSelectVariant Callback invoked when the user selects a new [AppIconVariant].
 * @param modifier Composable layout modifier.
 */
@Composable
public fun AppIconSettingsCard(
  selectedVariant: AppIconVariant,
  onSelectVariant: (AppIconVariant) -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedCard(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
        Text(
          text = stringResource(Res.string.settings_app_icon_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(Res.string.settings_app_icon_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      HomescreenPreviewBox(selectedVariant = selectedVariant)

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        ORDERED_APP_ICON_VARIANTS.chunked(ICONS_PER_ROW).forEach { rowVariants ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            rowVariants.forEach { variant ->
              val isSelected = variant == selectedVariant
              val label = stringResource(variant.labelRes())
              Column(
                modifier = Modifier
                  .weight(1f)
                  .clip(MaterialTheme.shapes.small)
                  .clickable(role = Role.RadioButton) { onSelectVariant(variant) }
                  .padding(MaterialTheme.spacing.extraSmall),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
              ) {
                Box(
                  modifier = Modifier
                    .size(MaterialTheme.iconSizes.large)
                    .clip(MaterialTheme.shapes.medium)
                    .then(
                      if (isSelected) {
                        Modifier.border(
                          width = MaterialTheme.spacing.compact,
                          color = MaterialTheme.colorScheme.primary,
                          shape = MaterialTheme.shapes.medium,
                        )
                      } else {
                        Modifier.border(
                          width = MaterialTheme.componentSizes.hairline,
                          color = MaterialTheme.colorScheme.outlineVariant,
                          shape = MaterialTheme.shapes.medium,
                        )
                      },
                    ),
                ) {
                  Image(
                    painter = painterResource(variant.drawableRes()),
                    contentDescription = label,
                    modifier = Modifier.matchParentSize(),
                  )
                }
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.Center,
                )
              }
            }
            repeat(ICONS_PER_ROW - rowVariants.size) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HomescreenPreviewBox(selectedVariant: AppIconVariant, modifier: Modifier = Modifier) {
  val previewBrush = Brush.verticalGradient(
    colors = listOf(
      MaterialTheme.colorScheme.surfaceContainerHigh,
      MaterialTheme.colorScheme.surfaceContainerLow,
    ),
  )
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .background(previewBrush)
      .border(
        width = MaterialTheme.componentSizes.hairline,
        color = MaterialTheme.colorScheme.outlineVariant,
        shape = MaterialTheme.shapes.medium,
      )
      .padding(MaterialTheme.spacing.medium),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Text(
      text = stringResource(Res.string.settings_app_icon_preview_label),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Image(
      painter = painterResource(selectedVariant.drawableRes()),
      contentDescription = stringResource(selectedVariant.labelRes()),
      modifier = Modifier
        .size(MaterialTheme.iconSizes.extraLarge)
        .clip(MaterialTheme.shapes.large),
    )
    Text(
      text = stringResource(Res.string.settings_app_icon_app_name),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

private fun AppIconVariant.drawableRes(): DrawableResource = when (this) {
  AppIconVariant.ORIGINAL -> Res.drawable.app_icon_original
  AppIconVariant.RED_ON_BLACK -> Res.drawable.app_icon_red_on_black
  AppIconVariant.INVERTED_ORIGINAL -> Res.drawable.app_icon_inverted_original
  AppIconVariant.INVERTED_RED -> Res.drawable.app_icon_inverted_red
  AppIconVariant.PRIDE_RAINBOW_FIELD -> Res.drawable.app_icon_pride_rainbow_field
  AppIconVariant.PRIDE_RAINBOW_LETTERS -> Res.drawable.app_icon_pride_rainbow_letters
  AppIconVariant.MONOTONE_TINTABLE -> Res.drawable.app_icon_monotone_tintable
}

private fun AppIconVariant.labelRes(): StringResource = when (this) {
  AppIconVariant.ORIGINAL -> Res.string.settings_app_icon_original
  AppIconVariant.RED_ON_BLACK -> Res.string.settings_app_icon_red_on_black
  AppIconVariant.INVERTED_ORIGINAL -> Res.string.settings_app_icon_inverted_original
  AppIconVariant.INVERTED_RED -> Res.string.settings_app_icon_inverted_red
  AppIconVariant.PRIDE_RAINBOW_FIELD -> Res.string.settings_app_icon_pride_rainbow_field
  AppIconVariant.PRIDE_RAINBOW_LETTERS -> Res.string.settings_app_icon_pride_rainbow_letters
  AppIconVariant.MONOTONE_TINTABLE -> Res.string.settings_app_icon_monotone_tintable
}
