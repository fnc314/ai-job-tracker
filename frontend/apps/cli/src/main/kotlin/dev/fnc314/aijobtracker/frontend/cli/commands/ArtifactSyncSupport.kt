package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.storage.Bucket
import com.google.cloud.storage.Storage
import com.google.cloud.storage.StorageException
import com.google.firebase.FirebaseException
import com.google.firebase.cloud.StorageClient
import dev.fnc314.aijobtracker.records.parser.ArtifactUtils
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.security.MessageDigest

/** Default cloud storage bucket name used when `TRACKER_BUCKET` is unset. */
internal const val DEFAULT_ARTIFACT_BUCKET: String = "dev-fnc314-ai-job-tracker-artifacts"
private const val INLINE_CONTENT_MAX_BYTES: Long = 262_144L
private const val SHA_CHUNK_BYTES: Int = 8192
private val DATE_DIR_REGEX: Regex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

/**
 * Represents a discovered local artifact file and its parsed directory metadata.
 */
internal data class LocalArtifactFile(
  /** Optional `YYYY-MM-DD` date directory prefix, if nested under a dated folder. */
  internal val dateDir: String?,
  /** Company directory name containing the artifact. */
  internal val companyDir: String,
  /** Optional role subdirectory name under [companyDir]. */
  internal val roleDir: String?,
  /** Underlying local file reference. */
  internal val file: File,
) {
  /** Fallback application slug derived from [companyDir] and [roleDir]. */
  internal val fallbackAppSlug: String
    get() = if (roleDir.isNullOrBlank()) {
      companyDir
    } else {
      "$companyDir--$roleDir"
    }
}

/**
 * Result of matching a [LocalArtifactFile] against existing tracked applications.
 */
internal data class MatchedAppResult(
  /** Matched or fallback application slug identifier. */
  internal val appId: String,
  /** Current workflow status of the matched application, or `null` if unmatched. */
  internal val currentStatus: String?,
  /** Whether an existing application document was matched. */
  internal val matchedExisting: Boolean,
)

/**
 * Shared discovery, matching, hashing, upload, and document-building helpers for artifact commands.
 */
internal object ArtifactSyncSupport {
  private val IGNORED_FILENAMES: Set<String> =
    setOf(
      ".DS_Store",
      ".gitkeep",
      "cover.cls",
      "realscripts.sty",
    )

  private val IGNORED_EXTENSIONS: Set<String> =
    setOf(
      "aux",
      "log",
      "out",
      "fls",
      "fdb_latexmk",
      "toc",
      "xdv",
      "sty",
      "cls",
      "gdoc",
      "otf",
      "ttf",
      "woff",
      "woff2",
    )

  private val JUNK_DOC_EXTENSIONS: Set<String> = setOf("sty", "cls")

  private val INLINE_TEXT_EXTENSIONS: Set<String> = setOf("md", "txt")

  private val SLUG_ALIASES: Map<String, String> =
    mapOf(
      "capital-one--senior-lead-android-engineer" to "capital-one--senior-lead-software-engineer-android",
      "echostar--principal-android-engineer" to "echostar-corporation--principal-android-engineer",
      "motorola--general" to "motorola-solutions--android-application-team-lead",
      "npr--senior-mobile-software-architect" to "npr--software-engineer",
      "onx--android-engineer-iii" to "onx--android-engineer-3",
      "owner--staff-software-engineer-guest-app-platform" to "owner-com--staff-software-engineer-guest-app-platform",
      "patientpoint--sr-manager-software-engineering-android-device-platforms" to
        "patientpoint--senior-manager-software-engineering-android-device-platforms",
      "ralph-lauren--solutions-architect-mobile-app" to
        "ralph-lauren--solutions-architect-mobile-consumer-experiences",
      "salesforce--staff-engineer-mobile-prototyping" to "salesforce--staff-prototyping-engineer-android",
      "salesforce--staff-engineer-prototyping-mobile" to "salesforce--staff-prototyping-engineer-android",
      "snap--staff-software-engineer-android-content" to "snap--staff-software-engineer-content",
      "ulta-beauty--technology-lead" to "ulta-beauty--tech-lead",
    )

  /** Resolves the configured artifact storage bucket name from environment or default. */
  internal fun bucketName(): String = System.getenv("TRACKER_BUCKET")?.takeIf { it.isNotBlank() }
    ?: DEFAULT_ARTIFACT_BUCKET

  /** Returns whether [filename] matches an ignored or build-junk artifact file. */
  internal fun isJunkArtifactFilename(filename: String): Boolean {
    val ext = filename.substringAfterLast('.', "").lowercase()
    return filename in IGNORED_FILENAMES || ext in JUNK_DOC_EXTENSIONS
  }

  /** Returns whether [filename] is a Google Docs pointer (`.gdoc`) file. */
  internal fun isGdocFilename(filename: String): Boolean = filename.endsWith(".gdoc", ignoreCase = true)

  /** Determines the MIME content type for [file]. */
  internal fun contentTypeFor(file: File): String = when (file.extension.lowercase()) {
    "tex" -> "text/x-tex"
    "zip" -> "application/zip"
    else -> ArtifactUtils.contentTypeFor(file)
  }

