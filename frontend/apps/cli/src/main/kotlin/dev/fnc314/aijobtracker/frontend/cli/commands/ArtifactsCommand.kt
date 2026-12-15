package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import com.google.cloud.storage.StorageException
import com.google.firebase.FirebaseException
import com.google.firebase.cloud.StorageClient
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.records.parser.ArtifactUtils
import dev.fnc314.aijobtracker.records.parser.StatusNormalizer
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

private const val SHA_BUFFER_SIZE_BYTES = 8192

/**
 * Command group for artifact registration, uploading, and local directory syncing.
 */
public class ArtifactsCommand : CliktCommand(name = "artifacts") {
  init {
    subcommands(
      ArtifactsAddCommand(),
      ArtifactsSyncCommand(),
    )
  }

  override fun run(): Unit = Unit
}

internal class ArtifactsAddCommand : CliktCommand(name = "add") {
  private val applicationId: String by argument("id", help = "Application ID")
  private val paths: List<String> by option(
    "--path",
    help = "Local file or directory path (repeatable)",
  ).multiple()
  private val kind: String? by option("--kind", help = "Artifact type (e.g. artifact:cv, artifact:cover-letter)")
  private val filename: String? by option("--filename", help = "Override stored filename (single-file only)")
  private val lazy: Boolean by option(
    "--lazy",
    help = "Skip files already uploaded with matching sha256",
  ).flag(default = false)
  private val noUpload: Boolean by option(
    "--no-upload",
    help = "Record path only without uploading to bucket",
  ).flag(default = false)
  private val dryRun: Boolean by option("--dry-run", help = "Preview without writing").flag(default = false)

  override fun run() {
    val t = Terminal()
    if (paths.isEmpty()) {
      t.println(red("Error: at least one --path <file|dir> is required."))
      return
    }
    val files = resolveInputFiles(paths, t)
    if (files.isEmpty()) return
    if (files.size > 1 && filename != null) {
      t.println(red("Error: --filename can only be used when registering a single file."))
      return
    }
    if (!dryRun) {
      RemoteDataSourceProvider.assertWritesAllowed("artifact registration")
    }

    val appRef = RemoteDataSourceProvider.remote.collection("applications").document(applicationId)
    val snap = appRef.get().get()
    if (!snap.exists()) {
      t.println(red("Application not found: $applicationId"))
      return
    }

    val existingByFilename = if (lazy) {
      appRef.collection("artifacts").get().get().documents.mapNotNull { doc ->
        val fn = doc.getString("filename") ?: return@mapNotNull null
        fn to doc
      }.toMap()
    } else {
      emptyMap()
    }

    files.forEach { file ->
      processSingleFile(file, snap.getString("status"), existingByFilename, appRef, t)
    }
  }

  private fun resolveInputFiles(rawPaths: List<String>, t: Terminal): List<File> {
    val supportedExtensions = setOf("md", "pdf", "txt", "tex")
    val resolved = mutableListOf<File>()
    for (rawPath in rawPaths) {
      val target = resolveFile(rawPath)
      if (!target.exists()) {
        t.println(red("Error: file not found: ${target.absolutePath}"))
        return emptyList()
      }
      if (target.isDirectory) {
        target.walkTopDown()
          .filter { it.isFile && it.extension.lowercase() in supportedExtensions }
          .sortedBy { it.name }
          .forEach(resolved::add)
      } else {
        resolved.add(target)
      }
    }
    return resolved
  }

