package dev.fnc314.aijobtracker.frontend.terminal.tracker

import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.firestore.Firestore
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.cloud.FirestoreClient
import dev.fnc314.aijobtracker.frontend.core.data.platform.RemotePlatform
import java.io.File
import java.io.IOException

/**
 * Terminal application controller coordinating Firestore access, offline cache fallback, and CLI submodes.
 */
internal object TerminalApp {
  private val t: Terminal = Terminal()

  /** Whether the terminal session is operating in offline cache-only mode. */
  internal var isOffline: Boolean = false
    private set

  private val repoRoot: File by lazy { TrackerStorageHelper.findRepoRoot() }

  private val firestore: Firestore? by lazy {
    if (System.getenv("TRACKER_SOURCE")?.lowercase() == "cache") {
      isOffline = true
      null
    } else {
      try {
        RemotePlatform.initialize()
        FirestoreClient.getFirestore(FirebaseApp.getInstance())
      } catch (e: IOException) {
        markOffline("Firestore init IO error: ${e.message}")
      } catch (e: FirebaseException) {
        markOffline("Firestore init Firebase error: ${e.message}")
      } catch (e: IllegalStateException) {
        markOffline("Firestore init state error: ${e.message}")
      } catch (e: IllegalArgumentException) {
        markOffline("Firestore init argument error: ${e.message}")
      }
    }
  }

  /** Active Firestore client instance, or `null` when operating offline. */
  internal val remoteInstance: Firestore? get() = firestore

  /**
   * Parses command-line arguments and dispatches to the requested tracker mode or interactive loop.
   */
  internal fun run(args: Array<String>) {
    val argsList = args.toList()
    if (dispatchSpecialMode(argsList)) {
      return
    }

    val opts = parseCliLaunchOptions(args)
    if (opts.forceCache) {
      isOffline = true
    }
    if (opts.singleCommand == "inspect" && opts.singleArg != null) {
      inspectApplication(opts.singleArg!!)
      return
    }
    if (opts.singleCommand == "list") {
      listApplications(
        openOnly = opts.openOnly,
        statusFilter = opts.statusFilter,
        tagFilter = opts.tagFilter,
        limit = opts.limitFilter,
      )
      return
    }

    TrackerPipelineView.interactiveLoop(
      t = t,
      initialOpenOnly = opts.openOnly,
      initialStatusFilter = opts.statusFilter,
      initialTagFilter = opts.tagFilter,
      initialLimit = opts.limitFilter,
    )
  }

  private fun dispatchSpecialMode(argsList: List<String>): Boolean = when {
    argsList.contains("--roadmap") || argsList.firstOrNull() == "roadmap" -> {
      TrackerLaunchHelper.launchRoadmapSubprocess(argsList.filter { it != "--roadmap" && it != "roadmap" })
      true
    }

    argsList.contains("--proposals") || argsList.firstOrNull() == "proposals" -> {
      runProposalsMode(autoYes = argsList.contains("-y") || argsList.contains("--yes"))
      true
    }

    argsList.contains("--emails") || argsList.firstOrNull() == "emails" -> {
      EmailsApp.run()
      true
    }

    else -> {
      false
    }
  }

  private fun parseCliLaunchOptions(args: Array<String>): CliLaunchOptions =
    TrackerLaunchHelper.parseCliLaunchOptions(args)

  /**
   * Fetches tracked job applications from Firestore or falls back to the local cache.
   */
  internal fun fetchApplications(
    openOnly: Boolean = false,
    statusFilter: String? = null,
    tagFilter: String? = null,
    forceCache: Boolean = false,
  ): List<ApplicationRecord> = TrackerRepository.fetchApplications(
    firestore = firestore,
    isOffline = isOffline,
    repoRoot = repoRoot,
    openOnly = openOnly,
    statusFilter = statusFilter,
    tagFilter = tagFilter,
    forceCache = forceCache,
    onOfflineFallback = { isOffline = true },
  )

