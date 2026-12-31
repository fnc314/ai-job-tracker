package dev.fnc314.aijobtracker.records.parser

import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest

/**
 * Metadata for a file artifact (hash, size, content type).
 *
 * @property filename Base filename of the artifact (e.g. `resume.pdf`).
 * @property contentType MIME content type string.
 * @property size File size in bytes.
 * @property sha256 Hex-encoded SHA-256 digest of file contents.
 */
@Serializable
public data class ArtifactMetadata(
  /** Base filename of the artifact (e.g. `resume.pdf`). */
  public val filename: String,
  /** MIME content type string. */
  public val contentType: String,
  /** File size in bytes. */
  public val size: Long,
  /** Hex-encoded SHA-256 digest of file contents. */
  public val sha256: String,
)

/**
 * Storage location for an artifact blob.
 *
 * @property bucket Cloud storage bucket identifier.
 * @property path Path within bucket leading to the blob artifact.
 */
@Serializable
public data class ArtifactStorage(
  /** Cloud storage bucket identifier. */
  public val bucket: String,
  /** Path within bucket leading to the blob artifact. */
  public val path: String,
)

/**
 * Exception thrown when artifact operations fail.
 */
public class ArtifactError(message: String) : RuntimeException(message)

/**
 * Thrown when an operation attempts to modify, regenerate, overwrite, or regress
 * an application whose HR-visible submission packet has been locked at `SUBMITTED`.
 */
public class SubmissionImmutableException(message: String) : IllegalStateException(message)

/**
 * Artifact metadata utilities mirroring Python `artifacts.py`.
 *
 * Handles file hashing, content type detection, and GCS path construction.
 */
public object ArtifactUtils {
  private const val CHUNK_SIZE: Int = 1024 * 1024

  /**
   * Valid artifact kinds per the tracker schema.
   */
  public val VALID_ARTIFACT_KINDS: Set<String> =
    setOf(
      "CV",
      "COVER_LETTER",
      "APPLICATION_ANSWERS",
      "POSTING",
      "OUTCOME",
      "ASSESSMENT",
      "PORTFOLIO",
      "OTHER",
    )

  /**
   * Normalized HR-visible artifact kinds that become strictly immutable once an application
   * enters `SUBMITTED` or any subsequent post-submission state.
   */
  public val SUBMISSION_FROZEN_KINDS: Set<String> =
    setOf(
      "CV",
      "COVER_LETTER",
      "APPLICATION_ANSWERS",
      "POSTING",
      "JOB_DESCRIPTION",
    )

  /**
   * Normalizes an artifact kind string (e.g. `"artifact:application-answers"` or `"COVER_LETTER"`)
   * into an uppercase underscore-separated canonical token.
   *
   * @param kind Raw wire or CLI artifact kind string.
   * @return Normalized kind token, or empty string if null or blank.
   */
  public fun normalizeKind(kind: String?): String {
    if (kind.isNullOrBlank()) {
      return ""
    }
    return kind
      .trim()
      .lowercase()
      .removePrefix("artifact:")
      .replace('-', '_')
      .uppercase()
  }

  /**
   * Returns `true` if [kind] represents an HR-visible submission artifact that must be
   * frozen once an application reaches `SUBMITTED`.
   *
   * @param kind Raw wire or CLI artifact kind string.
   * @return `true` if [kind] is frozen post-submission; `false` for private/mutable kinds (such as `OUTCOME`).
   */
  public fun isSubmissionFrozenKind(kind: String?): Boolean {
    if (kind.isNullOrBlank()) {
      return false
    }
    return normalizeKind(kind) in SUBMISSION_FROZEN_KINDS
  }

  /**
   * Infers the canonical namespaced artifact kind from a local filename.
   *
   * @param filename File basename to classify.
   * @return Namespaced artifact kind (e.g. `"artifact:cv"`, `"artifact:application-answers"`).
   */
  public fun inferArtifactKind(filename: String): String {
    val lower = filename.lowercase()
    return when {
      lower.startsWith("main") || lower.contains("cv") || lower.contains("resume") -> "artifact:cv"

      lower.startsWith("cover") || lower.contains("letter") -> "artifact:cover-letter"

      lower.contains("application_answers") ||
        lower.contains("application-answers") ||
        lower.contains("application_questions") ||
        lower.contains("application-questions") ||
        lower.contains("application_forms") -> "artifact:application-answers"

      lower.contains("job_posting") ||
        lower.contains("job-posting") ||
        lower.contains("jd") ||
        lower.contains("description") -> "artifact:posting"

      lower.endsWith(".md") -> "artifact:outcome"

      else -> "artifact:other"
    }
  }

  /**
   * Compute SHA-256 hash of a file.
   */
  public fun sha256File(path: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    path.inputStream().use { stream ->
      val buffer = ByteArray(CHUNK_SIZE)
      var bytesRead: Int
      while (stream.read(buffer).also { bytesRead = it } != -1) {
        digest.update(buffer, 0, bytesRead)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  /**
   * Guess the MIME content type for a file based on its extension.
   */
  public fun contentTypeFor(path: File): String {
    val name = path.name
    val extension = name.substringAfterLast('.', "")
    return when (extension.lowercase()) {
      "pdf" -> "application/pdf"
      "txt", "text" -> "text/plain"
      "json" -> "application/json"
      "xml" -> "application/xml"
      "html", "htm" -> "text/html"
      "csv" -> "text/csv"
      "md" -> "text/markdown"
      "png" -> "image/png"
      "jpg", "jpeg" -> "image/jpeg"
      "gif" -> "image/gif"
      "svg" -> "image/svg+xml"
      "doc" -> "application/msword"
      "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
      else -> "application/octet-stream"
    }
  }

  /**
   * Describe a file: hash, size, content type. Read-only operation.
   */
  public fun describe(path: File): ArtifactMetadata {
    if (!path.exists() || !path.isFile) {
      throw ArtifactError("not a regular file: ${path.absolutePath}")
    }
    return ArtifactMetadata(
      filename = path.name,
      contentType = contentTypeFor(path),
      size = path.length(),
      sha256 = sha256File(path),
    )
  }

  /**
   * Build a canonical GCS path: `applications/{company}/{role}/{date}/{filename}`.
   *
   * Company and role names are normalized for consistent, human-readable directory structure.
   */
  public fun blobPath(
    company: String,
    role: String,
    date: String,
    kind: String,
    filename: String,
  ): String {
    if (kind !in VALID_ARTIFACT_KINDS) {
      throw ArtifactError("unknown artifact kind '$kind'")
    }
    val normCompany = DocumentIdGenerator.normalizeDirName(company)
    val normRole = DocumentIdGenerator.normalizeDirName(role)
    return "applications/$normCompany/$normRole/$date/$filename"
  }
}
