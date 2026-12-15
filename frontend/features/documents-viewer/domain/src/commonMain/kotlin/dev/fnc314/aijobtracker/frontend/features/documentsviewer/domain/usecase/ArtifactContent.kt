package dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase

/**
 * Content loaded for an artifact, kept as text or raw bytes according to its format.
 */
public sealed interface ArtifactContent {
  /**
   * Text content that can be rendered as Markdown.
   *
   * @property text The unmodified text loaded for the artifact.
   */
  public data class Text(public val text: String) : ArtifactContent

  /**
   * Binary content that must not be decoded as text.
   *
   * @property bytes The raw file contents.
   */
  public data class Binary(public val bytes: ByteArray) : ArtifactContent
}
