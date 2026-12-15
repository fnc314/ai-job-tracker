package dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactStorage
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactsRepository
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifactKind
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.repository.DocumentsViewerRepository
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.ArtifactContent
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.LoadArtifactContentUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class LoadArtifactContentUseCaseImplTest {
  @Test
  fun `given pdf storage when loading content then return exact binary bytes`() = runTest {
    val expectedBytes = byteArrayOf(0, -1, 0x7f, -128, 0x01)
    val artifact = artifact(
      filename = "resume.pdf",
      contentType = "application/octet-stream",
      storage = ArtifactStorage(bucket = "assets-bucket", path = "artifacts/resume.pdf"),
    )
    val contentRepository = FakeDocumentsViewerRepository(binaryResponse = expectedBytes)
    val useCase = LoadArtifactContentUseCaseImpl(FakeArtifactsRepository(artifact), contentRepository)

    val result = useCase(LoadArtifactContentUseCase.Params("application-id", artifact.id))

    assertEquals("gs://assets-bucket/artifacts/resume.pdf", contentRepository.requestedBytesUrl)
    assertContentEquals(expectedBytes, (result as ArtifactContent.Binary).bytes)
  }

  @Test
  fun `given pdf mime type when loading content then return binary bytes`() = runTest {
    val expectedBytes = byteArrayOf(37, 80, 68, 70, 0, -1)
    val artifact = artifact(
      filename = "resume.data",
      contentType = "application/pdf",
      externalUrl = "https://files.test/resume",
    )
    val contentRepository = FakeDocumentsViewerRepository(binaryResponse = expectedBytes)
    val useCase = LoadArtifactContentUseCaseImpl(FakeArtifactsRepository(artifact), contentRepository)

    val result = useCase(LoadArtifactContentUseCase.Params("application-id", artifact.id))

    assertContentEquals(expectedBytes, (result as ArtifactContent.Binary).bytes)
  }

  @Test
  fun `given inline markdown when loading content then return text without fetching`() = runTest {
    val markdown = "# Experience\n\n- Kotlin"
    val artifact = artifact(filename = "resume.md", content = markdown)
    val contentRepository = FakeDocumentsViewerRepository()
    val useCase = LoadArtifactContentUseCaseImpl(FakeArtifactsRepository(artifact), contentRepository)

    val result = useCase(LoadArtifactContentUseCase.Params("application-id", artifact.id))

    assertEquals(ArtifactContent.Text(markdown), result)
    assertEquals(null, contentRepository.requestedTextUrl)
  }

  private fun artifact(
    filename: String,
    contentType: String? = null,
    content: String? = null,
    storage: ArtifactStorage? = null,
    externalUrl: String? = null,
  ): TrackerArtifact = TrackerArtifact(
    id = "artifact-id",
    applicationId = "application-id",
    kind = TrackerArtifactKind.CV,
    filename = filename,
    contentType = contentType,
    size = null,
    sha256 = null,
    storage = storage,
    localPath = null,
    content = content,
    externalUrl = externalUrl,
    createdAt = null,
  )

  private class FakeArtifactsRepository(private val artifact: TrackerArtifact) : ArtifactsRepository {
    override suspend fun getArtifacts(applicationId: String): List<TrackerArtifact> = listOf(artifact)

    override suspend fun getArtifact(applicationId: String, artifactId: String): TrackerArtifact? =
      artifact.takeIf { it.applicationId == applicationId && it.id == artifactId }
  }

  private class FakeDocumentsViewerRepository(
    private val textResponse: String? = null,
    private val binaryResponse: ByteArray? = null,
  ) : DocumentsViewerRepository {
    var requestedTextUrl: String? = null
      private set
    var requestedBytesUrl: String? = null
      private set

    override suspend fun fetchText(url: String): String? {
      requestedTextUrl = url
      return textResponse
    }

    override suspend fun fetchBytes(url: String): ByteArray? {
      requestedBytesUrl = url
      return binaryResponse
    }
  }
}
