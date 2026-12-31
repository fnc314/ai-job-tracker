package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformFileOpener
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.designsystem.LocalWindowSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.WindowWidthSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.iconSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.navigation.BackHandler
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalTopBarTitleSummarySlot
import dev.fnc314.aijobtracker.frontend.core.widgets.AppText
import dev.fnc314.aijobtracker.frontend.core.widgets.CompanyLogoImage
import dev.fnc314.aijobtracker.frontend.core.widgets.CompanyLogoSize
import dev.fnc314.aijobtracker.frontend.core.widgets.ErrorBannerWidget
import dev.fnc314.aijobtracker.frontend.core.widgets.ExpressiveWaveformIndicator
import dev.fnc314.aijobtracker.frontend.core.widgets.FitBadge
import dev.fnc314.aijobtracker.frontend.core.widgets.LoadingWidget
import dev.fnc314.aijobtracker.frontend.core.widgets.StatusBadge
import dev.fnc314.aijobtracker.frontend.core.widgets.copyableOnClick
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.component.ArtifactsList
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.component.JobApplicationDetailsSummaryMenu
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_action_copy_id_cd
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_action_go_back
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_action_show_events
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_applied_on
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_company_aliases
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_company_industry
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_company_logo_cd
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_company_profile_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_company_website
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_error_prefix
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_label_gaps
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_last_updated
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_prefix_app_url
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_prefix_compensation
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_prefix_job_url
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_prefix_location
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_section_artifacts
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_tracker_id_label
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.email_evidence_title
import org.jetbrains.compose.resources.stringResource

/**
 * Primary detail screen displaying comprehensive information about a single job application.
 *
 * Renders company profile, role metadata, compensation ranges, historical timeline events,
 * generated artifacts, and interactive actions (status transition, fit-score calibration, event creation).
 *
 * @param applicationId Unique identifier of the application record to display.
 * @param onNavigateBack Callback invoked when the user selects back navigation.
 * @param modifier Composable layout modifier.
 * @param viewModel [JobApplicationDetailViewModel] managing state and business operations.
 * @param onShowEvents Callback invoked to navigate to the event timeline.
 * @param onArtifactClick Callback invoked when an artifact item is clicked.
 * @param onCompanyClick Callback invoked with the company ID when the company profile tile is clicked.
 * @param settings Application configuration controlling formatting and density.
 */
@Composable
public fun JobApplicationDetailsScreen(
  applicationId: String,
  onNavigateBack: () -> Unit,
  viewModel: JobApplicationDetailViewModel,
  modifier: Modifier = Modifier,
  onShowEvents: () -> Unit = {},
  onArtifactClick: (TrackerArtifact) -> Unit = {},
  onCompanyClick: (String) -> Unit = {},
  settings: AppSettings = AppSettings(),
) {
  val uiState by viewModel.uiState.collectAsState()
  val titleSummarySlot = LocalTopBarTitleSummarySlot.current
  val fileOpener = remember { PlatformFileOpener() }

  LaunchedEffect(viewModel) {
    viewModel.artifactUrlsToOpen.collect(fileOpener::openUrl)
  }

  BackHandler(enabled = true) {
    onNavigateBack()
  }

  LaunchedEffect(applicationId) {
    viewModel.onIntent(JobApplicationDetailUiIntent.Load(applicationId))
  }

  // Publish summary content to the top app bar title dropdown when content is loaded
  val contentModel = (uiState as? JobApplicationDetailUiState.Content)?.model
  val currentContentModel by rememberUpdatedState(contentModel)
  SideEffect {
    if (currentContentModel != null) {
      titleSummarySlot.summary.value = { onDismiss ->
        JobApplicationDetailsSummaryMenu(
          model = currentContentModel!!,
          onDismiss = onDismiss,
        )
      }
    } else {
      titleSummarySlot.summary.value = null
    }
  }

  when (val state = uiState) {
    is JobApplicationDetailUiState.NavigateBack -> {
      LaunchedEffect(state) {
        onNavigateBack()
      }
    }

    is JobApplicationDetailUiState.Loading -> {
      LoadingWidget(modifier = modifier)
    }

    is JobApplicationDetailUiState.Error -> {
      val goBackText = stringResource(Res.string.detail_action_go_back)
      ErrorBannerWidget(
        message = stringResource(Res.string.detail_error_prefix, state.message),
        onRetry = {
          viewModel.onIntent(JobApplicationDetailUiIntent.Load(applicationId))
        },
        secondaryAction = goBackText to onNavigateBack,
        modifier = modifier.padding(MaterialTheme.spacing.medium),
      )
    }

    is JobApplicationDetailUiState.Content -> {
      JobApplicationDetailContent(
        state = state,
        onIntent = viewModel::onIntent,
        onShowEvents = onShowEvents,
        onArtifactClick = onArtifactClick,
        onCompanyClick = onCompanyClick,
        settings = settings,
        modifier = modifier,
      )
    }
  }
}