  /**
   * Loads tracked job applications exclusively from the local cache file and marks the session offline.
   */
  internal fun loadApplicationsFromCache(
    openOnly: Boolean = false,
    statusFilter: String? = null,
    tagFilter: String? = null,
  ): List<ApplicationRecord> {
    isOffline = true
    return TrackerRepository.loadApplicationsFromCache(repoRoot, openOnly, statusFilter, tagFilter)
  }

  /**
   * Loads chronological timeline events for the given [applicationId].
   */
  internal fun loadTimelineEvents(applicationId: String): List<TimelineEventRecord> =
    TrackerRepository.loadTimelineEvents(
      firestore = firestore,
      isOffline = isOffline,
      repoRoot = repoRoot,
      applicationId = applicationId,
      onOfflineFallback = { isOffline = true },
    )

  /**
   * Loads staged Gmail sync proposals awaiting review.
   */
  internal fun loadPendingProposals(): List<ProposalRecord> = TrackerRepository.loadPendingProposals(
    firestore = firestore,
    isOffline = isOffline,
    repoRoot = repoRoot,
    onOfflineFallback = { isOffline = true },
  )

  /**
   * Runs the staged proposal review workflow, optionally auto-approving when [autoYes] is `true`.
   */
  internal fun runProposalsMode(autoYes: Boolean = false) {
    ProposalsReviewRunner.runProposalsMode(
      t = t,
      firestore = firestore,
      isOffline = isOffline,
      repoRoot = repoRoot,
      autoYes = autoYes,
      onOfflineFallback = { isOffline = true },
    )
  }

  /**
   * Fetches and renders the job application pipeline table using the provided filter and sort options.
   */
  internal fun listApplications(
    openOnly: Boolean = false,
    filterQuery: String? = null,
    statusFilter: String? = null,
    tagFilter: String? = null,
    limit: Int? = null,
    sortCol: String? = null,
  ) {
    val docs = fetchApplications(openOnly = openOnly, statusFilter = statusFilter, tagFilter = tagFilter)
    val pendingCount = runCatching { loadPendingProposals().size }.getOrDefault(0)
    TrackerPipelineView.listApplications(
      t = t,
      isOffline = isOffline,
      docsInput = docs,
      pendingProposalsCount = pendingCount,
      openOnly = openOnly,
      filterQuery = filterQuery,
      limit = limit,
      sortCol = sortCol,
    )
  }

  /**
   * Displays detailed metadata and timeline history for the specified [applicationId].
   */
  internal fun inspectApplication(applicationId: String) {
    val app = fetchApplications().find { it.id.equals(applicationId, ignoreCase = true) }
    val events = if (app != null) {
      loadTimelineEvents(app.id)
    } else {
      emptyList()
    }
    TrackerPipelineView.inspectApplication(t, app, applicationId, events)
  }

  /**
   * Opens the posting or application URL for [applicationId] in the system browser.
   */
  internal fun openBrowserUrl(applicationId: String): Boolean {
    val app = fetchApplications().find { it.id.equals(applicationId, ignoreCase = true) }
    return TrackerRepository.openBrowserUrl(app, applicationId, t)
  }

  /**
   * Queues a fit-score recalculation request for the specified [applicationId].
   */
  internal fun queueRecalculation(applicationId: String): Boolean {
    val app = fetchApplications().find { it.id.equals(applicationId, ignoreCase = true) }
    return TrackerRepository.queueRecalculation(app, applicationId, repoRoot, t)
  }

  /** Strips the `status:` prefix from a raw status value and converts it to uppercase. */
  internal fun cleanStatus(raw: String): String = raw.removePrefix("status:").uppercase()

  /** Strips the `channel:` prefix from a raw channel identifier. */
  internal fun cleanChannel(raw: String): String = raw.removePrefix("channel:")

  /** Strips the `actor:` prefix from a raw timeline actor identifier. */
  internal fun cleanActor(raw: String): String = raw.removePrefix("actor:")

  /** Strips the `event:` prefix from a raw timeline event type. */
  internal fun cleanType(raw: String): String = raw.removePrefix("event:")

