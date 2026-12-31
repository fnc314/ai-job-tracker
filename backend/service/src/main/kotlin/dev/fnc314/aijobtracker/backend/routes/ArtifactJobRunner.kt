package dev.fnc314.aijobtracker.backend.routes

import com.google.cloud.Timestamp
import com.google.cloud.firestore.SetOptions
import com.google.firebase.cloud.StorageClient
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.backend.ai.client.ArtifactDraftingService
import dev.fnc314.aijobtracker.backend.ai.client.DraftingRequest
import dev.fnc314.aijobtracker.backend.ai.client.DraftingResponse
import dev.fnc314.aijobtracker.backend.compilation.DocumentCompilerService
import dev.fnc314.aijobtracker.backend.enrichment.BrandColorResolver
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.parser.StatusNormalizer
import dev.fnc314.aijobtracker.records.parser.SubmissionImmutableException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val POSTING_SUMMARY_MAX_CHARS: Int = 2000

/**
 * Executes asynchronous artifact drafting, compilation, storage uploads, and application persistence.
 */
internal object ArtifactJobRunner {
  private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val jobs = ConcurrentHashMap<String, ArtifactJobSnapshot>()

  /** Fetches the current Firestore `status` field for [applicationId], or `null` if unavailable. */
  internal fun fetchApplicationStatus(applicationId: String): String? = runCatching {
    BackendService.remoteDatabase
      .collection("applications")
      .document(applicationId)
      .get()
      .get()
      .takeIf { it.exists() }
      ?.getString("status")
  }.getOrNull()

  /** Throws [SubmissionImmutableException] if [applicationId] is in a post-submission locked status. */
  internal fun assertMutableForSubmissionArtifacts(applicationId: String, persistToRemote: Boolean) {
    if (!persistToRemote && ApplyPipelineCoordinator.applicationStatusLookup === ::fetchApplicationStatus) {
      return
    }
    val currentStatus = ApplyPipelineCoordinator.applicationStatusLookup(applicationId)
    if (StatusNormalizer.isSubmissionLocked(currentStatus)) {
      throw SubmissionImmutableException(
        "Application '$applicationId' is in post-submission status '$currentStatus'; " +
          "HR-visible submission artifacts (CV, cover letter, application answers, posting) are immutable.",
      )
    }
  }

  /** Launches asynchronous CV, cover letter, and outcome artifact drafting and returns the accepted handle. */
  internal fun startArtifactGenerationJob(
    applicationId: String,
    company: String,
    role: String,
    postingText: String,
    draftingService: ArtifactDraftingService,
    compilerService: DocumentCompilerService,
    persistToRemote: Boolean,
    outputRootDir: File,
  ): ArtifactJobAcceptedResponse {
    assertMutableForSubmissionArtifacts(applicationId, persistToRemote)
    val jobId = "job_art_${UUID.randomUUID()}"
    val initialSnapshot = ArtifactJobSnapshot(
      jobId = jobId,
      applicationId = applicationId,
      status = "IN_PROGRESS",
      updatedAt = Instant.now().toString(),
    )
    jobs[jobId] = initialSnapshot

    if (persistToRemote) {
      val _ = runCatching {
        RankedApplicationStore.transitionApplicationStatus(
          applicationId = applicationId,
          newStatus = "DRAFTING",
          note = "Started background tailored CV and cover letter drafting ($jobId).",
        )
        writeArtifactJobDocument(initialSnapshot)
      }
    }

    backgroundScope.launch {
      executeArtifactJob(
        ArtifactExecutionParams(
          jobId = jobId,
          applicationId = applicationId,
          company = company,
          role = role,
          postingText = postingText,
          draftingService = draftingService,
          compilerService = compilerService,
          persistToRemote = persistToRemote,
          outputRootDir = outputRootDir,
        ),
      )
    }

    return ArtifactJobAcceptedResponse(
      jobId = jobId,
      status = "DRAFTING",
      applicationId = applicationId,
    )
  }

