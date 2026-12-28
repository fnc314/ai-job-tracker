package dev.fnc314.aijobtracker.frontend.apps.android.navgraph

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.github.skydoves.navgraph.annotations.NavDestination
import com.github.skydoves.navgraph.annotations.NavEdge
import com.github.skydoves.navgraph.annotations.NavPreview

/**
 * Navigation graph representation for the AI Apply assistant destination.
 */
@NavEdge(to = JobApplicationListKey::class, label = "Save & Return")
@NavDestination(route = AiApplyKey::class)
@Composable
public fun AiApplyNavScreen() {
  NavScreenContainer(
    title = "AI Apply Assistant",
    subtitle = "Evaluate fit and tailor application",
  ) {
    NavCard(title = "Job URL Input", subtitle = "https://careers.google.com/jobs/...")
    NavCard(title = "Deterministic + AI Rank", subtitle = "Target Match: 91/100 (Strong Fit)")
    NavCard(title = "Action", subtitle = "Draft Tailored CV & Cover Letter")
  }
}

/** Navigation preview for [AiApplyNavScreen]. */
@NavPreview(route = AiApplyKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun AiApplyPreview() {
  AppNavPreviewTheme { AiApplyNavScreen() }
}

/**
 * Navigation graph representation for the manual job application creation destination.
 */
@NavEdge(to = JobApplicationListKey::class, label = "Saved")
@NavDestination(route = AddJobApplicationKey::class)
@Composable
public fun AddJobApplicationNavScreen() {
  NavScreenContainer(title = "New Application", subtitle = "Direct / Manual Ingestion") {
    NavCard(title = "Role Title", subtitle = "e.g. Principal Android Engineer")
    NavCard(title = "Company", subtitle = "e.g. Acme Corp")
    NavCard(title = "Initial Status", subtitle = "Lead / Sourced")
  }
}

/** Navigation preview for [AddJobApplicationNavScreen]. */
@NavPreview(route = AddJobApplicationKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun AddJobApplicationPreview() {
  AppNavPreviewTheme { AddJobApplicationNavScreen() }
}

/**
 * Navigation graph representation for the generated CV/cover letter preview destination.
 */
@NavDestination(route = ArtifactPreviewKey::class)
@Composable
public fun ArtifactPreviewNavScreen() {
  NavScreenContainer(title = "Artifact Previewer", subtitle = "LaTeX CV Rendering") {
    NavCard(title = "Franco N. Colaizzi — CV", subtitle = "Compiled via tectonic/pdflatex")
    NavCard(title = "Page 1 of 2", subtitle = "Verified ATS parseable • Zero orphans")
  }
}

/** Navigation preview for [ArtifactPreviewNavScreen]. */
@NavPreview(route = ArtifactPreviewKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun ArtifactPreview() {
  AppNavPreviewTheme { ArtifactPreviewNavScreen() }
}

/**
 * Navigation graph representation for staged tracker proposals and edits destination.
 */
@NavEdge(to = JobApplicationListKey::class, label = "Approved / Dismissed")
@NavDestination(route = TrackerEditsKey::class)
@Composable
public fun TrackerEditsNavScreen() {
  NavScreenContainer(title = "Staged Proposals & Edits", subtitle = "Email sweep discoveries") {
    NavCard(title = "Proposal: Move Stripe to Interviewing", subtitle = "Confidence: 96%")
    NavCard(title = "Actions", subtitle = "Approve • Edit • Reject")
  }
}

/** Navigation preview for [TrackerEditsNavScreen]. */
@NavPreview(route = TrackerEditsKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun TrackerEditsPreview() {
  AppNavPreviewTheme { TrackerEditsNavScreen() }
}

/**
 * Navigation graph representation for application settings and remote sync destination.
 */
@NavEdge(to = SignInKey::class, label = "Sign Out")
@NavDestination(route = SettingsKey::class)
@Composable
public fun SettingsNavScreen() {
  NavScreenContainer(title = "Settings", subtitle = "Configuration & Remote Sync") {
    NavCard(title = "Sync Backend", subtitle = "Google Cloud Run (ai-job-tracker)")
    NavCard(title = "Push Notifications", subtitle = "FCM Device Token Registered")
    NavCard(title = "Account", subtitle = "fnc314@gmail.com (Connected)")
  }
}

/** Navigation preview for [SettingsNavScreen]. */
@NavPreview(route = SettingsKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun SettingsPreview() {
  AppNavPreviewTheme { SettingsNavScreen() }
}

/**
 * Navigation graph representation for the authentication / sign-in destination.
 */
@NavEdge(to = JobApplicationListKey::class, label = "Authenticated")
@NavDestination(route = SignInKey::class)
@Composable
public fun SignInNavScreen() {
  NavScreenContainer(title = "Sign In", subtitle = "AI Job Search & Application OS") {
    NavCard(title = "Google Provider", subtitle = "Sign in with Google Account")
    NavCard(title = "Local Master Vault", subtitle = "Encrypted Keychain / Biometric Auth")
  }
}

/** Navigation preview for [SignInNavScreen]. */
@NavPreview(route = SignInKey::class, primary = true)
@Preview(showBackground = true)
@Composable
internal fun SignInPreview() {
  AppNavPreviewTheme { SignInNavScreen() }
}