  /** Normalizes a status string to the canonical lowercase `status:`-prefixed key. */
  internal fun normalizeStatusKey(status: String): String {
    val s = status.lowercase()
    return if (s.startsWith("status:")) {
      s
    } else {
      "status:$s"
    }
  }

  private fun markOffline(reason: String): Firestore? {
    System.err.println("Warning: $reason; falling back to cache")
    isOffline = true
    return null
  }
}

/** Parsed CLI flags and environment defaults for launching the tracker terminal UI. */
private class CliLaunchOptions(
  /** Whether to restrict initial listing to open applications. */
  internal var openOnly: Boolean = System.getenv("TRACKER_FILTER_OPEN") == "1",
  /** Optional initial status filter from environment or CLI flags. */
  internal var statusFilter: String? = System.getenv("TRACKER_FILTER_STATUS"),
  /** Optional initial tag filter from environment or CLI flags. */
  internal var tagFilter: String? = System.getenv("TRACKER_FILTER_TAG"),
  /** Optional row display limit from environment or CLI flags. */
  internal var limitFilter: Int? = System.getenv("TRACKER_FILTER_LIMIT")?.toIntOrNull(),
  /** Whether to force offline cache-backed reads. */
  internal var forceCache: Boolean = System.getenv("TRACKER_SOURCE")?.lowercase() == "cache",
  /** Optional one-shot command name supplied on the CLI. */
  internal var singleCommand: String? = null,
  /** Optional argument accompanying [singleCommand]. */
  internal var singleArg: String? = null,
)

private object TrackerLaunchHelper {
  /** Builds if necessary and launches the roadmap terminal subprocess with [roadmapArgs]. */
  internal fun launchRoadmapSubprocess(roadmapArgs: List<String>) {
    val root = generateSequence(File("").absoluteFile) { it.parentFile }
      .firstOrNull { File(it, "ROADMAP.md").exists() } ?: File(".")
    val roadmapBin = File(
      root,
      "internal/apps/terminal/roadmap/build/install/apps-terminal-roadmap/bin/apps-terminal-roadmap",
    )
    if (!roadmapBin.exists()) {
      val gradlew = File(root, "gradlew")
      ProcessBuilder(gradlew.absolutePath, ":internal:apps-terminal-roadmap:installDist")
        .directory(root)
        .inheritIO()
        .start()
        .waitFor()
    }
    if (roadmapBin.exists()) {
      ProcessBuilder(listOf(roadmapBin.absolutePath) + roadmapArgs)
        .directory(root)
        .inheritIO()
        .start()
        .waitFor()
    } else {
      System.err.println("Error: Roadmap binary not found at ${roadmapBin.absolutePath}")
    }
  }

  /** Parses CLI [args] into a [CliLaunchOptions] instance seeded from environment defaults. */
  internal fun parseCliLaunchOptions(args: Array<String>): CliLaunchOptions {
    val opts = CliLaunchOptions()
    var i = 0
    while (i < args.size) {
      val next = args.getOrNull(i + 1)
      val consumedExtra = applyCliArg(opts, args[i], next)
      i += if (consumedExtra) {
        2
      } else {
        1
      }
    }
    return opts
  }

  private fun applyCliArg(
    opts: CliLaunchOptions,
    arg: String,
    next: String?,
  ): Boolean = when (arg) {
    "--open", "open" -> {
      opts.openOnly = true
      false
    }

    "--cache" -> {
      opts.forceCache = true
      false
    }

    "--status" -> {
      opts.statusFilter = next
      next != null
    }

    "--tag" -> {
      opts.tagFilter = next
      next != null
    }

    "--limit" -> {
      opts.limitFilter = next?.toIntOrNull()
      next != null
    }

    "inspect", "get" -> {
      opts.singleCommand = "inspect"
      opts.singleArg = next
      next != null
    }

    "list" -> {
      opts.singleCommand = "list"
      false
    }

    else -> {
      if (!arg.startsWith("-") && opts.singleCommand == null) {
        opts.singleCommand = arg
      }
      false
    }
  }
}
