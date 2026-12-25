package dev.fnc314.aijobtracker.frontend.app.core.previews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import dev.fnc314.aijobtracker.frontend.core.designsystem.LocalWindowSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.WindowWidthSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing

/**
 * Multiplatform preview descriptor for a single navigation graph destination.
 *
 * @property route Route key name matching `nav-graph.json` (e.g. `JobApplicationListKey`).
 * @property title Screen header title rendered in the preview.
 * @property subtitle Screen header subtitle rendered in the preview.
 * @property cards Summary cards displayed inside the destination preview.
 */
public data class NavGraphPreviewSpec(
  public val route: String,
  public val title: String,
  public val subtitle: String,
  public val cards: List<NavGraphPreviewCard>,
)

/**
 * Summary card item displayed inside a [NavGraphPreviewSpec].
 *
 * @property title Card headline text.
 * @property subtitle Card supporting detail text.
 */
public data class NavGraphPreviewCard(public val title: String, public val subtitle: String)

/**
 * Canonical multiplatform catalog of navigation graph destinations rendered across all
 * adaptive viewports and theme modes for the documentation website.
 */
public object NavGraphPreviewCatalog {
  /** Ordered list of all navigation graph screen preview specifications. */
  public val entries: List<NavGraphPreviewSpec> =
    listOf(
      NavGraphPreviewSpec(
        route = "JobApplicationListKey",
        title = "Job Applications",
        subtitle = "12 active tracks",
        cards = listOf(
          NavGraphPreviewCard("Senior Android Engineer", "Google • Interviewing (Score: 88)"),
          NavGraphPreviewCard("Staff Mobile Architect", "Stripe • Submitted (Score: 92)"),
          NavGraphPreviewCard("Principal Android Lead", "Block • In Draft (Score: 85)"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "JobApplicationDetailsKey",
        title = "Application Details",
        subtitle = "Google — Senior Android Engineer",
        cards = listOf(
          NavGraphPreviewCard("Status: Interviewing", "Last updated: Today"),
          NavGraphPreviewCard("Tailored Documents", "CV (v3.4.0) • Cover Letter"),
          NavGraphPreviewCard("Compensation & Notes", "\$210,000 - \$240,000 • Remote (US)"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "CompaniesListKey",
        title = "Target Companies",
        subtitle = "24 tracked enterprise organizations",
        cards = listOf(
          NavGraphPreviewCard("Google", "3 Active Applications • Mountain View, CA"),
          NavGraphPreviewCard("Stripe", "1 Active Application • South San Francisco, CA"),
          NavGraphPreviewCard("PNC Financial Services", "Former Client • Pittsburgh, PA"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "CompanyDetailsKey",
        title = "Company Dossier",
        subtitle = "Google (Alphabet Inc.)",
        cards = listOf(
          NavGraphPreviewCard("Engineering Metrics", "Tech Stack: Kotlin, Compose, Android OS"),
          NavGraphPreviewCard("Active Pipeline", "Senior Android Engineer (Stage 3)"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "AiApplyKey",
        title = "AI Apply Assistant",
        subtitle = "Evaluate fit and tailor application",
        cards = listOf(
          NavGraphPreviewCard("Job URL Input", "https://careers.google.com/jobs/..."),
          NavGraphPreviewCard("Deterministic + AI Rank", "Target Match: 91/100 (Strong Fit)"),
          NavGraphPreviewCard("Action", "Draft Tailored CV & Cover Letter"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "AddJobApplicationKey",
        title = "New Application",
        subtitle = "Direct / Manual Ingestion",
        cards = listOf(
          NavGraphPreviewCard("Role Title", "e.g. Principal Android Engineer"),
          NavGraphPreviewCard("Company", "e.g. Acme Corp"),
          NavGraphPreviewCard("Initial Status", "Lead / Sourced"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "ArtifactPreviewKey",
        title = "Artifact Previewer",
        subtitle = "Typst CV Rendering",
        cards = listOf(
          NavGraphPreviewCard("Franco N. Colaizzi — CV", "Compiled via Typst"),
          NavGraphPreviewCard("Page 1 of 2", "Verified ATS parseable • Zero orphans"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "TrackerEditsKey",
        title = "Staged Proposals & Edits",
        subtitle = "Email sweep discoveries",
        cards = listOf(
          NavGraphPreviewCard("Proposal: Move Stripe to Interviewing", "Confidence: 96%"),
          NavGraphPreviewCard("Actions", "Approve • Edit • Reject"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "SettingsKey",
        title = "Settings",
        subtitle = "Configuration & Remote Sync",
        cards = listOf(
          NavGraphPreviewCard("Sync Backend", "Google Cloud Run (ai-job-tracker)"),
          NavGraphPreviewCard("Push Notifications", "FCM Device Token Registered"),
          NavGraphPreviewCard("Account", "fnc314@gmail.com (Connected)"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "SignInKey",
        title = "Sign In",
        subtitle = "AI Job Search & Application OS",
        cards = listOf(
          NavGraphPreviewCard("Google Provider", "Sign in with Google Account"),
          NavGraphPreviewCard("Local Master Vault", "Encrypted Keychain / Biometric Auth"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "ScrapeKey",
        title = "Job Scrape Feed",
        subtitle = "Live ATS & board discoveries",
        cards = listOf(
          NavGraphPreviewCard("Staff Android Engineer", "Anthropic • Fit 91 • Remote (US)"),
          NavGraphPreviewCard("Principal Mobile Architect", "Zebra • Fit 88 • Hybrid"),
          NavGraphPreviewCard("Senior Compose Engineer", "Square • Fit 84 • Remote"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "ScrapeHistoryKey",
        title = "Scrape Session History",
        subtitle = "Recent scheduled & manual runs",
        cards = listOf(
          NavGraphPreviewCard("Today 08:00 UTC", "142 scanned • 14 new matches • 3 strong fits"),
          NavGraphPreviewCard("Yesterday 08:00 UTC", "138 scanned • 9 new matches • 2 strong fits"),
        ),
      ),
      NavGraphPreviewSpec(
        route = "ScrapeResultKey",
        title = "Posting Investigation",
        subtitle = "Fit breakdown & quick actions",
        cards = listOf(
          NavGraphPreviewCard("Skill Alignment", "Kotlin, Compose, KMP, Gradle, Android OS"),
          NavGraphPreviewCard("Next Action", "Track as Lead or Launch /apply"),
        ),
      ),
    )
}

/**
 * Adaptive multiplatform preview screen rendered for a [NavGraphPreviewSpec].
 *
 * Uses [LocalWindowSizeClass] so Compact viewports render a single column while Medium,
 * Expanded, and Desktop viewports arrange summary cards in a responsive two-column grid.
 *
 * @param spec The destination specification to render.
 * @param modifier Composable layout modifier.
 */
@Composable
public fun NavGraphPreviewScreen(spec: NavGraphPreviewSpec, modifier: Modifier = Modifier) {
  val widthClass = LocalWindowSizeClass.current.widthSizeClass
  val useTwoColumns = widthClass != WindowWidthSizeClass.Compact

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro)) {
      Text(
        text = spec.title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = "${spec.subtitle} • ${widthClass.name}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary,
      )
      Spacer(modifier = Modifier.height(MaterialTheme.spacing.micro))
    }

    if (useTwoColumns) {
      spec.cards.chunked(2).forEach { rowCards ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
          rowCards.forEach { card ->
            NavGraphPreviewCardItem(
              card = card,
              modifier = Modifier.weight(1f),
            )
          }
          if (rowCards.size == 1) {
            Box(modifier = Modifier.weight(1f))
          }
        }
      }
    } else {
      spec.cards.forEach { card ->
        NavGraphPreviewCardItem(
          card = card,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun NavGraphPreviewCardItem(card: NavGraphPreviewCard, modifier: Modifier = Modifier) {
  Card(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(MaterialTheme.spacing.small),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro),
    ) {
      Text(
        text = card.title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = card.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary,
      )
    }
  }
}
