package dev.fnc314.aijobtracker.frontend.apps.android.navgraph

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.tooling.preview.Preview
import com.github.skydoves.navgraph.annotations.NavDestination
import com.github.skydoves.navgraph.annotations.NavEdge
import com.github.skydoves.navgraph.annotations.NavPreview
import dev.fnc314.aijobtracker.frontend.core.designsystem.JobTrackerTheme
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing

/**
 * Deterministic preview theme wrapping [JobTrackerTheme] for Android navigation graph previews.
 *
 * @param content Preview composable content rendered inside the theme.
 */
@Composable
public fun AppNavPreviewTheme(content: @Composable () -> Unit) {
  JobTrackerTheme(darkTheme = false, content = content)
}

/**
 * Navigation graph representation for the root job applications list destination.
 */
@NavEdge(to = JobApplicationDetailsKey::class, label = "View Details")
@NavEdge(to = AddJobApplicationKey::class, label = "Add Lead / Job")
@NavEdge(to = AiApplyKey::class, label = "AI Fast Apply")
@NavEdge(to = CompaniesListKey::class, label = "Companies")
@NavEdge(to = ScrapeKey::class, label = "Scrape")
@NavEdge(to = SettingsKey::class, label = "Settings")
@NavDestination(route = JobApplicationListKey::class)
@Composable
public fun JobApplicationListNavScreen() {
  NavScreenContainer(title = "Job Applications", subtitle = "12 active tracks") {
    NavCard(title = "Senior Android Engineer", subtitle = "Google • Interviewing (Score: 88)")
    NavCard(title = "Staff Mobile Architect", subtitle = "Stripe • Submitted (Score: 92)")
    NavCard(title = "Principal Android Lead", subtitle = "Block • In Draft (Score: 85)")
  }
}

/** Navigation preview for [JobApplicationListNavScreen]. */
@NavPreview(route = JobApplicationListKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun JobApplicationListPreview() {
  AppNavPreviewTheme { JobApplicationListNavScreen() }
}

/**
 * Navigation graph representation for the job application details destination.
 */
@NavEdge(to = ArtifactPreviewKey::class, label = "Preview CV / Letter")
@NavEdge(to = TrackerEditsKey::class, label = "Edit Application")
@NavDestination(route = JobApplicationDetailsKey::class)
@Composable
public fun JobApplicationDetailsNavScreen() {
  NavScreenContainer(
    title = "Application Details",
    subtitle = "Google — Senior Android Engineer",
  ) {
    NavCard(title = "Status: Interviewing", subtitle = "Last updated: Today")
    NavCard(title = "Tailored Documents", subtitle = "CV (v3.4.0) • Cover Letter")
    NavCard(title = "Compensation & Notes", subtitle = "$210,000 - $240,000 • Remote (US)")
  }
}

/** Navigation preview for [JobApplicationDetailsNavScreen]. */
@NavPreview(route = JobApplicationDetailsKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun JobApplicationDetailsPreview() {
  AppNavPreviewTheme { JobApplicationDetailsNavScreen() }
}

/**
 * Navigation graph representation for the target companies list destination.
 */
@NavEdge(to = CompanyDetailsKey::class, label = "Company Profile")
@NavDestination(route = CompaniesListKey::class)
@Composable
public fun CompaniesListNavScreen() {
  NavScreenContainer(
    title = "Target Companies",
    subtitle = "24 tracked enterprise organizations",
  ) {
    NavCard(title = "Google", subtitle = "3 Active Applications • Mountain View, CA")
    NavCard(title = "Stripe", subtitle = "1 Active Application • South San Francisco, CA")
    NavCard(title = "PNC Financial Services", subtitle = "Former Client • Pittsburgh, PA")
  }
}

/** Navigation preview for [CompaniesListNavScreen]. */
@NavPreview(route = CompaniesListKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun CompaniesListPreview() {
  AppNavPreviewTheme { CompaniesListNavScreen() }
}

/**
 * Navigation graph representation for the company dossier details destination.
 */
@NavEdge(to = JobApplicationDetailsKey::class, label = "Application")
@NavDestination(route = CompanyDetailsKey::class)
@Composable
public fun CompanyDetailsNavScreen() {
  NavScreenContainer(title = "Company Dossier", subtitle = "Google (Alphabet Inc.)") {
    NavCard(title = "Engineering Metrics", subtitle = "Tech Stack: Kotlin, Compose, Android OS")
    NavCard(title = "Active Pipeline", subtitle = "Senior Android Engineer (Stage 3)")
  }
}

/** Navigation preview for [CompanyDetailsNavScreen]. */
@NavPreview(route = CompanyDetailsKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun CompanyDetailsPreview() {
  AppNavPreviewTheme { CompanyDetailsNavScreen() }
}

/**
 * Standard vertical container displaying a screen header and preview cards for nav graph destinations.
 */
@Composable
internal fun NavScreenContainer(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .padding(MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    NavHeader(title = title, subtitle = subtitle)
    content()
  }
}

@Composable
private fun NavHeader(title: String, subtitle: String) {
  Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro)) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.secondary,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.micro))
  }
}

/**
 * Styled summary card rendered inside navigation graph destination previews.
 */
@Composable
internal fun NavCard(title: String, subtitle: String) {
  Card(
    modifier = Modifier.fillMaxWidth(),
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
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary,
      )
    }
  }
}