  /** Executes drafting, LaTeX compilation, and optional remote persistence for [params]. */
  internal suspend fun executeArtifactJob(params: ArtifactExecutionParams): ArtifactJobSnapshot {
    assertMutableForSubmissionArtifacts(params.applicationId, params.persistToRemote)
    if (params.persistToRemote) {
      val _ = runCatching {
        RankedApplicationStore.transitionApplicationStatus(
          applicationId = params.applicationId,
          newStatus = "DRAFTING",
          note = "Tailoring CV and cover letter sources (${params.jobId}).",
        )
      }
    }
    val prominentColor = BrandColorResolver.resolve(params.company)
    val draftedResult = params.draftingService(
      DraftingRequest(
        applicationId = params.applicationId,
        company = params.company,
        role = params.role,
        postingText = params.postingText,
        prominentColor = prominentColor,
      ),
    )

    val context = prepareArtifactPaths(params)
    val compiledOutcome = draftedResult.fold(
      onSuccess = { drafted -> compileDraftedArtifacts(params, context, drafted) },
      onFailure = { err ->
        CompiledArtifactOutcome(
          snapshot = ArtifactJobSnapshot(
            jobId = params.jobId,
            applicationId = params.applicationId,
            status = "FAILED",
            error = err.message ?: "Artifact drafting failed",
            updatedAt = Instant.now().toString(),
          ),
        )
      },
    )

    jobs[params.jobId] = compiledOutcome.snapshot
    if (params.persistToRemote) {
      persistCompletedJob(params, context, compiledOutcome)
    }
    return compiledOutcome.snapshot
  }

  private fun prepareArtifactPaths(params: ArtifactExecutionParams): ArtifactPathContext {
    val dateDir = LocalDate.now().toString()
    val companySlug = DocumentIdGenerator.slug(params.company, "company")
    val roleSlug = DocumentIdGenerator.slug(params.role, "role")
    val artifactDir = File(params.outputRootDir, "$companySlug/$roleSlug/$dateDir").apply { mkdirs() }
    val fileStem = "${companySlug.replace('-', '_')}_${roleSlug.replace('-', '_')}"
    val outcomeContent = buildString {
      appendLine("# Job Application: ${params.company} — ${params.role}")
      appendLine()
      appendLine("**Date:** $dateDir")
      appendLine("**Application ID:** ${params.applicationId}")
      appendLine()
      appendLine("## Job Posting Summary")
      appendLine(params.postingText.take(POSTING_SUMMARY_MAX_CHARS))
    }.trimEnd()
    return ArtifactPathContext(
      artifactDir = artifactDir,
      fileStem = fileStem,
      cvBaseName = "main_$fileStem",
      coverBaseName = "cover_$fileStem",
      outcomeContent = outcomeContent,
    )
  }

  private suspend fun compileDraftedArtifacts(
    params: ArtifactExecutionParams,
    context: ArtifactPathContext,
    drafted: DraftingResponse,
  ): CompiledArtifactOutcome {
    val cvTypFile = File(context.artifactDir, "${context.cvBaseName}.typ").apply { writeText(drafted.cvSource) }
    val coverTypFile = File(
      context.artifactDir,
      "${context.coverBaseName}.typ",
    ).apply { writeText(drafted.coverLetterSource) }
    val outcomeFile = File(context.artifactDir, "outcome.md").apply { writeText(context.outcomeContent) }

    val cvDest = compileTypstTarget(
      params.compilerService,
      drafted.cvSource,
      context.artifactDir,
      context.cvBaseName,
      cvTypFile,
    )
    val coverDest = compileTypstTarget(
      params.compilerService,
      drafted.coverLetterSource,
      context.artifactDir,
      context.coverBaseName,
      coverTypFile,
    )

    val snapshot = ArtifactJobSnapshot(
      jobId = params.jobId,
      applicationId = params.applicationId,
      status = "SUCCESS",
      cvArtifactId = "cv_${context.fileStem}",
      cvPdfUrl = cvDest,
      coverLetterArtifactId = "cover_${context.fileStem}",
      coverLetterPdfUrl = coverDest,
      outcomeArtifactId = "outcome_${context.fileStem}",
      outcomeUrl = outcomeFile.path,
      updatedAt = Instant.now().toString(),
    )
    return CompiledArtifactOutcome(
      snapshot = snapshot,
      cvSource = drafted.cvSource,
      coverSource = drafted.coverLetterSource,
    )
  }

