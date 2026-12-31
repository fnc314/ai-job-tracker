package dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactsRepository
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformFileSaver
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalTopBarActionsSlot
import dev.fnc314.aijobtracker.frontend.core.widgets.PdfViewer
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.ArtifactContent
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.LoadArtifactContentUseCase
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_action_save
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_error_fetch
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_error_no_content
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_error_not_found
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_loading
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_save_error
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_save_success
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private fun mapLoadErrorRes(e: Throwable): StringResource = when {
  e.message?.contains("not found", ignoreCase = true) == true -> {
    Res.string.artifact_previewer_error_not_found
  }

  e.message?.contains("No content", ignoreCase = true) == true -> {
    Res.string.artifact_previewer_error_no_content
  }

  else -> {
    Res.string.artifact_previewer_error_fetch
  }
}

/**
 * Full-page immersive Markdown preview screen.
 *
 * Loads artifact metadata and content, and displays the Markdown content
 * with font-scaled typography mapped to [MaterialTheme.typography].
 *
 * The TopAppBar (back button, title, save icon) is rendered by the app-level
 * `AppScaffold`; this screen contributes the save action via [LocalTopBarActionsSlot].
 *
 * @param applicationId Application identifier for loading the artifact.
 * @param artifactId Artifact identifier for loading the content.
 * @param loadContent Use case for loading artifact content.
 * @param artifactsRepo Repository for resolving artifact metadata.
 * @param modifier Composable layout modifier.
 */
@Composable
public fun DocumentViewerScreen(
  applicationId: String,
  artifactId: String,
  loadContent: LoadArtifactContentUseCase,
  artifactsRepo: ArtifactsRepository,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var artifact by remember { mutableStateOf<TrackerArtifact?>(null) }
  var content by remember { mutableStateOf<ArtifactContent?>(null) }
  var errorRes by remember { mutableStateOf<StringResource?>(null) }
  var isLoading by remember { mutableStateOf(true) }

  LaunchedEffect(applicationId, artifactId) {
    try {
      AppLogger.d("AIJT:DocumentViewer") { "Loading app=$applicationId artifact=$artifactId" }
      artifact = artifactsRepo.getArtifact(applicationId, artifactId)
      if (artifact == null) {
        AppLogger.w("AIJT:DocumentViewer") { "Artifact not found app=$applicationId artifact=$artifactId" }
        errorRes = Res.string.artifact_previewer_error_not_found
      } else {
        content =
          loadContent.invoke(
            LoadArtifactContentUseCase.Params(applicationId, artifactId),
          )
        AppLogger.d(
          "AIJT:DocumentViewer",
        ) { "Loaded artifact=$artifactId type=${content?.let { it::class.simpleName }}" }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: IOException) {
      AppLogger.e("AIJT:DocumentViewer", e) { "IO failure loading artifact=$artifactId" }
      errorRes = mapLoadErrorRes(e)
    } catch (e: IllegalStateException) {
      AppLogger.e("AIJT:DocumentViewer", e) { "State failure loading artifact=$artifactId" }
      errorRes = mapLoadErrorRes(e)
    } finally {
      isLoading = false
    }
  }

  val filename = artifact?.filename ?: ""
  val actionSlot = LocalTopBarActionsSlot.current
  val currentText by rememberUpdatedState((content as? ArtifactContent.Text)?.text)
  val currentFilename by rememberUpdatedState(filename)
  val saveCd = stringResource(Res.string.artifact_previewer_action_save)
  val saveSuccessMsg = stringResource(Res.string.artifact_previewer_save_success)
  val saveErrorMsg = stringResource(Res.string.artifact_previewer_save_error)

  // Contribute save action to the shared TopAppBar via SideEffect to avoid
  // concurrent state modifications during composition.
  SideEffect {
    if (currentText != null) {
      actionSlot.render.value = {
        IconButton(
          onClick = {
            currentText?.let { text ->
              scope.launch {
                val result =
                  PlatformFileSaver.saveText(
                    content = text,
                    filename = currentFilename,
                  )
                val message = if (result.isSuccess) {
                  saveSuccessMsg
                } else {
                  saveErrorMsg
                }
                snackbarHostState.showSnackbar(message)
              }
            }
          },
          modifier = Modifier.semantics { contentDescription = saveCd },
        ) {
          Icon(
            imageVector = Icons.Filled.Save,
            contentDescription = saveCd,
          )
        }
      }
    } else {
      actionSlot.render.value = {}
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
  ) {
    when {
      isLoading -> {
        val loadingCd = stringResource(Res.string.artifact_previewer_loading)
        CircularProgressIndicator(
          modifier =
          Modifier
            .align(Alignment.Center)
            .semantics { contentDescription = loadingCd },
        )
      }

      errorRes != null -> {
        Text(
          text = stringResource(errorRes!!),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.error,
          modifier =
          Modifier
            .align(Alignment.Center)
            .padding(MaterialTheme.spacing.medium),
        )
      }

      content != null -> {
        when (val artifactContent = requireNotNull(content)) {
          is ArtifactContent.Binary -> {
            PdfViewer(
              documentBytes = artifactContent.bytes,
              modifier = Modifier.fillMaxSize(),
            )
          }

          is ArtifactContent.Text -> {
            Surface(
              modifier = Modifier.fillMaxSize(),
            ) {
              val displayContent =
                if (
                  filename.endsWith(".tex", ignoreCase = true) &&
                  !artifactContent.text.trimStart().startsWith("```")
                ) {
                  "```latex\n${artifactContent.text}\n```"
                } else {
                  artifactContent.text
                }
              SelectionContainer {
                Markdown(
                  content = displayContent,
                  colors = markdownColor(),
                  typography =
                  markdownTypography(
                    h1 = MaterialTheme.typography.headlineSmall,
                    h2 = MaterialTheme.typography.titleLarge,
                    h3 = MaterialTheme.typography.titleMedium,
                    h4 = MaterialTheme.typography.titleSmall,
                    h5 = MaterialTheme.typography.bodyLarge,
                    h6 = MaterialTheme.typography.bodyMedium,
                    paragraph = MaterialTheme.typography.bodyLarge,
                    code = MaterialTheme.typography.bodyMedium,
                    inlineCode = MaterialTheme.typography.bodyMedium,
                    quote = MaterialTheme.typography.bodyMedium,
                    ordered = MaterialTheme.typography.bodyLarge,
                    bullet = MaterialTheme.typography.bodyLarge,
                    list = MaterialTheme.typography.bodyLarge,
                    textLink =
                    TextLinkStyles(
                      style =
                      MaterialTheme.typography.bodyLarge
                        .copy(
                          color = MaterialTheme.colorScheme.primary,
                          fontWeight = FontWeight.Bold,
                          textDecoration = TextDecoration.Underline,
                        ).toSpanStyle(),
                    ),
                    table = MaterialTheme.typography.bodyMedium,
                    alertTitle = MaterialTheme.typography.bodyLarge,
                  ),
                  modifier =
                  Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(MaterialTheme.spacing.medium),
                )
              }
            }
          }
        }
      }
    }
  }
}
