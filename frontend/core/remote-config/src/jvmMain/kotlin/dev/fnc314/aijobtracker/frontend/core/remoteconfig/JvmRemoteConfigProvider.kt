package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import dev.fnc314.aijobtracker.frontend.core.auth.AuthTokenProvider
import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Deserialized backend `/config/remote` payload.
 *
 * @property navBackStackBehavior Default navigation back-stack behavior.
 * @property themeSeedColorHex Default theme seed color hex string.
 * @property appIconVariant Default app icon variant.
 * @property scrapeScoringWeightsJson Raw JSON string for default `/scrape` scoring weights.
 */
@Serializable
private data class BackendRemoteConfigSnapshot(
  public val navBackStackBehavior: String = "DEDUPLICATE",
  public val themeSeedColorHex: String = RemoteConfigValues.DEFAULT_THEME_SEED_COLOR_HEX,
  public val appIconVariant: String = "ORIGINAL",
  public val scrapeScoringWeightsJson: String = "",
)

/**
 * Desktop JVM [RemoteConfigProvider] fetching Remote Config snapshots from the backend
 * `GET /config/remote` endpoint and caching them locally in [SettingsStorage].
 *
 * @property httpClient Configured Ktor [HttpClient].
 * @property authTokenProvider Provider for Firebase ID tokens.
 * @property settingsStorage Local [SettingsStorage] for offline/startup caching.
 */
internal class JvmRemoteConfigProvider(
  private val httpClient: HttpClient,
  private val authTokenProvider: AuthTokenProvider,
  private val settingsStorage: SettingsStorage,
) : RemoteConfigProvider {
  private val jsonCodec = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private var cachedSnapshot: BackendRemoteConfigSnapshot? = loadCached()

  override suspend fun fetchAndActivate(): Boolean = runCatching {
    val baseUrl = RemoteNetworkConfig.baseUrl.trimEnd('/')
    val token = authTokenProvider.getIdToken(forceRefresh = false)
    val response = httpClient.get("$baseUrl/config/remote") {
      if (!token.isNullOrBlank()) {
        header("Authorization", "Bearer $token")
      }
    }
    if (!response.status.isSuccess()) {
      return@runCatching false
    }

    val body = response.bodyAsText()
    val parsed = jsonCodec.decodeFromString(BackendRemoteConfigSnapshot.serializer(), body)
    cachedSnapshot = parsed
    settingsStorage.putString(CACHE_KEY, body)
    true
  }.getOrDefault(false)

  override fun getString(key: String): String? {
    val snapshot = cachedSnapshot ?: return null
    return when (key) {
      RemoteConfigKeys.NAV_BACK_STACK_BEHAVIOR -> snapshot.navBackStackBehavior
      RemoteConfigKeys.THEME_SEED_COLOR_HEX -> snapshot.themeSeedColorHex
      RemoteConfigKeys.APP_ICON_VARIANT -> snapshot.appIconVariant
      RemoteConfigKeys.SCRAPE_SCORING_WEIGHTS -> snapshot.scrapeScoringWeightsJson.takeIf { it.isNotBlank() }
      else -> null
    }
  }

  private fun loadCached(): BackendRemoteConfigSnapshot? = runCatching {
    val raw = settingsStorage.getString(CACHE_KEY) ?: return@runCatching null
    jsonCodec.decodeFromString(BackendRemoteConfigSnapshot.serializer(), raw)
  }.getOrNull()

  private companion object {
    private const val CACHE_KEY = "remote_config_jvm_cache"
  }
}