  private suspend fun compileTypstTarget(
    compilerService: DocumentCompilerService,
    typstSource: String,
    artifactDir: File,
    baseName: String,
    fallbackTypFile: File,
  ): String {
    val result = runCatching { compilerService.compileTypst(typstSource, "$baseName.pdf").first() }.getOrNull()
    val artifactUrl = result?.artifactUrl
    if (result?.success == true && !artifactUrl.isNullOrBlank()) {
      val out = File(artifactDir, "$baseName.pdf")
      val _ = runCatching { File(artifactUrl).copyTo(out, overwrite = true) }
      return out.path
    }
    return fallbackTypFile.path
  }

  private fun persistCompletedJob(
    params: ArtifactExecutionParams,
    context: ArtifactPathContext,
    outcome: CompiledArtifactOutcome,
  ) {
    val _ = runCatching {
      val snapshot = outcome.snapshot
      writeArtifactJobDocument(snapshot)
      if (snapshot.status != "SUCCESS") {
        return@runCatching
      }

      val postingFile = File(context.artifactDir, "job-posting.md").apply { writeText(params.postingText) }
      val uploadTargets = listOfNotNull(
        snapshot.cvPdfUrl,
        snapshot.coverLetterPdfUrl,
        snapshot.outcomeUrl,
        postingFile.path,
      ).map(::File).filter { it.isFile }.distinctBy { it.absolutePath }

      val remoteUrls = uploadArtifactBlobs(params.applicationId, uploadTargets)
      writeArtifactSubcollectionDocuments(
        params.applicationId,
        context,
        outcome,
        postingFile.path,
        params.postingText,
        remoteUrls,
      )

      val (nextStatus, note) = if (remoteUrls.size == uploadTargets.size) {
        "DRAFTED" to "Tailored CV and cover letter drafted; ${remoteUrls.size} artifacts uploaded (${params.jobId})."
      } else {
        "DRAFTING" to
          "Remained DRAFTING: uploaded ${remoteUrls.size}/${uploadTargets.size} artifacts (${params.jobId})."
      }
      RankedApplicationStore.transitionApplicationStatus(
        applicationId = params.applicationId,
        newStatus = nextStatus,
        note = note,
      )
    }
  }

  private fun uploadArtifactBlobs(applicationId: String, files: List<File>): Map<String, String> {
    val bucketName = System.getenv("TRACKER_BUCKET") ?: "dev-fnc314-ai-job-tracker-artifacts"
    val bucket = runCatching { StorageClient.getInstance().bucket(bucketName) }.getOrNull() ?: return emptyMap()
    return files.mapNotNull { file ->
      runCatching {
        val blobPath = "artifacts/$applicationId/${file.name}"
        bucket.create(blobPath, file.readBytes(), contentTypeFor(file.name))
        file.name to "gs://$bucketName/$blobPath"
      }.getOrNull()
    }.toMap()
  }

  private fun contentTypeFor(name: String): String = when (name.substringAfterLast('.').lowercase()) {
    "pdf" -> "application/pdf"
    "md" -> "text/markdown"
    "tex" -> "text/x-tex"
    else -> "application/octet-stream"
  }

