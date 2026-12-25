package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformFileOpener
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.iconSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_action_open
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_action_preview
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_empty
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_item_cd
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_item_subtitle
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_size_bytes
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_size_kb
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_size_mb
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_source_cloud
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_source_doc
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_source_local
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.artifacts_source_remote
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Displays a list of viewable [artifacts] for an application with internal preview and external open actions. */
@Composable
internal fun ArtifactsList(
  artifacts: ImmutableList<TrackerArtifact>,
  onArtifactClick: (TrackerArtifact) -> Unit,
  modifier: Modifier = Modifier,
  settings: AppSettings = AppSettings(),
  fileOpener: PlatformFileOpener = remember { PlatformFileOpener() },
  applicationId: String = "",
) {
  val navigator = LocalAppNavigator.current
  val visibleArtifacts = remember(artifacts) {
    artifacts.filterNot {
      it.filename.endsWith(".tex", ignoreCase = true) ||
        it.contentType?.contains("x-tex", ignoreCase = true) == true
    }
  }

  if (visibleArtifacts.isEmpty()) {
    Box(
      modifier = modifier
        .fillMaxWidth()
        .padding(MaterialTheme.spacing.medium),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = stringResource(Res.string.artifacts_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    return
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    visibleArtifacts.forEach { artifact ->
      val isCloudArtifact = artifact.storage != null || artifact.externalUrl?.startsWith("gs://") == true
      val isPdf = artifact.filename.endsWith(".pdf", ignoreCase = true) ||
        artifact.contentType?.contains("pdf", ignoreCase = true) == true
      val isMd = artifact.filename.endsWith(".md", ignoreCase = true) ||
        artifact.contentType?.contains("text", ignoreCase = true) == true
      ArtifactItem(
        artifact = artifact,
        onClick = {
          when {
            isCloudArtifact && isPdf -> {
              navigator.navigate(DocumentViewerRoute(applicationId, artifact.id))
            }

            isCloudArtifact && isMd && settings.renderMarkdownInternally -> {
              navigator.navigate(DocumentViewerRoute(applicationId, artifact.id))
            }

            isCloudArtifact -> {
              onArtifactClick(artifact)
            }

            isPdf -> {
              val target = artifact.localPath
                ?: artifact.externalUrl
                ?: ""
              if (target.isNotEmpty()) {
                fileOpener.openPdf(target)
              }
              onArtifactClick(artifact)
            }

            isMd -> {
              if (settings.renderMarkdownInternally) {
                navigator.navigate(DocumentViewerRoute(applicationId, artifact.id))
              } else {
                val target = artifact.localPath
                  ?: artifact.externalUrl
                  ?: ""
                if (target.isNotEmpty()) {
                  fileOpener.openFile(target)
                }
                onArtifactClick(artifact)
              }
            }

            else -> {
              val target = artifact.externalUrl
                ?: artifact.localPath
                ?: ""
              if (target.isNotEmpty()) {
                fileOpener.openUrl(target)
              }
              onArtifactClick(artifact)
            }
          }
        },
        settings = settings,
        onViewInternal = {
          navigator.navigate(DocumentViewerRoute(applicationId, artifact.id))
        },
        onOpenExternal = {
          val httpUrl = artifact.externalUrl?.takeIf {
            it.startsWith("http://") || it.startsWith("https://")
          }
          when {
            httpUrl != null -> {
              fileOpener.openUrl(httpUrl)
            }

            isCloudArtifact && (isPdf || isMd) -> {
              navigator.navigate(DocumentViewerRoute(applicationId, artifact.id))
            }

            isCloudArtifact -> {
              onArtifactClick(artifact)
            }

            else -> {
              val target = artifact.localPath
                ?: artifact.externalUrl
                ?: ""
              if (target.isNotEmpty()) {
                if (isPdf) {
                  fileOpener.openPdf(target)
                } else {
                  fileOpener.openFile(target)
                }
              }
            }
          }
        },
      )
    }
  }
}

/** Renders a single card row for [artifact] with file metadata and preview/open controls. */
@Composable
internal fun ArtifactItem(
  artifact: TrackerArtifact,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  settings: AppSettings = AppSettings(),
  onViewInternal: () -> Unit = {},
  onOpenExternal: () -> Unit = {},
) {
  val kindLabel = artifact.kind.displayName()
  val isPdf = artifact.filename.endsWith(".pdf", ignoreCase = true) ||
    artifact.contentType?.contains("pdf", ignoreCase = true) == true
  val isMd = artifact.filename.endsWith(".md", ignoreCase = true)

  val sourceLabel = when {
    artifact.storage != null -> stringResource(Res.string.artifacts_source_cloud)
    artifact.localPath != null -> stringResource(Res.string.artifacts_source_local)
    artifact.externalUrl != null -> stringResource(Res.string.artifacts_source_remote)
    else -> stringResource(Res.string.artifacts_source_doc)
  }
  val artifactCd: String = stringResource(Res.string.artifacts_item_cd, kindLabel, artifact.filename, sourceLabel)

  OutlinedCard(
    shape = MaterialTheme.shapes.medium,
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .semantics {
        contentDescription = artifactCd
      },
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(MaterialTheme.spacing.medium),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Icon
      Surface(
        shape = MaterialTheme.shapes.small,
        color = when {
          isPdf -> MaterialTheme.colorScheme.errorContainer
          isMd -> MaterialTheme.colorScheme.primaryContainer
          else -> MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = Modifier.size(MaterialTheme.componentSizes.actionTargetSize),
      ) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = when {
              isPdf -> Icons.Default.Info
              isMd -> Icons.Default.Edit
              else -> Icons.Default.Info
            },
            contentDescription = null,
            tint = when {
              isPdf -> MaterialTheme.colorScheme.onErrorContainer
              isMd -> MaterialTheme.colorScheme.onPrimaryContainer
              else -> MaterialTheme.colorScheme.onSecondaryContainer
            },
            modifier = Modifier.size(MaterialTheme.iconSizes.default),
          )
        }
      }

      // File Information
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro),
      ) {
        Text(
          text = artifact.filename,
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          text = stringResource(Res.string.artifacts_item_subtitle, kindLabel, sourceLabel),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        artifact.size?.let { size ->
          Text(
            text = formatSize(size),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
          )
        }
      }

      // Action Buttons / Direct links
      if (isMd && settings.renderMarkdownInternally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          FilledTonalButton(
            onClick = onViewInternal,
            contentPadding = PaddingValues(
              horizontal = MaterialTheme.spacing.small,
              vertical = MaterialTheme.spacing.extraSmall,
            ),
            shape = MaterialTheme.shapes.small,
          ) {
            Icon(
              imageVector = Icons.Default.Search,
              contentDescription = null,
              modifier = Modifier.size(MaterialTheme.iconSizes.small),
            )
            Spacer(modifier = Modifier.width(MaterialTheme.spacing.extraSmall))
            Text(stringResource(Res.string.artifacts_action_preview), style = MaterialTheme.typography.labelSmall)
          }
          IconButton(onClick = onOpenExternal) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ExitToApp,
              contentDescription = stringResource(Res.string.artifacts_action_open),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(MaterialTheme.iconSizes.standard),
            )
          }
        }
      } else {
        IconButton(onClick = onOpenExternal) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
            contentDescription = stringResource(Res.string.artifacts_action_open),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(MaterialTheme.iconSizes.standard),
          )
        }
      }
    }
  }
}

@Composable
private fun formatSize(size: Long): String = when {
  size >= 1_000_000 -> stringResource(Res.string.artifacts_size_mb, size / 1_000_000)
  size >= 1_000 -> stringResource(Res.string.artifacts_size_kb, size / 1_000)
  else -> stringResource(Res.string.artifacts_size_bytes, size)
}