  /** Determines the MIME content type from a raw [filename]. */
  internal fun contentTypeForName(filename: String): String = contentTypeFor(File(filename))

  /** Computes the lowercase hex-encoded SHA-256 digest of [file]. */
  internal fun computeSha256(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { fis ->
      val buffer = ByteArray(SHA_CHUNK_BYTES)
      var bytesRead: Int
      while (fis.read(buffer).also { bytesRead = it } != -1) {
        md.update(buffer, 0, bytesRead)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }

  /** Walks [docsDir] to discover uploadable local artifacts, optionally filtered by [companyFilter]. */
  internal fun discoverLocalArtifacts(docsDir: File, companyFilter: String?): List<LocalArtifactFile> {
    val normalizedFilter = companyFilter?.lowercase()?.trim()?.takeIf { it.isNotEmpty() }
    val discovered = mutableListOf<LocalArtifactFile>()
    val topDirs =
      docsDir
        .listFiles()
        ?.filter { it.isDirectory && !it.name.startsWith(".") }
        ?.sortedBy { it.name }
        .orEmpty()

    for (topDir in topDirs) {
      if (DATE_DIR_REGEX.matches(topDir.name)) {
        collectFromDateDir(topDir, normalizedFilter, discovered)
      } else if (normalizedFilter == null || topDir.name.lowercase().contains(normalizedFilter)) {
        collectFromCompanyDir(topDir, dateDir = null, out = discovered)
      }
    }
    return discovered
  }

  private fun collectFromDateDir(
    dateDir: File,
    companyFilter: String?,
    out: MutableList<LocalArtifactFile>,
  ) {
    val companyDirs =
      dateDir
        .listFiles()
        ?.filter { it.isDirectory && !it.name.startsWith(".") }
        ?.sortedBy { it.name }
        .orEmpty()
    for (cDir in companyDirs) {
      if (companyFilter == null || cDir.name.lowercase().contains(companyFilter)) {
        collectFromCompanyDir(cDir, dateDir = dateDir.name, out = out)
      }
    }
  }

  private fun collectFromCompanyDir(
    companyDir: File,
    dateDir: String?,
    out: MutableList<LocalArtifactFile>,
  ) {
    companyDir
      .walkTopDown()
      .onEnter { dir -> !dir.name.startsWith(".") && dir.name != "OpenFonts" && dir.name != "templates" }
      .filter(::isUploadableArtifactFile)
      .sortedBy { it.path }
      .forEach { file ->
        val relParts = file.relativeTo(companyDir).path.split(File.separatorChar)
        val roleDir = if (relParts.size >= 2) {
          relParts[0]
        } else {
          null
        }
        out.add(LocalArtifactFile(dateDir, companyDir.name, roleDir, file))
      }
  }

  private fun isUploadableArtifactFile(file: File): Boolean {
    if (!file.isFile || file.name.startsWith(".") || file.name in IGNORED_FILENAMES) {
      return false
    }
    if (file.name.endsWith(".synctex.gz", ignoreCase = true)) {
      return false
    }
    val ext = file.extension.lowercase()
    return ext !in IGNORED_EXTENSIONS
  }

  /** Matches a local artifact [entry] against [allApps] and [appById] using exact, alias, and fuzzy lookup. */
  internal fun matchApplication(
    entry: LocalArtifactFile,
    allApps: List<DocumentSnapshot>,
    appById: Map<String, DocumentSnapshot>,
  ): MatchedAppResult {
    val candidate = entry.fallbackAppSlug.lowercase()
    val aliased = SLUG_ALIASES[candidate]
    val direct =
      appById[candidate]
        ?: appById[candidate.replace("_", "-")]
        ?: aliased?.let { appById[it] }
        ?: if (entry.roleDir == "general") {
          appById[entry.companyDir.lowercase()]
        } else {
          null
        }

    val matched = direct ?: findFuzzyApplication(allApps, entry.companyDir.lowercase(), entry.roleDir)
    return MatchedAppResult(
      appId = matched?.id ?: candidate,
      currentStatus = matched?.getString("status"),
      matchedExisting = matched != null,
    )
  }

  private fun findFuzzyApplication(
    allApps: List<DocumentSnapshot>,
    companyDir: String,
    roleDir: String?,
  ): DocumentSnapshot? {
    val normComp = normalizeAlnum(companyDir)
    val normRole = normalizeAlnum(roleDir.orEmpty())
    val matches =
      allApps.filter { doc ->
        val rawComp = doc.getString("companyId") ?: doc.getString("company") ?: doc.id.substringBefore("--")
        val docComp = normalizeAlnum(rawComp)
        val compMatch = docComp == normComp || doc.id.startsWith("$companyDir--")
        if (!compMatch) {
          return@filter false
        }
        if (normRole.isEmpty()) {
          return@filter true
        }
        val docRole = normalizeAlnum(doc.id.substringAfter("--", doc.getString("role").orEmpty()))
        docRole == normRole || (docRole.isNotEmpty() && (docRole.contains(normRole) || normRole.contains(docRole)))
      }
    return if (matches.size == 1) {
      matches.single()
    } else {
      null
    }
  }

  private fun normalizeAlnum(raw: String): String = raw.lowercase().replace("[^a-z0-9]".toRegex(), "")

  /** Lists existing artifact object paths in [bucketName], returning the bucket handle and path set. */
  internal fun listExistingArtifactBlobs(bucketName: String, t: Terminal): Pair<Bucket?, MutableSet<String>> = try {
    val bucket = StorageClient.getInstance().bucket(bucketName)
    val paths = mutableSetOf<String>()
    bucket.list(Storage.BlobListOption.prefix("artifacts/")).iterateAll().forEach { blob ->
      paths.add(blob.name)
    }
    bucket to paths
  } catch (e: StorageException) {
    t.println(yellow("Warning: could not list GCS bucket '$bucketName': ${e.message}"))
    null to mutableSetOf()
  } catch (e: FirebaseException) {
    t.println(yellow("Warning: could not list GCS bucket '$bucketName': ${e.message}"))
    null to mutableSetOf()
  } catch (e: IllegalStateException) {
    t.println(yellow("Warning: could not access GCS bucket '$bucketName': ${e.message}"))
    null to mutableSetOf()
  }

  /** Uploads [file] to [blobPath] in [bucket] when missing or [forceUpload] is enabled. */
  internal fun uploadBlobIfNeeded(
    bucket: Bucket?,
    bucketName: String,
    existingBlobs: MutableSet<String>,
    blobPath: String,
    file: File,
    forceUpload: Boolean,
    dryRun: Boolean,
    t: Terminal,
  ): Boolean {
    if (!forceUpload && blobPath in existingBlobs) {
      return false
    }
    if (dryRun) {
      return true
    }
    if (bucket == null) {
      return false
    }
    return try {
      bucket.create(blobPath, file.readBytes(), contentTypeFor(file))
      existingBlobs.add(blobPath)
      t.println(green("  ↑ Uploaded gs://$bucketName/$blobPath"))
      true
    } catch (e: StorageException) {
      t.println(yellow("  Warning: failed uploading $blobPath: ${e.message}"))
      false
    } catch (e: IOException) {
      t.println(yellow("  Warning: failed reading ${file.path}: ${e.message}"))
      false
    }
  }

  /** Constructs the Firestore artifact document map for [file] and its optional cloud storage binding. */
  internal fun buildArtifactDocument(
    artifactId: String,
    applicationId: String,
    artifactName: String,
    artifactKind: String,
    file: File,
    sha256: String,
    bucketName: String,
    blobPath: String?,
    now: Timestamp,
    isNew: Boolean,
  ): MutableMap<String, Any?> {
    val doc =
      mutableMapOf<String, Any?>(
        "artifactId" to artifactId,
        "applicationId" to applicationId,
        "filename" to artifactName,
        "kind" to artifactKind,
        "contentType" to contentTypeFor(file),
        "localPath" to file.absolutePath,
        "sha256" to sha256,
        "size" to file.length(),
        "sizeBytes" to file.length(),
        "updatedAt" to now,
      )
    if (isNew) {
      doc["createdAt"] = now
    }
    if (!blobPath.isNullOrBlank()) {
      doc["remoteUrl"] = "gs://$bucketName/$blobPath"
      doc["storage"] = mapOf("bucket" to bucketName, "path" to blobPath)
    }
    readInlineContent(file)?.let { doc["content"] = it }
    return doc
  }

  /** Reads UTF-8 inline text content for small Markdown or plain-text artifacts, or returns `null`. */
  internal fun readInlineContent(file: File): String? {
    val ext = file.extension.lowercase()
    if (ext !in INLINE_TEXT_EXTENSIONS || file.length() > INLINE_CONTENT_MAX_BYTES) {
      return null
    }
    return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
  }

  /** Returns whether [doc] has both a `remoteUrl` and complete `storage` bucket/path metadata. */
  internal fun hasCloudBinding(doc: DocumentSnapshot): Boolean {
    val hasRemote = !doc.getString("remoteUrl").isNullOrBlank()
    val storageMap = doc.get("storage") as? Map<*, *>
    val hasStorage =
      !storageMap?.get("bucket").toString().isNullOrBlank() &&
        !storageMap?.get("path").toString().isNullOrBlank() &&
        storageMap != null
    return hasRemote && hasStorage
  }

  /** Returns whether [doc] references any storage path, remote URL, external URL, or PDF remote URL. */
  internal fun hasAnyUrl(doc: DocumentSnapshot): Boolean {
    val storageMap = doc.get("storage") as? Map<*, *>
    val hasStorage =
      storageMap != null &&
        !(storageMap["bucket"] as? String).isNullOrBlank() &&
        !(storageMap["path"] as? String).isNullOrBlank()
    return hasStorage ||
      !doc.getString("remoteUrl").isNullOrBlank() ||
      !doc.getString("externalUrl").isNullOrBlank() ||
      !doc.getString("pdfRemoteUrl").isNullOrBlank()
  }
}