/** Stateless content layout for [JobApplicationDetailsScreen], supporting adaptive 1- and 2-column viewports. */
@Composable
internal fun JobApplicationDetailContent(
  state: JobApplicationDetailUiState.Content,
  onIntent: (JobApplicationDetailUiIntent) -> Unit,
  onShowEvents: () -> Unit,
  onArtifactClick: (TrackerArtifact) -> Unit,
  settings: AppSettings,
  modifier: Modifier = Modifier,
  onCompanyClick: (String) -> Unit = {},
) {
  val model = state.model

  val windowSizeClass = LocalWindowSizeClass.current
  val isWide = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

  Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      if (state.isUpdating) {
        ExpressiveWaveformIndicator(modifier = Modifier.fillMaxWidth())
      }

      Box(
        modifier = Modifier
          .fillMaxSize()
          .weight(1f),
      ) {
        PullToRefreshBox(
          isRefreshing = state.isRefreshing,
          onRefresh = { onIntent(JobApplicationDetailUiIntent.Refresh) },
          modifier = Modifier.fillMaxSize(),
        ) {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
          ) {
            if (isWide) {
              // 2-column layout for Medium and Expanded viewports
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .widthIn(max = MaterialTheme.componentSizes.detailMaxWidth)
                  .padding(MaterialTheme.spacing.medium)
                  .verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
                ) {
                  ApplicationSummarySection(
                    model = model,
                    onShowEvents = onShowEvents,
                  )
                  model.company?.let { CompanyProfileSection(company = it, onClick = { onCompanyClick(it.id) }) }
                  ApplicationEmailsSection(model = model)
                }

                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
                ) {
                  SectionHeader(stringResource(Res.string.detail_section_artifacts))
                  ArtifactsList(
                    artifacts = model.artifacts,
                    onArtifactClick = { artifact ->
                      onIntent(JobApplicationDetailUiIntent.OpenArtifact(artifact.id))
                      onArtifactClick(artifact)
                    },
                    settings = settings,
                    applicationId = model.id,
                  )

                  Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                }
              }
            } else {
              // 1-column layout for Compact viewports
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
              ) {
                ApplicationSummarySection(
                  model = model,
                  onShowEvents = onShowEvents,
                )
                model.company?.let { CompanyProfileSection(company = it, onClick = { onCompanyClick(it.id) }) }
                ApplicationEmailsSection(model = model)

                SectionHeader(stringResource(Res.string.detail_section_artifacts))
                ArtifactsList(
                  modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
                  artifacts = model.artifacts,
                  onArtifactClick = { artifact ->
                    onIntent(JobApplicationDetailUiIntent.OpenArtifact(artifact.id))
                    onArtifactClick(artifact)
                  },
                  settings = settings,
                  applicationId = model.id,
                )

                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
              }
            }
          }
        }
      }
    }
  }
}