  private fun processSingleFile(
    file: File,
    currentStatus: String?,
    existingByFilename: Map<String, DocumentSnapshot>,
    appRef: com.google.cloud.firestore.DocumentReference,
    t: Terminal,
  ) {
    val artifactName = filename ?: file.name
    val artifactKind = kind ?: ArtifactUtils.inferArtifactKind(artifactName)
    assertNotFrozenPostSubmission(currentStatus, artifactName, artifactKind, t)

    if (lazy) {
      val existing = existingByFilename[artifactName]
      val existingSha = existing?.getString("sha256")
      val existingRemote = existing?.getString("remoteUrl")
      if (!existingRemote.isNullOrBlank() && existingSha == computeSha256(file)) {
        t.println(yellow("↷ Skipped unchanged artifact: $artifactName"))
        return
      }
    }

    t.println(cyan("Registering artifact for $applicationId: $artifactName ($artifactKind)..."))
    val remoteUrl = if (!noUpload && !dryRun) uploadToBucketSafely(file, artifactName, t) else null
    val docData = buildArtifactDocData(file, artifactName, artifactKind, remoteUrl)

    if (dryRun) {
      t.println(green("✓ [dry-run] Validated artifact registration: $docData"))
      return
    }
    val artifactId = docData["artifactId"] as String
    appRef.collection("artifacts").document(artifactId).set(docData, SetOptions.merge()).get()
    t.println(green("✓ Successfully registered artifact $artifactId for application $applicationId"))
  }

  private fun assertNotFrozenPostSubmission(
    currentStatus: String?,
    artifactName: String,
    artifactKind: String,
    t: Terminal,
  ) {
    if (StatusNormalizer.isSubmissionLocked(currentStatus) && ArtifactUtils.isSubmissionFrozenKind(artifactKind)) {
      t.println(
        red(
          "Error: application '$applicationId' is in post-submission status '$currentStatus'; " +
            "HR-visible artifact '$artifactName' ($artifactKind) is immutable and cannot be added or overwritten.",
        ),
      )
      throw ProgramResult(1)
    }
  }

  private fun uploadToBucketSafely(
    file: File,
    artifactName: String,
    t: Terminal,
  ): String? {
    val bucketName = System.getenv("TRACKER_BUCKET") ?: "dev-fnc314-ai-job-tracker-artifacts"
    val blobPath = "artifacts/$applicationId/$artifactName"
    return try {
      val bucket = StorageClient.getInstance().bucket(bucketName)
      bucket.create(blobPath, file.readBytes(), "application/octet-stream")
      val remoteUrl = "gs://$bucketName/$blobPath"
      t.println(green("✓ Uploaded to $remoteUrl"))
      remoteUrl
    } catch (e: StorageException) {
      t.println(yellow("Warning: could not upload to GCS bucket: ${e.message}"))
      null
    } catch (e: FirebaseException) {
      t.println(yellow("Warning: could not upload to GCS bucket: ${e.message}"))
      null
    } catch (e: IOException) {
      t.println(yellow("Warning: could not upload to GCS bucket: ${e.message}"))
      null
    } catch (e: IllegalStateException) {
      t.println(yellow("Warning: could not upload to GCS bucket: ${e.message}"))
      null
    }
  }

  private fun buildArtifactDocData(
    file: File,
    artifactName: String,
    artifactKind: String,
    remoteUrl: String?,
  ): MutableMap<String, Any?> {
    val now = Timestamp.now()
    val docData = mutableMapOf<String, Any?>(
      "artifactId" to UUID.randomUUID().toString(),
      "filename" to artifactName,
      "kind" to artifactKind,
      "localPath" to file.path,
      "sha256" to computeSha256(file),
      "sizeBytes" to file.length(),
      "createdAt" to now,
      "updatedAt" to now,
    )
    remoteUrl?.let { docData["remoteUrl"] = it }
    return docData
  }
}

internal class ArtifactsSyncCommand : CliktCommand(name = "sync") {
  private val company: String? by option("--company", help = "Limit sync to a specific company directory")
  private val dryRun: Boolean by option("--dry-run", help = "Preview changes without writing").flag(default = false)

