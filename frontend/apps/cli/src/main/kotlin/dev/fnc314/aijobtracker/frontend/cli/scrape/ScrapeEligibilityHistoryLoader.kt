package dev.fnc314.aijobtracker.frontend.cli.scrape

import com.google.cloud.firestore.FirestoreException
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException

/**
 * Loads historical scraped postings, tracked applications, and local seen entries for eligibility checks.
 */
internal object ScrapeEligibilityHistoryLoader {
  /** Fetches remote history from [remoteStore] and combines it with [seenEntries], recording non-fatal warnings. */
  internal fun load(
    remoteStore: ScrapeReviewRemoteStore,
    seenEntries: List<RawSeenJobEntry>,
  ): ScrapeEligibilityHistory {
    val warnings = mutableListOf<String>()
    val firestorePostings = fetch("Firestore scrape history", warnings, remoteStore::fetchPostings)
    val applications = fetch("tracked applications", warnings, remoteStore::fetchApplications)
    return ScrapeEligibilityHistory(
      firestorePostings = firestorePostings,
      seenEntries = seenEntries,
      applications = applications,
      warnings = warnings,
    )
  }

  private fun <T> fetch(
    label: String,
    warnings: MutableList<String>,
    source: () -> List<T>,
  ): List<T> = try {
    source()
  } catch (interrupted: InterruptedException) {
    Thread.currentThread().interrupt()
    throw CancellationException("Loading $label was interrupted.").apply { initCause(interrupted) }
  } catch (exception: ExecutionException) {
    warning(label, exception, warnings)
  } catch (exception: FirestoreException) {
    warning(label, exception, warnings)
  } catch (exception: IllegalStateException) {
    warning(label, exception, warnings)
  }

  private fun <T> warning(
    label: String,
    exception: Exception,
    warnings: MutableList<String>,
  ): List<T> {
    warnings.add("Could not load $label: ${exception.message ?: exception.javaClass.simpleName}")
    return emptyList()
  }
}
