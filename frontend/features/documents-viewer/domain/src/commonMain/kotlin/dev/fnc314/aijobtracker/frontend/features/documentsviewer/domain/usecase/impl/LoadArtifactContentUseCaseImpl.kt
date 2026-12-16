package dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactsRepository
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformFileReader
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.repository.DocumentsViewerRepository
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.ArtifactContent
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.LoadArtifactContentUseCase

/** Default [LoadArtifactContentUseCase] implementation resolving inline, remote, or local artifact content. */
internal class LoadArtifactContentUseCaseImpl(
  private val artifactsRepository: ArtifactsRepository,
  private val contentRepository: DocumentsViewerRepository,
) : LoadArtifactContentUseCase {

  override suspend fun invoke(params: LoadArtifactContentUseCase.Params): ArtifactContent {
    val artifact = artifactsRepository.getArtifact(params.applicationId, params.artifactId)
      ?: error("Artifact not found: ${params.artifactId}")

    val isPdf = artifact.filename.endsWith(".pdf", ignoreCase = true) ||
      artifact.contentType?.contains("pdf", ignoreCase = true) == true
    val storage = artifact.storage
    val externalUrl = artifact.externalUrl

    if (isPdf) {
      val bytes = externalUrl?.let { contentRepository.fetchBytes(it) }
        ?: storage?.let { contentRepository.fetchBytes("gs://${it.bucket}/${it.path}") }
        ?: artifact.localPath?.let(PlatformFileReader::readBytes)

      return bytes?.let(ArtifactContent::Binary)
        ?: error("No content available for artifact: ${artifact.filename}")
    }

    val text = artifact.content
      ?: externalUrl?.let { contentRepository.fetchText(it) }
      ?: storage?.let { contentRepository.fetchText("gs://${it.bucket}/${it.path}") }
      ?: artifact.localPath?.let(PlatformFileReader::readText)

    return text?.let(ArtifactContent::Text)
      ?: error("No content available for artifact: ${artifact.filename}")
  }
}
