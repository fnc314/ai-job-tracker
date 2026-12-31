package dev.fnc314.aijobtracker.frontend.core.artifacts.factory

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactStorage
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifactKind
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Factory object for constructing [TrackerArtifact] instances.
 * Moved from [dev.fnc314.aijobtracker.frontend.core.data.factory.Factory] to avoid circular dependencies.
 */
public object ArtifactFactory {

  /**
   * Parses a Google Cloud Storage URI into its bucket and object path.
   *
   * @param uri URI in the form `gs://bucket/object/path`.
   * @return The bucket and object path, or `null` when the URI is malformed or not a GCS URI.
   */
  public fun parseStorageUrl(uri: String): ArtifactStorage? {
    if (!uri.startsWith("gs://")) {
      return null
    }
    val location = uri.removePrefix("gs://")
    val separator = location.indexOf('/')
    if (separator <= 0 || separator == location.lastIndex) {
      return null
    }
    return ArtifactStorage(
      bucket = location.substring(0, separator),
      path = location.substring(separator + 1),
    )
  }

  /**
   * Constructs a new [TrackerArtifact] instance.
   *
   * @param id Unique artifact identifier.
   * @param applicationId Associated application slug.
   * @param kind Functional artifact classification [TrackerArtifactKind]. Defaults to [TrackerArtifactKind.UNSPECIFIED].
   * @param filename Document filename with extension.
   * @param contentType MIME content type.
   * @param size Size in bytes.
   * @param sha256 Content hash.
   * @param storage Cloud Storage bucket coordinates [ArtifactStorage].
   * @param localPath Local filesystem path.
   * @param content Inline text content for small text-based artifacts.
   * @param externalUrl Remote access URL.
   * @param createdAt Creation timestamp. Defaults to [Clock.System.now].
   * @return A constructed [TrackerArtifact] instance.
   */
  public fun createTrackerArtifact(
    id: String,
    applicationId: String,
    kind: TrackerArtifactKind = TrackerArtifactKind.UNSPECIFIED,
    filename: String,
    contentType: String? = null,
    size: Long? = null,
    sha256: String? = null,
    storage: ArtifactStorage? = null,
    localPath: String? = null,
    content: String? = null,
    externalUrl: String? = null,
    createdAt: Instant? = Clock.System.now(),
  ): TrackerArtifact = TrackerArtifact(
    id = id,
    applicationId = applicationId,
    kind = kind,
    filename = filename,
    contentType = contentType,
    size = size,
    sha256 = sha256,
    storage = storage,
    localPath = localPath,
    content = content,
    externalUrl = externalUrl,
    createdAt = createdAt,
  )
}