  override fun run() {
    val t = Terminal()
    t.println(cyan("Scanning local job-applications directory for artifacts..."))

    val docsDir = findJobApplicationsDir()
    if (docsDir == null || !docsDir.exists()) {
      t.println(yellow("Directory job-applications/ does not exist. Nothing to sync."))
      return
    }
    if (!dryRun) {
      RemoteDataSourceProvider.assertWritesAllowed("artifacts sync")
    }

    val db = RemoteDataSourceProvider.remote
    val allApps = db.collection("applications").get().get().documents
    val appById = allApps.associateBy { it.id.lowercase().trim() }
    val targetCompany = company?.lowercase()?.trim()
    val companyDirs = (docsDir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") } ?: emptyList())
      .filter { targetCompany == null || it.name.lowercase().contains(targetCompany) }

    val stats = SyncStats()
    val now = Timestamp.now()
    for (cDir in companyDirs) {
      syncCompanyDirectory(db, allApps, appById, cDir, now, stats, t)
    }

    if (dryRun) {
      t.println(
        green(
          "✓ [dry-run] Discovered ${stats.foundCount} local artifact file(s) across ${companyDirs.size} company directories.",
        ),
      )
    } else {
      t.println(
        green(
          "✓ Successfully synced ${stats.syncedCount} / ${stats.foundCount} artifact file(s) across ${companyDirs.size} company directories.",
        ),
      )
    }
  }

  private fun syncCompanyDirectory(
    db: Firestore,
    allApps: List<DocumentSnapshot>,
    appById: Map<String, DocumentSnapshot>,
    cDir: File,
    now: Timestamp,
    stats: SyncStats,
    t: Terminal,
  ) {
    val companyName = cDir.name.lowercase().trim()
    for (file in collectArtifactFiles(cDir)) {
      val relPath = file.relativeTo(cDir).path
      val appMatch = matchApplicationForFile(allApps, appById, cDir.name, companyName, relPath)
      val appId = appMatch.appId
      val artifactName = file.name
      val artifactKind = ArtifactUtils.inferArtifactKind(artifactName)
      val sha256 = computeSha256(file)

      if (shouldSkipFrozenArtifact(db, appId, appMatch.currentStatus, artifactName, artifactKind, sha256, t)) {
        continue
      }

      stats.foundCount++
      if (dryRun) {
        t.println("  • Discovered: [${cDir.name}] $relPath ($artifactKind) -> appId: $appId")
      } else {
        persistSyncedArtifact(db, appId, artifactName, artifactKind, file, sha256, now)
        stats.syncedCount++
      }
    }
  }

  private fun collectArtifactFiles(cDir: File): List<File> = cDir.walkTopDown().filter { file ->
    file.isFile &&
      !file.name.startsWith(".") &&
      file.name != "cover.cls" &&
      !file.path.contains("/OpenFonts/") &&
      !file.name.endsWith(".aux") &&
      !file.name.endsWith(".log") &&
      !file.name.endsWith(".out")
  }.toList()

  private fun matchApplicationForFile(
    allApps: List<DocumentSnapshot>,
    appById: Map<String, DocumentSnapshot>,
    dirName: String,
    companyName: String,
    relPath: String,
  ): MatchedAppResult {
    val pathSegments = relPath.split(File.separatorChar)
    val roleFolder = if (pathSegments.size >= 2) pathSegments[0] else null
    val candidateAppId = if (roleFolder != null) "$dirName--$roleFolder" else dirName
    val matchedApp = appById[candidateAppId]
      ?: appById[candidateAppId.replace("_", "-")]
      ?: allApps.find { doc -> matchesAppDocument(doc, companyName, roleFolder) }
    return MatchedAppResult(
      appId = matchedApp?.id ?: candidateAppId,
      currentStatus = matchedApp?.getString("status"),
    )
  }

  private fun matchesAppDocument(
    doc: DocumentSnapshot,
    companyName: String,
    roleFolder: String?,
  ): Boolean {
    val docComp = (doc.getString("company") ?: "").lowercase().replace("\\s+".toRegex(), "-")
    val docCompId = (doc.getString("companyId") ?: "").lowercase()
    val isCompanyMatch = docComp == companyName || docCompId == companyName || doc.id.startsWith("$companyName--")
    if (!isCompanyMatch) return false
    if (roleFolder == null) return true

    val roleNormalized = roleFolder.replace("-", "").lowercase()
    val docIdNormalized = doc.id.replace("-", "").lowercase()
    val docRoleNormalized = (doc.getString("role") ?: "").replace("[^a-zA-Z0-9]".toRegex(), "").lowercase()
    return docIdNormalized.contains(roleNormalized) ||
      (docRoleNormalized.isNotEmpty() && roleNormalized.contains(docRoleNormalized))
  }

  private fun shouldSkipFrozenArtifact(
    db: Firestore,
    appId: String,
    currentStatus: String?,
    artifactName: String,
    artifactKind: String,
    sha256: String,
    t: Terminal,
  ): Boolean {
    if (!StatusNormalizer.isSubmissionLocked(
        currentStatus,
      ) || !ArtifactUtils.isSubmissionFrozenKind(artifactKind)
    ) {
      return false
    }
    val existingSnap = db.collection("applications").document(appId)
      .collection("artifacts")
      .whereEqualTo("filename", artifactName)
      .get()
      .get()
    val existingSha = existingSnap.documents.firstOrNull()?.getString("sha256")
    when {
      existingSnap.isEmpty -> t.println(
        yellow(
          "⚠ FROZEN SKIP [$appId/$artifactName]: status=$currentStatus; " +
            "refusing to register new HR-visible artifact post-submission.",
        ),
      )

      !existingSha.isNullOrBlank() && existingSha != sha256 -> t.println(
        red(
          "✗ FROZEN DRIFT [$appId/$artifactName]: status=$currentStatus; " +
            "local sha256 differs from submitted snapshot — skipping overwrite.",
        ),
      )
    }
    return true
  }

  private fun persistSyncedArtifact(
    db: Firestore,
    appId: String,
    artifactName: String,
    artifactKind: String,
    file: File,
    sha256: String,
    now: Timestamp,
  ) {
    val appRef = db.collection("applications").document(appId)
    val existingSnap = appRef.collection("artifacts")
      .whereEqualTo("filename", artifactName)
      .get()
      .get()
    val artifactId = if (!existingSnap.isEmpty) existingSnap.documents[0].id else UUID.randomUUID().toString()
    val docData = mutableMapOf<String, Any?>(
      "artifactId" to artifactId,
      "filename" to artifactName,
      "kind" to artifactKind,
      "localPath" to file.absolutePath,
      "sha256" to sha256,
      "sizeBytes" to file.length(),
      "updatedAt" to now,
    )
    if (existingSnap.isEmpty) {
      docData["createdAt"] = now
    }
    appRef.collection("artifacts").document(artifactId).set(docData, SetOptions.merge()).get()
    if (artifactKind in singletonArtifactKinds) {
      appRef.collection("artifacts")
        .whereEqualTo("kind", artifactKind)
        .get()
        .get()
        .documents
        .filter { it.id != artifactId }
        .forEach { it.reference.delete().get() }
    }
  }

  private val singletonArtifactKinds = setOf(
    "artifact:outcome",
    "artifact:cover-letter",
    "artifact:cv",
    "artifact:questions",
  )

  private class SyncStats(var foundCount: Int = 0, var syncedCount: Int = 0)
  private data class MatchedAppResult(val appId: String, val currentStatus: String?)
}

private fun findJobApplicationsDir(): File? {
  val envRoot = System.getenv("MISE_PROJECT_ROOT")
  if (!envRoot.isNullOrBlank()) {
    val cand = File(envRoot, "job-applications")
    if (cand.exists()) return cand
  }
  var current: File? = File(".").canonicalFile
  while (current != null) {
    val cand = File(current, "job-applications")
    if (cand.exists()) return cand
    current = current.parentFile
  }
  return null
}

private fun resolveFile(path: String): File {
  val f = File(path)
  if (f.isAbsolute || f.exists()) return f
  val envRoot = System.getenv("MISE_PROJECT_ROOT")
  if (!envRoot.isNullOrBlank()) {
    val cand = File(envRoot, path)
    if (cand.exists()) return cand
  }
  var current: File? = File(".").canonicalFile
  while (current != null) {
    val cand = File(current, path)
    if (cand.exists()) return cand
    current = current.parentFile
  }
  return f
}

private fun computeSha256(file: File): String {
  val md = MessageDigest.getInstance("SHA-256")
  FileInputStream(file).use { fis ->
    val buffer = ByteArray(SHA_BUFFER_SIZE_BYTES)
    var bytesRead: Int
    while (fis.read(buffer).also { bytesRead = it } != -1) {
      md.update(buffer, 0, bytesRead)
    }
  }
  return md.digest().joinToString("") { "%02x".format(it) }
}
