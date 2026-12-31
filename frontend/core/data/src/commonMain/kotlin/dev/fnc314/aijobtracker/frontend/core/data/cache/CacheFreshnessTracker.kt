package dev.fnc314.aijobtracker.frontend.core.data.cache

import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Coordinates time-to-live (TTL) freshness and explicit cache invalidation across feature caches,
 * persisting synchronization timestamps in [SettingsStorage] so freshness decisions survive process restarts.
 *
 * Repositories record successful remote synchronizations via [markFresh] and consult [isFresh]
 * before serving local Room or in-memory caches. Write paths call [invalidate] or [invalidatePrefix]
 * so downstream views (such as returning from application details to the list) immediately observe
 * updated remote or persisted state rather than stale cached rows.
 *
 * @property settingsStorage Persistent key-value store backing cold-start freshness timestamps.
 * @property clock Time source used to evaluate cache entry ages.
 */
public class CacheFreshnessTracker(private val settingsStorage: SettingsStorage, private val clock: Clock) {

  private val lastSyncedAt = mutableMapOf<String, Instant>()
  private val knownKeys = mutableSetOf<String>()

  init {
    hydrateKnownKeys()
  }

  /**
   * Returns `true` when [key] was marked fresh within [ttl] relative to [clock].
   *
   * Hydrates persisted timestamps from [settingsStorage] on cold start so valid local Room
   * caches do not trigger unnecessary immediate network fetches.
   *
   * @param key Logical cache key (for example [KEY_APPLICATIONS_LIST]).
   * @param ttl Maximum allowed age before the entry is considered stale.
   * @return `true` if a fresh timestamp exists and its elapsed age is strictly less than [ttl].
   */
  public fun isFresh(key: String, ttl: Duration): Boolean {
    val syncedAt = lastSyncedAt[key] ?: loadPersistedInstant(key)?.also { loaded ->
      lastSyncedAt[key] = loaded
      knownKeys.add(key)
    } ?: return false
    val age = clock.now() - syncedAt
    return age >= Duration.ZERO && age < ttl
  }

  /**
   * Returns the last recorded synchronization [Instant] for [key], or `null` if unknown or invalidated.
   *
   * @param key Logical cache key.
   * @return Persisted or in-memory sync timestamp, or `null`.
   */
  public fun lastSyncedAt(key: String): Instant? = lastSyncedAt[key] ?: loadPersistedInstant(key)?.also { loaded ->
    lastSyncedAt[key] = loaded
    knownKeys.add(key)
  }

  /**
   * Records [key] as freshly synchronized at the current [clock] instant in memory and [settingsStorage].
   *
   * @param key Logical cache key to mark fresh.
   */
  public fun markFresh(key: String) {
    val now = clock.now()
    lastSyncedAt[key] = now
    knownKeys.add(key)
    persistInstant(key, now)
    persistKnownKeys()
  }

  /**
   * Evicts freshness tracking for [key], forcing the next read to refresh from remote storage.
   *
   * @param key Logical cache key to invalidate.
   */
  public fun invalidate(key: String) {
    lastSyncedAt.remove(key)
    knownKeys.remove(key)
    clearPersistedInstant(key)
    persistKnownKeys()
  }

  /**
   * Evicts freshness tracking for every key starting with [prefix].
   *
   * @param prefix Key namespace prefix to invalidate.
   */
  public fun invalidatePrefix(prefix: String) {
    val keysToRemove = (lastSyncedAt.keys + knownKeys).filter { it.startsWith(prefix) }.distinct()
    keysToRemove.forEach { key ->
      lastSyncedAt.remove(key)
      knownKeys.remove(key)
      clearPersistedInstant(key)
    }
    if (keysToRemove.isNotEmpty()) {
      persistKnownKeys()
    }
  }

  /**
   * Evicts freshness tracking for all cached entries (for example on sign-out or manual cache reset).
   */
  public fun invalidateAll() {
    val allKeys = (lastSyncedAt.keys + knownKeys).distinct()
    lastSyncedAt.clear()
    knownKeys.clear()
    allKeys.forEach { clearPersistedInstant(it) }
    persistKnownKeys()
  }

  private fun hydrateKnownKeys() {
    val raw = settingsStorage.getString(STORAGE_KEYS_INDEX).orEmpty()
    if (raw.isBlank()) {
      return
    }
    raw.split(KEY_SEPARATOR)
      .filter { it.isNotBlank() }
      .forEach { knownKeys.add(it) }
  }

  private fun persistKnownKeys() {
    settingsStorage.putString(STORAGE_KEYS_INDEX, knownKeys.joinToString(KEY_SEPARATOR))
  }

  private fun loadPersistedInstant(key: String): Instant? {
    val rawMillis = settingsStorage.getString(storageKey(key))?.trim()
    if (rawMillis.isNullOrEmpty()) {
      return null
    }
    val epochMillis = rawMillis.toLongOrNull() ?: return null
    return Instant.fromEpochMilliseconds(epochMillis)
  }

  private fun persistInstant(key: String, instant: Instant) {
    settingsStorage.putString(storageKey(key), instant.toEpochMilliseconds().toString())
  }

  private fun clearPersistedInstant(key: String) {
    settingsStorage.putString(storageKey(key), "")
  }

  private fun storageKey(key: String): String = "$STORAGE_KEY_PREFIX$key"

  /**
   * Standard logical keys and default TTLs shared across frontend feature repositories.
   */
  public companion object {
    private const val STORAGE_KEY_PREFIX = "cache_freshness:"
    private const val STORAGE_KEYS_INDEX = "cache_freshness:__keys"
    private const val KEY_SEPARATOR = "\n"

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