  private fun writeArtifactSubcollectionDocuments(
    applicationId: String,
    context: ArtifactPathContext,
    outcome: CompiledArtifactOutcome,
    postingPath: String,
    postingContent: String,
    remoteUrls: Map<String, String>,
  ) {
    val db = BackendService.remoteDatabase
    val artifactsCol = db.collection("applications").document(applicationId).collection("artifacts")
    val entries = buildArtifactEntries(applicationId, context, outcome, postingPath, postingContent)
    entries.forEach { data ->
      val id = data["artifactId"] as String
      val localName = File(data["localPath"] as String).name
      val pdfName = localName.substringBeforeLast('.') + ".pdf"
      val enriched: MutableMap<String, Any> = data.toMutableMap()
      (remoteUrls[localName] ?: remoteUrls[data["filename"] as String])?.let { enriched["remoteUrl"] = it }
      remoteUrls[pdfName]?.let { enriched["pdfRemoteUrl"] = it }
      artifactsCol.document(id).set(enriched as Map<String, Any>, SetOptions.merge()).get()
      val kind = data["kind"] as? String
      if (kind in SINGLETON_ARTIFACT_KINDS) {
        artifactsCol.whereEqualTo("kind", kind).get().get().documents
          .filter { it.id != id }
          .forEach { it.reference.delete().get() }
      }
    }
  }

  private val SINGLETON_ARTIFACT_KINDS = setOf(
    "artifact:outcome",
    "artifact:cover-letter",
    "artifact:cv",
    "artifact:questions",
  )

  private fun buildArtifactEntries(
    applicationId: String,
    context: ArtifactPathContext,
    outcome: CompiledArtifactOutcome,
    postingPath: String,
    postingContent: String,
  ): List<Map<String, Any>> {
    val now = Timestamp.now()
    val snapshot = outcome.snapshot
    return listOf(
      artifactEntry(
        artifactId = snapshot.cvArtifactId ?: "cv_${context.fileStem}",
        applicationId = applicationId,
        kind = "artifact:cv",
        filename = "${context.cvBaseName}.pdf",
        contentType = "application/pdf",
        localPath = snapshot.cvPdfUrl ?: File(context.artifactDir, "${context.cvBaseName}.pdf").path,
        content = "",
        createdAt = now,
      ),
      artifactEntry(
        artifactId = snapshot.coverLetterArtifactId ?: "cover_${context.fileStem}",
        applicationId = applicationId,
        kind = "artifact:cover-letter",
        filename = "${context.coverBaseName}.pdf",
        contentType = "application/pdf",
        localPath = snapshot.coverLetterPdfUrl ?: File(context.artifactDir, "${context.coverBaseName}.pdf").path,
        content = "",
        createdAt = now,
      ),
      artifactEntry(
        artifactId = snapshot.outcomeArtifactId ?: "outcome_${context.fileStem}",
        applicationId = applicationId,
        kind = "artifact:outcome",
        filename = "outcome.md",
        contentType = "text/markdown",
        localPath = snapshot.outcomeUrl ?: File(context.artifactDir, "outcome.md").path,
        content = context.outcomeContent,
        createdAt = now,
      ),
      artifactEntry(
        artifactId = "posting_$applicationId",
        applicationId = applicationId,
        kind = "artifact:posting",
        filename = "job-posting.md",
        contentType = "text/markdown",
        localPath = postingPath,
        content = postingContent,
        createdAt = now,
      ),
    )
  }

  private fun artifactEntry(
    artifactId: String,
    applicationId: String,
    kind: String,
    filename: String,
    contentType: String,
    localPath: String,
    content: String,
    createdAt: Timestamp,
  ): Map<String, Any> = mapOf(
    "artifactId" to artifactId,
    "applicationId" to applicationId,
    "kind" to kind,
    "filename" to filename,
    "contentType" to contentType,
    "localPath" to localPath,
    "content" to content,
    "size" to content.length.toLong(),
    "createdAt" to createdAt,
  )

