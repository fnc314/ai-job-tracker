package dev.fnc314.aijobtracker.frontend.terminal.tracker

import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.firestore.Firestore
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.cloud.FirestoreClient
import dev.fnc314.aijobtracker.frontend.core.data.platform.RemotePlatform
import java.io.File
import java.io.IOException

internal object TerminalApp {
    private val t: Terminal = Terminal()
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

    internal val remoteInstance: Firestore? get() = firestore

    internal fun run(args: Array<String>) {
        val argsList = args.toList()
        if (dispatchSpecialMode(argsList)) return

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
        else -> false
    }

    private fun parseCliLaunchOptions(args: Array<String>): CliLaunchOptions =
        TrackerLaunchHelper.parseCliLaunchOptions(args)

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

    internal fun loadApplicationsFromCache(
        openOnly: Boolean = false,
        statusFilter: String? = null,
        tagFilter: String? = null,
    ): List<ApplicationRecord> {
        isOffline = true
        return TrackerRepository.loadApplicationsFromCache(repoRoot, openOnly, statusFilter, tagFilter)
    }

    internal fun loadTimelineEvents(applicationId: String): List<TimelineEventRecord> =
        TrackerRepository.loadTimelineEvents(
            firestore = firestore,
            isOffline = isOffline,
            repoRoot = repoRoot,
            applicationId = applicationId,
            onOfflineFallback = { isOffline = true },
        )

    internal fun loadPendingProposals(): List<ProposalRecord> =
        TrackerRepository.loadPendingProposals(
            firestore = firestore,
            isOffline = isOffline,
            repoRoot = repoRoot,
            onOfflineFallback = { isOffline = true },
        )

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

    internal fun inspectApplication(applicationId: String) {
        val app = fetchApplications().find { it.id.equals(applicationId, ignoreCase = true) }
        val events = if (app != null) loadTimelineEvents(app.id) else emptyList()
        TrackerPipelineView.inspectApplication(t, app, applicationId, events)
    }

    internal fun openBrowserUrl(applicationId: String): Boolean {
        val app = fetchApplications().find { it.id.equals(applicationId, ignoreCase = true) }
        return TrackerRepository.openBrowserUrl(app, applicationId, t)
    }

    internal fun queueRecalculation(applicationId: String): Boolean {
        val app = fetchApplications().find { it.id.equals(applicationId, ignoreCase = true) }
        return TrackerRepository.queueRecalculation(app, applicationId, repoRoot, t)
    }

    internal fun cleanStatus(raw: String): String = raw.removePrefix("status:").uppercase()
    internal fun cleanChannel(raw: String): String = raw.removePrefix("channel:")
    internal fun cleanActor(raw: String): String = raw.removePrefix("actor:")
    internal fun cleanType(raw: String): String = raw.removePrefix("event:")

    internal fun normalizeStatusKey(status: String): String {
        val s = status.lowercase()
        return if (s.startsWith("status:")) s else "status:$s"
    }

    private fun markOffline(reason: String): Firestore? {
        System.err.println("Warning: $reason; falling back to cache")
        isOffline = true
        return null
    }
}

private data class CliLaunchOptions(
    var openOnly: Boolean = System.getenv("TRACKER_FILTER_OPEN") == "1",
    var statusFilter: String? = System.getenv("TRACKER_FILTER_STATUS"),
    var tagFilter: String? = System.getenv("TRACKER_FILTER_TAG"),
    var limitFilter: Int? = System.getenv("TRACKER_FILTER_LIMIT")?.toIntOrNull(),
    var forceCache: Boolean = System.getenv("TRACKER_SOURCE")?.lowercase() == "cache",
    var singleCommand: String? = null,
    var singleArg: String? = null,
)

private object TrackerLaunchHelper {
    fun launchRoadmapSubprocess(roadmapArgs: List<String>) {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "ROADMAP.md").exists() } ?: File(".")
        val roadmapBin = File(root, "internal/apps/terminal/roadmap/build/install/apps-terminal-roadmap/bin/apps-terminal-roadmap")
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

    fun parseCliLaunchOptions(args: Array<String>): CliLaunchOptions {
        val opts = CliLaunchOptions()
        var i = 0
        while (i < args.size) {
            val next = args.getOrNull(i + 1)
            val consumedExtra = applyCliArg(opts, args[i], next)
            i += if (consumedExtra) 2 else 1
        }
        return opts
    }

    private fun applyCliArg(opts: CliLaunchOptions, arg: String, next: String?): Boolean = when (arg) {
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
