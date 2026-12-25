@file:OptIn(ExperimentalTime::class)

package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui

import androidx.compose.runtime.Composable
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactStorage
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifactKind
import dev.fnc314.aijobtracker.frontend.core.data.model.ApplicationChannel
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.Confidence
import dev.fnc314.aijobtracker.frontend.core.data.model.DerivedFrom
import dev.fnc314.aijobtracker.frontend.core.data.model.EventActor
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEventType
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.AdaptiveDevicePreviews
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.AppPreviewSurface
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.ThemePreviews
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.component.ArtifactsList
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.component.JobApplicationDetailsSummaryMenu
import kotlinx.collections.immutable.persistentListOf
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

private fun sampleDetailUiModel(): JobApplicationDetailUiModel = JobApplicationDetailUiModel(
  id = "zebra-technologies--principal-software-android-architect",
  companyName = "Zebra Technologies",
  role = "Principal Software Android Architect",
  status = TrackerStatus.INTERVIEW,
  statusDisplayText = "Interview",
  formattedCompensation = "$138,800 - $208,200/year",
  formattedLocation = "Holtsville, NY / Lincolnshire, IL (Hybrid)",
  channel = ApplicationChannel.WORKDAY,
  channelDisplayText = "Workday",
  fitScore = 86,
  fitScoreDisplayText = "86",
  fitGaps = persistentListOf("Applied CV / TFLite"),
  tags = persistentListOf("android", "principal", "hybrid"),
  jobUrl = "https://zebra.wd501.myworkdayjobs.com/en-US/Zebra_careers/job/" +
    "Frontline-AI--Principal-Software-Engineer_JR103007",
  jobApplicationUrl = null,
  createdAt = Instant.parse("2026-12-06T04:04:36Z"),
  updatedAt = Instant.parse("2026-12-24T23:24:00Z"),
  company = Company(
    id = "zebra-technologies",
    name = "Zebra Technologies",
    aliases = persistentListOf(),
    website = "https://www.zebra.com",
    industry = "Enterprise Hardware & Frontline AI",
    createdAt = Instant.parse("2026-12-06T04:04:36Z"),
    updatedAt = Instant.parse("2026-12-24T23:24:00Z"),
  ),
  timelineEvents = persistentListOf(
    TrackerEvent(
      id = "evt_interview",
      applicationId = "zebra-technologies--principal-software-android-architect",
      type = TrackerEventType.CORRECT_STATUS,
      statusFrom = TrackerStatus.SUBMITTED,
      statusTo = TrackerStatus.INTERVIEW,
      note = "2026-12-18 Recruiter screen (Marissa Rosner); " +
        "2026-12-21 Video interview (Dave Koch); Continuation with Tony Yang",
      emailMessageId = null,
      actor = EventActor.USER,
      derivedFrom = DerivedFrom.MANUAL,
      confidence = Confidence.HIGH,
      createdAt = Instant.parse("2026-12-24T23:24:00Z"),
    ),
  ),
  artifacts = samplePreviewArtifacts(),
  emailMessageIds = persistentListOf("1a25fbe1b0efabee"),
  submittedAt = Instant.DISTANT_FUTURE,
  submissionConfirmedAt = Instant.parse("2026-12-16T01:35:54Z"),
)

private fun samplePreviewArtifacts() = persistentListOf(
  TrackerArtifact(
    id = "art_cv",
    applicationId = "zebra-technologies--principal-software-android-architect",
    kind = TrackerArtifactKind.CV,
    filename = "main_zebra_technologies_principal_software_android_architect.pdf",
    contentType = "application/pdf",
    size = 97_155L,
    sha256 = null,
    storage = ArtifactStorage(
      bucket = "dev-fnc314-ai-job-tracker-artifacts",
      path = "artifacts/zebra-technologies--principal-software-android-architect/main.pdf",
    ),
    localPath = null,
    content = null,
    externalUrl = null,
    createdAt = Instant.parse("2026-12-08T12:54:00Z"),
  ),
  TrackerArtifact(
    id = "art_outcome",
    applicationId = "zebra-technologies--principal-software-android-architect",
    kind = TrackerArtifactKind.OUTCOME,
    filename = "outcome.md",
    contentType = "text/markdown",
    size = 7_195L,
    sha256 = null,
    storage = ArtifactStorage(
      bucket = "dev-fnc314-ai-job-tracker-artifacts",
      path = "artifacts/zebra-technologies--principal-software-android-architect/outcome.md",
    ),
    localPath = null,
    content = null,
    externalUrl = null,
    createdAt = Instant.parse("2026-12-24T23:32:00Z"),
  ),
)

/** Adaptive multi-device preview for [JobApplicationDetailContent] across Phone, Foldable, Tablet, and Desktop/Web. */
@AdaptiveDevicePreviews
@Composable
internal fun JobApplicationDetailsContentPreview() {
  AppPreviewSurface {
    JobApplicationDetailContent(
      state = JobApplicationDetailUiState.Content(
        model = sampleDetailUiModel(),
        isUpdating = false,
      ),
      onIntent = {},
      onShowEvents = {},
      onArtifactClick = {},
      settings = AppSettings(),
    )
  }
}

/** Light and Dark theme preview for [JobApplicationDetailsSummaryMenu]. */
@ThemePreviews
@Composable
internal fun JobApplicationDetailsSummaryMenuPreview() {
  AppPreviewSurface {
    JobApplicationDetailsSummaryMenu(
      model = sampleDetailUiModel(),
      onDismiss = {},
    )
  }
}

/** Light and Dark theme preview for [ArtifactsList]. */
@ThemePreviews
@Composable
internal fun ArtifactsListPreview() {
  AppPreviewSurface {
    ArtifactsList(
      artifacts = sampleDetailUiModel().artifacts,
      onArtifactClick = {},
      applicationId = sampleDetailUiModel().id,
    )
  }
}
