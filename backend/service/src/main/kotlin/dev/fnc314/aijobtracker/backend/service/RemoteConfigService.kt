package dev.fnc314.aijobtracker.backend.service

import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.ParameterValue
import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant

/**
 * Snapshot of active Firebase Remote Config parameters served to JVM/Desktop clients
 * and used as fallback defaults for backend scoring configuration.
 *
 * @property navBackStackBehavior Default top-level navigation back-stack behavior.
 * @property themeSeedColorHex Default Material 3 theme seed color hex string.
 * @property appIconVariant Default application icon variant.
 * @property scrapeScoringWeightsJson Raw JSON string for default `/scrape` [ScoringWeights].
 * @property fetchedAt ISO-8601 timestamp when the snapshot was resolved.
 * @property source Resolution source indicator (`REMOTE_CONFIG` or `DEFAULT`).
 */
@Serializable
public data class RemoteConfigSnapshot(
  public val navBackStackBehavior: String = DEFAULT_NAV_BACK_STACK_BEHAVIOR,
  public val themeSeedColorHex: String = DEFAULT_THEME_SEED_COLOR_HEX,
  public val appIconVariant: String = DEFAULT_APP_ICON_VARIANT,
  public val scrapeScoringWeightsJson: String = "",
  public val fetchedAt: String = "",
  public val source: String = "DEFAULT",
) {
  /** Default values for [RemoteConfigSnapshot]. */
  public companion object {
    /** Default navigation back-stack behavior. */
    public const val DEFAULT_NAV_BACK_STACK_BEHAVIOR: String = "DEDUPLICATE"

    /** Default Material 3 theme seed color hex string. */
    public const val DEFAULT_THEME_SEED_COLOR_HEX: String = "#2F5597"

    /** Default application icon variant. */
    public const val DEFAULT_APP_ICON_VARIANT: String = "ORIGINAL"
  }
}

/**
 * Abstraction for fetching raw Firebase Remote Config parameter key-value pairs.
 */
public fun interface RemoteConfigTemplateSource {
  /**
   * Fetches the active Remote Config parameter map, or returns `null` if unavailable.
   */
  public operator fun invoke(): Map<String, String>?
}

/**
 * Default [RemoteConfigTemplateSource] backed by the Firebase Admin SDK.
 */
public object FirebaseAdminRemoteConfigSource : RemoteConfigTemplateSource {
  override operator fun invoke(): Map<String, String>? = runCatching {
    val template = FirebaseRemoteConfig.getInstance().templateAsync.get()
    template.parameters.mapNotNull { (key, param) ->
      val explicit = param.defaultValue as? ParameterValue.Explicit ?: return@mapNotNull null
      key to explicit.value
    }.toMap()
  }.getOrNull()
}

/**
 * Service reading Firebase Remote Config parameters with an in-memory TTL cache
 * and graceful fallback to built-in defaults.
 *
 * @property source Underlying [RemoteConfigTemplateSource].
 * @property ttlMillis Cache time-to-live in milliseconds (default 5 minutes).
 */
public class RemoteConfigService(
  private val source: RemoteConfigTemplateSource = FirebaseAdminRemoteConfigSource,
  private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
) {
  private val jsonCodec = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  @Volatile
  private var cachedSnapshot: RemoteConfigSnapshot? = null

  @Volatile
  private var cachedAtMillis: Long = 0L

  /**
   * Returns the current [RemoteConfigSnapshot], refreshing from [source] when the TTL expires.
   *
   * @return Active [RemoteConfigSnapshot].
   */
  public fun getRemoteConfig(): RemoteConfigSnapshot {
    val now = System.currentTimeMillis()
    val existing = cachedSnapshot
    if (existing != null && (now - cachedAtMillis) < ttlMillis) {
      return existing
    }

    val params = source()
    val resolved = if (params == null) {
      RemoteConfigSnapshot(
        fetchedAt = Instant.ofEpochMilli(now).toString(),
        source = "DEFAULT",
      )
    } else {
      RemoteConfigSnapshot(
        navBackStackBehavior = params[KEY_NAV_BACK_STACK_BEHAVIOR]
          ?.takeIf { it.isNotBlank() }
          ?: RemoteConfigSnapshot.DEFAULT_NAV_BACK_STACK_BEHAVIOR,
        themeSeedColorHex = params[KEY_THEME_SEED_COLOR_HEX]
          ?.takeIf { it.isNotBlank() }
          ?: RemoteConfigSnapshot.DEFAULT_THEME_SEED_COLOR_HEX,
        appIconVariant = params[KEY_APP_ICON_VARIANT]
          ?.takeIf { it.isNotBlank() }
          ?: RemoteConfigSnapshot.DEFAULT_APP_ICON_VARIANT,
        scrapeScoringWeightsJson = params[KEY_SCRAPE_SCORING_WEIGHTS].orEmpty(),
        fetchedAt = Instant.ofEpochMilli(now).toString(),
        source = "REMOTE_CONFIG",
      )
    }

    cachedSnapshot = resolved
    cachedAtMillis = now
    return resolved
  }

  /**
   * Resolves the default [ScoringWeights] from Firebase Remote Config, or `null` if absent/invalid.
   *
   * @return Parsed and validated [ScoringWeights] from Remote Config, or `null`.
   */
  public fun getDefaultScoringWeightsOrNull(): ScoringWeights? {
    val rawJson = getRemoteConfig().scrapeScoringWeightsJson
    if (rawJson.isBlank()) {
      return null
    }
    return runCatching {
      val candidate = jsonCodec.decodeFromString(ScoringWeights.serializer(), rawJson)
      candidate.validate()
      candidate
    }.getOrNull()
  }

  /**
   * Resolves the default [ScoringWeights] from Firebase Remote Config, falling back to [ScoringWeights.DEFAULT].
   *
   * @return Active default [ScoringWeights].
   */
  public fun getDefaultScoringWeights(): ScoringWeights = getDefaultScoringWeightsOrNull() ?: ScoringWeights.DEFAULT

  /** Remote Config parameter keys and cache constants. */
  public companion object {
    /** Parameter key for default `NavBackStackBehavior`. */
    public const val KEY_NAV_BACK_STACK_BEHAVIOR: String = "nav_back_stack_behavior"

    /** Parameter key for default theme seed color hex string. */
    public const val KEY_THEME_SEED_COLOR_HEX: String = "theme_seed_color_hex"

    /** Parameter key for default `AppIconVariant`. */
    public const val KEY_APP_ICON_VARIANT: String = "app_icon_variant"

    /** Parameter key for default `/scrape` [ScoringWeights] JSON. */
    public const val KEY_SCRAPE_SCORING_WEIGHTS: String = "scrape_scoring_weights"

    private const val DEFAULT_TTL_MILLIS: Long = 5 * 60 * 1000L
  }
}
