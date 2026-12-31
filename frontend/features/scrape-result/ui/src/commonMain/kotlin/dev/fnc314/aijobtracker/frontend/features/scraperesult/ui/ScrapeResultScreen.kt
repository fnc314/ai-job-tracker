package dev.fnc314.aijobtracker.frontend.features.scraperesult.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.widgets.FitBadge
import dev.fnc314.aijobtracker.frontend.core.widgets.clickableUrl
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail
import kotlinx.coroutines.flow.StateFlow

/**
 * Displays detailed information, AI fit assessment, and actions for a scraped job posting.
 *
 * @param state Reactive UI state flow for the scrape result screen.
 * @param onRank Callback invoked to trigger AI ranking on the posting.
 * @param onIgnore Callback invoked to mark the posting as ignored.
 * @param onApply Callback invoked to start an application for the displayed posting.
 * @param modifier Layout modifier applied to the root container.
 */
@Composable
public fun ScrapeResultScreen(
  state: StateFlow<ScrapeResultUiState>,
  onRank: () -> Unit,
  onIgnore: () -> Unit,
  onApply: (ScrapePostingDetail) -> Unit,
  modifier: Modifier = Modifier,
) {
  val current by state.collectAsState()
  when (val screenState = current) {
    ScrapeResultUiState.Loading -> {
      Text(
        "Loading role details…",
        modifier = modifier.padding(MaterialTheme.spacing.medium),
      )
    }

    is ScrapeResultUiState.Error -> {
      Text(screenState.message, modifier = modifier.padding(MaterialTheme.spacing.medium))
    }

    is ScrapeResultUiState.Content -> {
      ScrapeResultContent(
        detail = screenState.detail,
        isRanking = screenState.isRanking,
        onRank = onRank,
        onIgnore = onIgnore,
        onApply = { onApply(screenState.detail) },
        modifier = modifier,
      )
    }
  }
}

@Composable
private fun ScrapeResultContent(
  detail: ScrapePostingDetail,
  isRanking: Boolean,
  onRank: () -> Unit,
  onIgnore: () -> Unit,
  onApply: (ScrapePostingDetail) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = androidx.compose.foundation.layout.PaddingValues(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
          FitBadge(detail.fitScore)
          Text(detail.role, style = MaterialTheme.typography.headlineSmall)
          Text(detail.employer, style = MaterialTheme.typography.titleMedium)
          Text(detail.location, style = MaterialTheme.typography.bodyMedium)
        }
      }
      item {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            ResultLink("Open Posting ↗", detail.url)
            detail.recruiters.forEach { link -> ResultLink("Recruiter · ${link.label} ↗", link.url) }
            detail.teamPeers.forEach { link -> ResultLink("Team Peers · ${link.label} ↗", link.url) }
          }
        }
      }
      item {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
          ) {
            Text("AI Fit Assessment", style = MaterialTheme.typography.titleMedium)
            Text(detail.fitAssessment, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
              detail.matchingSkills.forEach { skill ->
                AssistChip(onClick = {}, label = { Text(skill) })
              }
            }
          }
        }
      }
      item {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
          Text("Job Description", style = MaterialTheme.typography.titleMedium)
          Text(detail.description, style = MaterialTheme.typography.bodyMedium)
          Text("Source: ${detail.source}", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      OutlinedButton(onClick = onIgnore, modifier = Modifier.weight(1f)) { Text("Ignore") }
      Button(onClick = onRank, enabled = !isRanking, modifier = Modifier.weight(1f)) {
        Text(
          if (isRanking) {
            "Ranking…"
          } else {
            "AI Rank"
          },
        )
      }
      Button(onClick = { onApply(detail) }, modifier = Modifier.weight(1f)) { Text("Apply") }
    }
  }
}

@Composable
private fun ResultLink(label: String, url: String) {
  Text(
    text = label,
    color = MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.bodyLarge,
    modifier = Modifier.clickableUrl(url),
  )
}

/**
 * Deterministic investigation sample used by Android Compose previews.
 *
 * @param modifier Layout modifier applied to the preview content.
 */
@Composable
public fun ScrapeResultPreviewContent(modifier: Modifier = Modifier) {
  val sample = ScrapePostingDetail(
    postingId = "preview-posting",
    role = "Senior Android Engineer",
    employer = "Duolingo",
    location = "Pittsburgh, PA · Hybrid",
    fitScore = 91,
    source = "Greenhouse",
    url = "https://jobs.example.com/preview",
    recruiters = emptyList(),
    teamPeers = emptyList(),
    fitAssessment = "Strong match for Kotlin, Android, and product engineering experience.",
    matchingSkills = listOf("Kotlin", "Android", "Compose"),
    description = "Build thoughtful learning experiences with a collaborative mobile team.",
  )
  ScrapeResultContent(
    detail = sample,
    isRanking = false,
    onRank = {},
    onIgnore = {},
    onApply = {},
    modifier = modifier,
  )
}