  /** Returns the cached or Firestore-persisted [ArtifactJobSnapshot] for [jobId], if found. */
  internal fun getJobSnapshot(jobId: String): ArtifactJobSnapshot? {
    jobs[jobId]?.let { return it }
    return runCatching {
      val doc = BackendService.remoteDatabase.collection("artifact_jobs").document(jobId).get().get()
      val data = if (doc.exists()) {
        doc.data
      } else {
        null
      }
      data?.let {
        ArtifactJobSnapshot(
          jobId = it["jobId"] as? String ?: jobId,
          applicationId = it["applicationId"] as? String ?: "",
          status = it["status"] as? String ?: "PENDING",
          cvArtifactId = it["cvArtifactId"] as? String,
          cvPdfUrl = it["cvPdfUrl"] as? String,
          coverLetterArtifactId = it["coverLetterArtifactId"] as? String,
          coverLetterPdfUrl = it["coverLetterPdfUrl"] as? String,
          outcomeArtifactId = it["outcomeArtifactId"] as? String,
          outcomeUrl = it["outcomeUrl"] as? String,
          error = it["error"] as? String,
          updatedAt = it["updatedAt"] as? String ?: Instant.now().toString(),
        )
      }
    }.getOrNull()
  }

  private fun writeArtifactJobDocument(snapshot: ArtifactJobSnapshot) {
    val db = BackendService.remoteDatabase
    val data = buildMap<String, Any?> {
      put("jobId", snapshot.jobId)
      put("applicationId", snapshot.applicationId)
      put("status", snapshot.status)
      put("cvArtifactId", snapshot.cvArtifactId)
      put("cvPdfUrl", snapshot.cvPdfUrl)
      put("coverLetterArtifactId", snapshot.coverLetterArtifactId)
      put("coverLetterPdfUrl", snapshot.coverLetterPdfUrl)
      put("outcomeArtifactId", snapshot.outcomeArtifactId)
      put("outcomeUrl", snapshot.outcomeUrl)
      put("error", snapshot.error)
      put("updatedAt", snapshot.updatedAt)
    }
    db.collection("artifact_jobs").document(snapshot.jobId).set(data, SetOptions.merge()).get()
  }

  /** Bundled execution parameters for running a single artifact generation job. */
  internal data class ArtifactExecutionParams(
    /** Unique identifier for the artifact generation job. */
    internal val jobId: String,
    /** Associated application document identifier. */
    internal val applicationId: String,
    /** Target hiring company display name. */
    internal val company: String,
    /** Target job role title. */
    internal val role: String,
    /** Cleaned job posting text used as drafting context. */
    internal val postingText: String,
    /** Service responsible for generating tailored LaTeX sources. */
    internal val draftingService: ArtifactDraftingService,
    /** Compiler service used to render LaTeX sources to PDFs. */
    internal val compilerService: DocumentCompilerService,
    /** Whether compiled artifacts and job status should be persisted to Firestore/GCS. */
    internal val persistToRemote: Boolean,
    /** Local root directory under which generated artifact files are written. */
    internal val outputRootDir: File,
  )

  /** Computed local filesystem paths and naming stems for a single artifact run. */
  private data class ArtifactPathContext(
    /** Target directory for all generated artifacts of this run. */
    internal val artifactDir: File,
    /** Sanitized `<company>_<role>` stem used for artifact filenames and IDs. */
    internal val fileStem: String,
    /** Base filename (without extension) for the tailored CV document. */
    internal val cvBaseName: String,
    /** Base filename (without extension) for the tailored cover letter document. */
    internal val coverBaseName: String,
    /** Markdown contents rendered to `outcome.md`. */
    internal val outcomeContent: String,
  )

  /** Combined outcome of Typst drafting and PDF compilation for an artifact job. */
  private data class CompiledArtifactOutcome(
    /** Resulting job snapshot reflecting compilation success or failure. */
    internal val snapshot: ArtifactJobSnapshot,
    /** Generated Typst source for the CV, if drafting succeeded. */
    internal val cvSource: String = "",
    /** Generated Typst source for the cover letter, if drafting succeeded. */
    internal val coverSource: String = "",
  )
}
