package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import dev.fnc314.aijobtracker.frontend.core.navigation.NavBackStackBehavior
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reactive repository wrapping [RemoteConfigProvider] and exposing typed [RemoteConfigValues].
 *
 * @property provider Platform [RemoteConfigProvider] implementation.
 */
public class RemoteConfigRepository(private val provider: RemoteConfigProvider) {
  private val _config: MutableStateFlow<RemoteConfigValues> = MutableStateFlow(readCurrentValues())

  /**
   * Hot [StateFlow] emitting the currently active [RemoteConfigValues].
   */
  public val config: StateFlow<RemoteConfigValues> = _config.asStateFlow()

  /**
   * Fetches and activates the latest Remote Config values and updates [config].
   *
   * @return `true` if new values were activated, `false` otherwise.
   */
  public suspend fun refresh(): Boolean {
    val activated = runCatching { provider.fetchAndActivate() }.getOrDefault(false)
    _config.value = readCurrentValues()
    return activated
  }

  /**
   * Observes real-time Remote Config updates from [provider] and refreshes [config] on each event.
   */
  public suspend fun observeRealtimeUpdates() {
    provider.observeUpdates().collect {
      _config.value = readCurrentValues()
    }
  }

  /**
   * Returns a [Flow] of update signals from [provider].
   */
  public fun updateSignals(): Flow<Unit> = provider.observeUpdates()

  private fun readCurrentValues(): RemoteConfigValues {
    val navBehavior = provider.getString(RemoteConfigKeys.NAV_BACK_STACK_BEHAVIOR)
      ?.trim()
      ?.let { raw -> NavBackStackBehavior.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
      ?: NavBackStackBehavior.DEDUPLICATE

    val seedColor = provider.getString(RemoteConfigKeys.THEME_SEED_COLOR_HEX)
      ?.trim()
      ?.takeIf { isValidHexColor(it) }
      ?: RemoteConfigValues.DEFAULT_THEME_SEED_COLOR_HEX

    val iconVariant = provider.getString(RemoteConfigKeys.APP_ICON_VARIANT)
      ?.trim()
      ?.let { raw -> AppIconVariant.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
      ?: AppIconVariant.ORIGINAL

    val weightsJson = provider.getString(RemoteConfigKeys.SCRAPE_SCORING_WEIGHTS)
      ?.trim()
      ?.takeIf { it.isNotEmpty() }

    return RemoteConfigValues(
      navBackStackBehavior = navBehavior,
      themeSeedColorHex = seedColor,
      appIconVariant = iconVariant,
      scrapeScoringWeightsJson = weightsJson,
    )
  }

  private fun isValidHexColor(hex: String): Boolean {
    if (!hex.startsWith("#")) {
      return false
    }
    val digits = hex.drop(1)
    val validLength = digits.length == RGB_HEX_LENGTH || digits.length == ARGB_HEX_LENGTH
    return validLength && digits.all { char ->
      char in '0'..'9' || char in 'a'..'f' || char in 'A'..'F'
    }
  }

  private companion object {
    private const val RGB_HEX_LENGTH: Int = 6
    private const val ARGB_HEX_LENGTH: Int = 8
  }
}
