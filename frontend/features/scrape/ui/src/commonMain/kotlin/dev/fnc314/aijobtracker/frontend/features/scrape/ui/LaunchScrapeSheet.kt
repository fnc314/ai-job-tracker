package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun LaunchScrapeSheet(
  onDismiss: () -> Unit,
  onLaunch: (keywords: List<String>, portals: List<String>, includeRemote: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var keywords by remember { mutableStateOf(listOf("Android Engineer", "Kotlin", "Jetpack Compose")) }
  var keywordInput by remember { mutableStateOf("") }
  var selectedPortals by remember { mutableStateOf(setOf("Greenhouse", "Lever", "Ashby")) }
  var includeRemote by remember { mutableStateOf(true) }
  val portals = listOf("Greenhouse", "Lever", "Ashby", "Workable", "RemoteOK")

  ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
        Text("Role keywords", style = MaterialTheme.typography.titleSmall)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = keywordInput,
            onValueChange = { keywordInput = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("Add role or skill") },
            singleLine = true,
          )
          Button(
            modifier = Modifier.minimumInteractiveComponentSize(),
            onClick = {
              keywords = keywords + keywordInput.trim()
              keywordInput = ""
            },
            enabled = keywordInput.isNotBlank(),
          ) {
            Text("Add")
          }
        }
        Text("Tap any keyword chip to remove it", style = MaterialTheme.typography.bodySmall)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          keywords.forEach { keyword ->
            InputChip(
              selected = false,
              onClick = { keywords = keywords - keyword },
              label = { Text(keyword) },
              modifier = Modifier.minimumInteractiveComponentSize(),
            )
          }
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
        Text("Search portals", style = MaterialTheme.typography.titleSmall)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          portals.forEach { portal ->
            FilterChip(
              selected = portal in selectedPortals,
              modifier = Modifier.minimumInteractiveComponentSize(),
              onClick = {
                selectedPortals = if (portal in selectedPortals) {
                  selectedPortals - portal
                } else {
                  selectedPortals + portal
                }
              },
              label = { Text(portal) },
            )
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Include remote roles", style = MaterialTheme.typography.bodyLarge)
        Switch(
          checked = includeRemote,
          onCheckedChange = { includeRemote = it },
          modifier = Modifier.minimumInteractiveComponentSize(),
        )
      }
      Button(
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().padding(bottom = MaterialTheme.spacing.large),
        onClick = {
          onLaunch(
            keywords,
            selectedPortals.toList(),
            includeRemote,
          )
        },
        enabled = selectedPortals.isNotEmpty() && keywords.isNotEmpty(),
      ) {
        Text("Launch Scrape")
      }
    }
  }
}

/**
 * Opens the launch sheet with deterministic defaults for Compose preview review.
 *
 * @param modifier Layout modifier applied behind the sheet preview.
 */
@Composable
public fun LaunchScrapeSheetPreviewContent(modifier: Modifier = Modifier) {
  Box(modifier = modifier.fillMaxWidth()) {
    LaunchScrapeSheet(onDismiss = {}, onLaunch = { _, _, _ -> })
  }
}
