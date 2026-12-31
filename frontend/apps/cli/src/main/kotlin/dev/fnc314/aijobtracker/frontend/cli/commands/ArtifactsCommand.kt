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
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import com.google.cloud.storage.Bucket
import com.google.cloud.storage.StorageException
import com.google.firebase.FirebaseException
import com.google.firebase.cloud.StorageClient
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.records.parser.ArtifactUtils
import dev.fnc314.aijobtracker.records.parser.StatusNormalizer
import java.io.File
import java.io.IOException
import java.util.UUID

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

/**
 * CLI subcommand that registers and optionally uploads one or more local artifacts for an application.
 */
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
    if (files.isEmpty()) {
      return
    }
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

    val existingDocs = appRef.collection("artifacts").get().get().documents
    val existingByFilename = existingDocs.groupBy { it.getString("filename").orEmpty() }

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
    existingByFilename: Map<String, List<DocumentSnapshot>>,
    appRef: DocumentReference,
    t: Terminal,
  ) {
    val artifactName = filename ?: file.name
    val artifactKind = kind ?: ArtifactUtils.inferArtifactKind(artifactName)
    val sha256 = ArtifactSyncSupport.computeSha256(file)
    val existingGroup = existingByFilename[artifactName].orEmpty()
    val canonical = existingGroup.firstOrNull { ArtifactSyncSupport.hasCloudBinding(it) }
      ?: existingGroup.firstOrNull()

    assertNotFrozenPostSubmission(currentStatus, artifactName, artifactKind, canonical, sha256, t)

    if (lazy && canonical != null && ArtifactSyncSupport.hasCloudBinding(canonical) &&
      canonical.getString("sha256") == sha256
    ) {
      t.println(yellow("↷ Skipped unchanged artifact: $artifactName"))
      return
    }

    t.println(cyan("Registering artifact for $applicationId: $artifactName ($artifactKind)..."))
    val bucketName = ArtifactSyncSupport.bucketName()
    val blobPath = "artifacts/$applicationId/$artifactName"
    val uploadedPath = if (!noUpload && !dryRun) {
      uploadToBucketSafely(file, bucketName, blobPath, t)
    } else {
      null
    }
    val artifactId = canonical?.id ?: UUID.randomUUID().toString()
    val docData = ArtifactSyncSupport.buildArtifactDocument(
      artifactId = artifactId,
      applicationId = applicationId,
      artifactName = artifactName,
      artifactKind = artifactKind,
      file = file,
      sha256 = sha256,
      bucketName = bucketName,
      blobPath = uploadedPath,
      now = Timestamp.now(),
      isNew = canonical == null,
    )

    if (dryRun) {
      t.println(green("✓ [dry-run] Validated artifact registration: $docData"))
      return
    }
    appRef.collection("artifacts").document(artifactId).set(docData, SetOptions.merge()).get()
    existingGroup.filter { it.id != artifactId }.forEach { it.reference.delete().get() }
    t.println(green("✓ Successfully registered artifact $artifactId for application $applicationId"))
  }

  private fun assertNotFrozenPostSubmission(
    currentStatus: String?,
    artifactName: String,
    artifactKind: String,
    existing: DocumentSnapshot?,
    localSha256: String,
    t: Terminal,
  ) {
    if (!StatusNormalizer.isSubmissionLocked(currentStatus) || !ArtifactUtils.isSubmissionFrozenKind(artifactKind)) {
      return
    }
    val existingSha = existing?.getString("sha256")
    val isSameContentBinding = existing == null || existingSha.isNullOrBlank() || existingSha == localSha256
    if (!isSameContentBinding) {
      t.println(
        red(
          "Error: application '$applicationId' is in post-submission status '$currentStatus'; " +
            "HR-visible artifact '$artifactName' ($artifactKind) is immutable and cannot be overwritten.",
        ),
      )
      throw ProgramResult(1)
    }
  }

  private fun uploadToBucketSafely(
    file: File,
    bucketName: String,
    blobPath: String,
    t: Terminal,
  ): String? = try {
    val bucket = StorageClient.getInstance().bucket(bucketName)
    bucket.create(blobPath, file.readBytes(), ArtifactSyncSupport.contentTypeFor(file))
    t.println(green("✓ Uploaded to gs://$bucketName/$blobPath"))
    blobPath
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

/**
 * CLI subcommand that scans `job-applications/`, syncs artifact metadata, and reconciles cloud bindings.
 */
internal class ArtifactsSyncCommand : CliktCommand(name = "sync") {
  private val company: String? by option("--company", help = "Limit sync to a specific company directory")
  private val upload: Boolean by option(
    "--upload",
    help = "Upload missing/updated artifacts to GCS and bind storage/remoteUrl in Firestore",
  ).flag(default = false)
  private val includeUntracked: Boolean by option(
    "--include-untracked",
    help = "Also upload local directories without a Firestore application doc to GCS",
  ).flag(default = false)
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
    val localEntries = ArtifactSyncSupport.discoverLocalArtifacts(docsDir, company)
    val bucketName = ArtifactSyncSupport.bucketName()
    val (bucket, existingBlobs) = if (upload) {
      ArtifactSyncSupport.listExistingArtifactBlobs(bucketName, t)
    } else {
      null to mutableSetOf()
    }

    val context = SyncContext(
      db = db,
      bucketName = bucketName,
      bucket = bucket,
      existingBlobs = existingBlobs,
      now = Timestamp.now(),
      stats = SyncStats(),
      terminal = t,
    )

    val (matchedEntries, unmatchedEntries) = partitionEntries(localEntries, allApps, appById)
    syncMatchedEntries(matchedEntries, context)
    if (upload && includeUntracked) {
      uploadUntrackedEntries(unmatchedEntries, context)
    }
    if (upload && company.isNullOrBlank()) {
      reconcileRemainingFirestoreDocs(allApps, localEntries, context)
    }
    printSummary(context)
  }

  private fun partitionEntries(
    entries: List<LocalArtifactFile>,
    allApps: List<DocumentSnapshot>,
    appById: Map<String, DocumentSnapshot>,
  ): Pair<Map<String, List<Pair<MatchedAppResult, LocalArtifactFile>>>, List<LocalArtifactFile>> {
    val matched = linkedMapOf<String, MutableList<Pair<MatchedAppResult, LocalArtifactFile>>>()
    val unmatched = mutableListOf<LocalArtifactFile>()
    for (entry in entries) {
      val match = ArtifactSyncSupport.matchApplication(entry, allApps, appById)
      if (match.matchedExisting) {
        matched.getOrPut(match.appId) { mutableListOf() }.add(match to entry)
      } else {
        unmatched.add(entry)
      }
    }
    return matched to unmatched
  }

  private fun syncMatchedEntries(
    matchedByApp: Map<String, List<Pair<MatchedAppResult, LocalArtifactFile>>>,
    ctx: SyncContext,
  ) {
    for ((appId, pairs) in matchedByApp) {
      val appRef = ctx.db.collection("applications").document(appId)
      val existingDocs = appRef.collection("artifacts").get().get().documents
      val existingByFilename = existingDocs.groupBy { it.getString("filename").orEmpty() }
      val dedupedLocal = linkedMapOf<String, Pair<MatchedAppResult, LocalArtifactFile>>()
      pairs.forEach { pair -> dedupedLocal[pair.second.file.name] = pair }

      for ((artifactName, pair) in dedupedLocal) {
        val (match, entry) = pair
        syncSingleMatchedFile(appRef, appId, match.currentStatus, entry.file, artifactName, existingByFilename, ctx)
      }
    }
  }

  private fun syncSingleMatchedFile(
    appRef: DocumentReference,
    appId: String,
    currentStatus: String?,
    file: File,
    artifactName: String,
    existingByFilename: Map<String, List<DocumentSnapshot>>,
    ctx: SyncContext,
  ) {
    val artifactKind = ArtifactUtils.inferArtifactKind(artifactName)
    val sha256 = ArtifactSyncSupport.computeSha256(file)
    val existingGroup = existingByFilename[artifactName].orEmpty()
    val canonical = existingGroup.firstOrNull { ArtifactSyncSupport.hasCloudBinding(it) }
      ?: existingGroup.firstOrNull()
    val blobPath = "artifacts/$appId/$artifactName"

    val existingSha = canonical?.getString("sha256")
    val isFrozenDrift = isFrozenDrift(currentStatus, artifactKind, existingSha, sha256)
    if (isFrozenDrift) {
      handleFrozenDrift(appRef, canonical, appId, artifactName, blobPath, file, existingGroup, ctx)
      return
    }

    ctx.stats.foundCount++
    if (upload) {
      val forceReupload = existingSha != null && existingSha != sha256
      val uploaded = ArtifactSyncSupport.uploadBlobIfNeeded(
        bucket = ctx.bucket,
        bucketName = ctx.bucketName,
        existingBlobs = ctx.existingBlobs,
        blobPath = blobPath,
        file = file,
        forceUpload = forceReupload,
        dryRun = dryRun,
        t = ctx.terminal,
      )
      if (uploaded) {
        ctx.stats.uploadedCount++
      }
    }

    val effectiveBlobPath = if (upload && (blobPath in ctx.existingBlobs || dryRun)) {
      blobPath
    } else {
      null
    }
    writeMatchedArtifactDoc(
      appRef = appRef,
      appId = appId,
      artifactName = artifactName,
      artifactKind = artifactKind,
      file = file,
      sha256 = sha256,
      canonical = canonical,
      existingGroup = existingGroup,
      effectiveBlobPath = effectiveBlobPath,
      ctx = ctx,
    )
  }

  private fun isFrozenDrift(
    currentStatus: String?,
    artifactKind: String,
    existingSha: String?,
    localSha: String,
  ): Boolean = StatusNormalizer.isSubmissionLocked(currentStatus) &&
    ArtifactUtils.isSubmissionFrozenKind(artifactKind) &&
    !existingSha.isNullOrBlank() &&
    existingSha != localSha

  private fun writeMatchedArtifactDoc(
    appRef: DocumentReference,
    appId: String,
    artifactName: String,
    artifactKind: String,
    file: File,
    sha256: String,
    canonical: DocumentSnapshot?,
    existingGroup: List<DocumentSnapshot>,
    effectiveBlobPath: String?,
    ctx: SyncContext,
  ) {
    val needsDocWrite = needsMetadataUpdate(canonical, file, sha256, effectiveBlobPath)
    val duplicateCount = (existingGroup.size - 1).coerceAtLeast(0)
    if (dryRun) {
      if (needsDocWrite || duplicateCount > 0) {
        ctx.terminal.println("  • Sync [$appId] $artifactName ($artifactKind) dupes=$duplicateCount")
      }
      return
    }

    val artifactId = canonical?.id ?: UUID.randomUUID().toString()
    if (needsDocWrite) {
      val docData = ArtifactSyncSupport.buildArtifactDocument(
        artifactId = artifactId,
        applicationId = appId,
        artifactName = artifactName,
        artifactKind = artifactKind,
        file = file,
        sha256 = sha256,
        bucketName = ctx.bucketName,
        blobPath = effectiveBlobPath,
        now = ctx.now,
        isNew = canonical == null,
      )
      appRef.collection("artifacts").document(artifactId).set(docData, SetOptions.merge()).get()
      ctx.stats.syncedCount++
    }
    existingGroup.filter { it.id != artifactId }.forEach {
      it.reference.delete().get()
      ctx.stats.dedupedCount++
    }
  }

  private fun needsMetadataUpdate(
    canonical: DocumentSnapshot?,
    file: File,
    sha256: String,
    effectiveBlobPath: String?,
  ): Boolean {
    if (canonical == null) {
      return true
    }
    if (effectiveBlobPath != null && !ArtifactSyncSupport.hasCloudBinding(canonical)) {
      return true
    }
    return canonical.getString("localPath") != file.absolutePath ||
      canonical.getString("sha256") != sha256 ||
      canonical.getLong("size") == null
  }

  private fun handleFrozenDrift(
    appRef: DocumentReference,
    canonical: DocumentSnapshot?,
    appId: String,
    artifactName: String,
    blobPath: String,
    file: File,
    existingGroup: List<DocumentSnapshot>,
    ctx: SyncContext,
  ) {
    ctx.terminal.println(
      yellow("⚠ FROZEN DRIFT [$appId/$artifactName]: preserving submitted hash; ensuring GCS binding only."),
    )
    if (!upload || canonical == null) {
      return
    }
    if (blobPath !in ctx.existingBlobs) {
      val uploaded = ArtifactSyncSupport.uploadBlobIfNeeded(
        ctx.bucket,
        ctx.bucketName,
        ctx.existingBlobs,
        blobPath,
        file,
        forceUpload = false,
        dryRun = dryRun,
        t = ctx.terminal,
      )
      if (uploaded) {
        ctx.stats.uploadedCount++
      }
    }
    if (!dryRun && blobPath in ctx.existingBlobs && !ArtifactSyncSupport.hasCloudBinding(canonical)) {
      appRef.collection("artifacts").document(canonical.id).set(
        mapOf(
          "remoteUrl" to "gs://${ctx.bucketName}/$blobPath",
          "storage" to mapOf("bucket" to ctx.bucketName, "path" to blobPath),
          "contentType" to ArtifactSyncSupport.contentTypeForName(artifactName),
          "updatedAt" to ctx.now,
        ),
        SetOptions.merge(),
      ).get()
      ctx.stats.boundOnlyCount++
    }
    if (!dryRun) {
      existingGroup.filter { it.id != canonical.id }.forEach {
        it.reference.delete().get()
        ctx.stats.dedupedCount++
      }
    }
  }

  private fun uploadUntrackedEntries(entries: List<LocalArtifactFile>, ctx: SyncContext) {
    val deduped = linkedMapOf<Pair<String, String>, LocalArtifactFile>()
    entries.forEach { entry -> deduped[entry.fallbackAppSlug.lowercase() to entry.file.name] = entry }
    for ((key, entry) in deduped) {
      val (slug, filename) = key
      val blobPath = "artifacts/$slug/$filename"
      val uploaded = ArtifactSyncSupport.uploadBlobIfNeeded(
        bucket = ctx.bucket,
        bucketName = ctx.bucketName,
        existingBlobs = ctx.existingBlobs,
        blobPath = blobPath,
        file = entry.file,
        forceUpload = false,
        dryRun = dryRun,
        t = ctx.terminal,
      )
      if (uploaded) {
        ctx.stats.untrackedUploadedCount++
      }
    }
  }

  private fun reconcileRemainingFirestoreDocs(
    allApps: List<DocumentSnapshot>,
    localEntries: List<LocalArtifactFile>,
    ctx: SyncContext,
  ) {
    val localByFilename = localEntries.groupBy { it.file.name }
    for (appDoc in allApps) {
      val appId = appDoc.id
      val appRef = appDoc.reference
      val docs = appRef.collection("artifacts").get().get().documents
      val nonJunk = pruneJunkDocs(docs, ctx)
      dedupeAndBindRemainingDocs(appRef, appId, nonJunk, localByFilename, ctx)
    }
  }

  private fun pruneJunkDocs(docs: List<DocumentSnapshot>, ctx: SyncContext): List<DocumentSnapshot> {
    val kept = mutableListOf<DocumentSnapshot>()
    for (doc in docs) {
      val fn = doc.getString("filename").orEmpty()
      if (ArtifactSyncSupport.isJunkArtifactFilename(fn)) {
        if (!dryRun) {
          doc.reference.delete().get()
        }
        ctx.stats.prunedJunkCount++
      } else {
        kept.add(doc)
      }
    }
    return kept
  }

  private fun dedupeAndBindRemainingDocs(
    appRef: DocumentReference,
    appId: String,
    docs: List<DocumentSnapshot>,
    localByFilename: Map<String, List<LocalArtifactFile>>,
    ctx: SyncContext,
  ) {
    val byFilename = docs.groupBy { it.getString("filename").orEmpty() }
    for ((fn, group) in byFilename) {
      if (fn.isNotBlank()) {
        val canonical = group.firstOrNull { ArtifactSyncSupport.hasCloudBinding(it) }
          ?: group.firstOrNull { ArtifactSyncSupport.hasAnyUrl(it) }
          ?: group.first()
        if (!dryRun) {
          group.filter { it.id != canonical.id }.forEach {
            it.reference.delete().get()
            ctx.stats.dedupedCount++
          }
        }
        if (!ArtifactSyncSupport.isGdocFilename(fn) && !ArtifactSyncSupport.hasCloudBinding(canonical)) {
          bindOrUploadSingleDoc(appRef, appId, fn, canonical, localByFilename, ctx)
        }
      }
    }
  }

  private fun bindOrUploadSingleDoc(
    appRef: DocumentReference,
    appId: String,
    fn: String,
    doc: DocumentSnapshot,
    localByFilename: Map<String, List<LocalArtifactFile>>,
    ctx: SyncContext,
  ) {
    val existingRemote = doc.getString("remoteUrl") ?: doc.getString("pdfRemoteUrl")
    val existingBlobPath = existingRemote
      ?.takeIf { it.startsWith("gs://${ctx.bucketName}/") }
      ?.removePrefix("gs://${ctx.bucketName}/")
    val targetBlobPath = existingBlobPath ?: "artifacts/$appId/$fn"
    val localFile = resolveLocalFileForDoc(doc, fn, localByFilename)

    if (targetBlobPath !in ctx.existingBlobs && localFile != null) {
      val uploaded = ArtifactSyncSupport.uploadBlobIfNeeded(
        ctx.bucket,
        ctx.bucketName,
        ctx.existingBlobs,
        targetBlobPath,
        localFile,
        forceUpload = false,
        dryRun = dryRun,
        t = ctx.terminal,
      )
      if (uploaded) {
        ctx.stats.uploadedCount++
      }
    }

    if (targetBlobPath in ctx.existingBlobs || (dryRun && localFile != null)) {
      if (!dryRun) {
        val update = mutableMapOf<String, Any?>(
          "remoteUrl" to "gs://${ctx.bucketName}/$targetBlobPath",
          "storage" to mapOf("bucket" to ctx.bucketName, "path" to targetBlobPath),
          "contentType" to ArtifactSyncSupport.contentTypeForName(fn),
          "updatedAt" to ctx.now,
        )
        if (localFile != null) {
          update["localPath"] = localFile.absolutePath
          update["size"] = localFile.length()
          update["sizeBytes"] = localFile.length()
          update["sha256"] = ArtifactSyncSupport.computeSha256(localFile)
          ArtifactSyncSupport.readInlineContent(localFile)?.let { update["content"] = it }
        }
        appRef.collection("artifacts").document(doc.id).set(update, SetOptions.merge()).get()
      }
      ctx.stats.boundOnlyCount++
    }
  }

  private fun resolveLocalFileForDoc(
    doc: DocumentSnapshot,
    fn: String,
    localByFilename: Map<String, List<LocalArtifactFile>>,
  ): File? {
    val lp = doc.getString("localPath")
    if (!lp.isNullOrBlank()) {
      val direct = File(lp)
      if (direct.isFile) {
        return direct
      }
    }
    return localByFilename[fn]?.lastOrNull()?.file
  }

  private fun printSummary(ctx: SyncContext) {
    val s = ctx.stats
    val prefix = if (dryRun) {
      "[dry-run] "
    } else {
      ""
    }
    ctx.terminal.println(
      green(
        "✓ ${prefix}Artifacts sync complete: found=${s.foundCount}, synced=${s.syncedCount}, " +
          "uploaded=${s.uploadedCount}, untrackedUploaded=${s.untrackedUploadedCount}, " +
          "boundUrls=${s.boundOnlyCount}, deduped=${s.dedupedCount}, prunedJunk=${s.prunedJunkCount}",
      ),
    )
  }

  /** Shared Firestore, cloud storage, and output handles for an artifact sync run. */
  private data class SyncContext(
    /** Remote Firestore client instance. */
    internal val db: Firestore,
    /** Target cloud storage bucket name. */
    internal val bucketName: String,
    /** Resolved storage bucket handle, or `null` if uploads are disabled or unavailable. */
    internal val bucket: Bucket?,
    /** Mutable set of blob paths already present in cloud storage. */
    internal val existingBlobs: MutableSet<String>,
    /** Timestamp recorded on created or updated artifact documents. */
    internal val now: Timestamp,
    /** Mutable counters tracking sync operations. */
    internal val stats: SyncStats,
    /** Terminal used for formatted status output. */
    internal val terminal: Terminal,
  )

  /** Mutable counters summarizing artifact discovery, upload, and cleanup totals. */
  private class SyncStats(
    /** Number of matched local artifact files discovered. */
    internal var foundCount: Int = 0,
    /** Number of artifact documents written or updated. */
    internal var syncedCount: Int = 0,
    /** Number of matched artifact blobs uploaded to cloud storage. */
    internal var uploadedCount: Int = 0,
    /** Number of untracked local blobs uploaded to cloud storage. */
    internal var untrackedUploadedCount: Int = 0,
    /** Number of existing documents bound to cloud storage without full re-sync. */
    internal var boundOnlyCount: Int = 0,
    /** Number of duplicate artifact documents removed. */
    internal var dedupedCount: Int = 0,
    /** Number of junk artifact documents pruned. */
    internal var prunedJunkCount: Int = 0,
  )
}

private fun findJobApplicationsDir(): File? {
  val envRoot = System.getenv("MISE_PROJECT_ROOT")
  if (!envRoot.isNullOrBlank()) {
    val cand = File(envRoot, "job-applications")
    if (cand.exists()) {
      return cand
    }
  }
  var current: File? = File(".").canonicalFile
  while (current != null) {
    val cand = File(current, "job-applications")
    if (cand.exists()) {
      return cand
    }
    current = current.parentFile
  }
  return null
}

private fun resolveFile(path: String): File {
  val f = File(path)
  if (f.isAbsolute || f.exists()) {
    return f
  }
  val envRoot = System.getenv("MISE_PROJECT_ROOT")
  if (!envRoot.isNullOrBlank()) {
    val cand = File(envRoot, path)
    if (cand.exists()) {
      return cand
    }
  }
  var current: File? = File(".").canonicalFile
  while (current != null) {
    val cand = File(current, path)
    if (cand.exists()) {
      return cand
    }
    current = current.parentFile
  }
  return f
}
