package dev.fnc314.aijobtracker.frontend.core.data.cache

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Coordinates time-to-live (TTL) freshness and explicit cache invalidation across feature caches.
 *
 * Repositories record successful remote synchronizations via [markFresh] and consult [isFresh]
 * before serving local Room or in-memory caches. Write paths call [invalidate] or [invalidatePrefix]
 * so downstream views (such as returning from application details to the list) immediately observe
 * updated remote or persisted state rather than stale cached rows.
 *
 * @property clock Time source used to evaluate cache entry ages. Defaults to [Clock.System].
 */
public class CacheFreshnessTracker(private val clock: Clock = Clock.System) {

  private val lastSyncedAt = mutableMapOf<String, Instant>()

  /**
   * Returns `true` when [key] was marked fresh within [ttl] relative to [clock].
   *
   * @param key Logical cache key (for example [CacheKeys.APPLICATIONS_LIST]).
   * @param ttl Maximum allowed age before the entry is considered stale.
   * @return `true` if a fresh timestamp exists and its elapsed age is strictly less than [ttl].
   */
  public fun isFresh(key: String, ttl: Duration): Boolean {
    val syncedAt = lastSyncedAt[key] ?: return false
    val age = clock.now() - syncedAt
    return age < ttl
  }

  /**
   * Records [key] as freshly synchronized at the current [clock] instant.
   *
   * @param key Logical cache key to mark fresh.
   */
  public fun markFresh(key: String) {
    lastSyncedAt[key] = clock.now()
  }

  /**
   * Evicts freshness tracking for [key], forcing the next read to refresh from remote storage.
   *
   * @param key Logical cache key to invalidate.
   */
  public fun invalidate(key: String) {
    lastSyncedAt.remove(key)
  }

  /**
   * Evicts freshness tracking for every key starting with [prefix].
   *
   * @param prefix Key namespace prefix to invalidate.
   */
  public fun invalidatePrefix(prefix: String) {
    val keysToRemove = lastSyncedAt.keys.filter { it.startsWith(prefix) }
    keysToRemove.forEach { lastSyncedAt.remove(it) }
  }

  /**
   * Evicts freshness tracking for all cached entries (for example on manual full refresh or sign-out).
   */
  public fun invalidateAll() {
    lastSyncedAt.clear()
  }

  /**
   * Standard logical keys and default TTLs shared across frontend feature repositories.
   */
  public companion object {
    /** Cache key for the full job applications list. */
    public const val KEY_APPLICATIONS_LIST: String = "applications:list"

    /** Cache key prefix for single job application detail records. */
    public const val PREFIX_APPLICATION_DETAIL: String = "applications:detail:"

    /** Cache key for the normalized companies list. */
    public const val KEY_COMPANIES_LIST: String = "companies:list"

    /** Cache key prefix for application artifact collections. */
    public const val PREFIX_APPLICATION_ARTIFACTS: String = "applications:artifacts:"

    /** Default freshness TTL for applications list and detail views. */
    public val DEFAULT_APPLICATIONS_TTL: Duration = 5.minutes

    /** Default freshness TTL for company directory metadata. */
    public val DEFAULT_COMPANIES_TTL: Duration = 30.minutes

    /** Default freshness TTL for application artifact listings. */
    public val DEFAULT_ARTIFACTS_TTL: Duration = 15.minutes

    /**
     * Builds the logical cache key for an individual application detail record.
     *
     * @param applicationId Application slug or UUID identifier.
     * @return Namespaced cache key.
     */
    public fun applicationDetailKey(applicationId: String): String = "$PREFIX_APPLICATION_DETAIL$applicationId"

    /**
     * Builds the logical cache key for an application's artifact list.
     *
     * @param applicationId Application slug or UUID identifier.
     * @return Namespaced cache key.
     */
    public fun applicationArtifactsKey(applicationId: String): String = "$PREFIX_APPLICATION_ARTIFACTS$applicationId"
  }
}