/** Card section summarizing the application's role, company, status, metadata, and timeline action. */
@Composable
internal fun ApplicationSummarySection(
  model: JobApplicationDetailUiModel,
  modifier: Modifier = Modifier,
  onShowEvents: () -> Unit = {},
) {
  OutlinedCard(
    shape = MaterialTheme.shapes.medium,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.medium),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val role = model.role
        if (role != null) {
          Text(
            text = role,
            modifier = Modifier.weight(1.0F),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Spacer(modifier = Modifier.weight(1.0F))
        }
        Column(
          modifier = Modifier
            .fillMaxHeight()
            .padding(start = MaterialTheme.spacing.small),
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          StatusBadge(status = model.status, textAlign = TextAlign.End)
          model.fitScore?.let { fitScore ->
            FitBadge(score = fitScore)
          }
        }
      }
      Text(
        text = model.companyName,
        style = MaterialTheme.typography.bodyLarge,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        SelectionContainer(modifier = Modifier.weight(1.0F)) {
          Text(
            text = stringResource(Res.string.detail_tracker_id_label, model.id),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(
          imageVector = Icons.Default.ContentCopy,
          contentDescription = stringResource(Res.string.detail_action_copy_id_cd),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier
            .padding(start = MaterialTheme.spacing.small)
            .size(MaterialTheme.iconSizes.small)
            .copyableOnClick(model.id),
        )
      }

      model.formattedLocation?.let { location ->
        Text(
          text = stringResource(Res.string.detail_prefix_location, location),
          style = MaterialTheme.typography.bodyMedium,
        )
      }

      model.formattedCompensation?.let { compensation ->
        Text(
          text = stringResource(Res.string.detail_prefix_compensation, compensation),
          style = MaterialTheme.typography.bodyMedium,
        )
      }

      if (model.fitGaps.isNotEmpty()) {
        Text(
          text = stringResource(Res.string.detail_label_gaps, model.fitGaps.joinToString(", ")),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      model.jobUrl?.let { url ->
        AppText(
          text = stringResource(Res.string.detail_prefix_job_url, url),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      model.jobApplicationUrl?.let { url ->
        AppText(
          text = stringResource(Res.string.detail_prefix_app_url, url),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = MaterialTheme.spacing.small),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AppText(
          text = stringResource(Res.string.detail_last_updated, model.lastUpdatedDisplay()),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(onClick = onShowEvents) {
          Text(text = stringResource(Res.string.detail_action_show_events))
        }
      }
    }
  }
}

/** Section listing linked email evidence message IDs for [model] when present. */
@Composable
internal fun ApplicationEmailsSection(model: JobApplicationDetailUiModel, modifier: Modifier = Modifier) {
  if (model.emailMessageIds.isEmpty()) {
    return
  }
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    SectionHeader(stringResource(Res.string.email_evidence_title, model.emailMessageIds.size))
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
        model.emailMessageIds.forEach { emailId ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "• $emailId",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Surface(
              shape = MaterialTheme.shapes.extraSmall,
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Text(
                text = "EVIDENCE",
                modifier = Modifier.padding(
                  horizontal = MaterialTheme.spacing.subSmall,
                  vertical = MaterialTheme.spacing.micro,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }
  }
}

/** Card section presenting the employer profile details for [company]. */
@Composable
internal fun CompanyProfileSection(
  company: Company,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val companyInitial = company.name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()
    ?: "?"

  OutlinedCard(
    onClick = onClick,
    shape = MaterialTheme.shapes.medium,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = MaterialTheme.spacing.medium),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
      ) {
        CompanyLogoImage(
          companyName = company.name,
          logoUrl = company.logoUrl,
          fallbackLogoUrl = company.logoFallbackUrl,
          companyInitial = companyInitial,
          logoSize = CompanyLogoSize.Small,
          shape = MaterialTheme.shapes.small,
        )
        Text(
          text = stringResource(Res.string.detail_company_profile_title, company.name),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      company.website?.let { website ->
        AppText(
          text = stringResource(Res.string.detail_company_website, website),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
      company.industry?.let { industry ->
        AppText(
          text = stringResource(Res.string.detail_company_industry, industry),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
      if (company.aliases.isNotEmpty()) {
        Text(
          text = stringResource(Res.string.detail_company_aliases, company.aliases.joinToString(", ")),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

/** Styled section heading displaying [title]. */
@Composable
internal fun SectionHeader(title: String, modifier: Modifier = Modifier) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleMedium,
    modifier = modifier
      .fillMaxWidth()
      .padding(
        horizontal = MaterialTheme.spacing.medium,
        vertical = MaterialTheme.spacing.small,
      ),
    color = MaterialTheme.colorScheme.primary,
  )
}
