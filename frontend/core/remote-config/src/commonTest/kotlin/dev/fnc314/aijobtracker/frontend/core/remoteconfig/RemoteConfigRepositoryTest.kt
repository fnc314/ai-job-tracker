package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import dev.fnc314.aijobtracker.frontend.core.navigation.NavBackStackBehavior
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RemoteConfigRepositoryTest {
  private class FakeRemoteConfigProvider(private val values: MutableMap<String, String> = mutableMapOf()) :
    RemoteConfigProvider {
    val updates = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    var activateResult = true

    override suspend fun fetchAndActivate(): Boolean = activateResult

    override fun getString(key: String): String? = values[key]

    override fun observeUpdates(): Flow<Unit> = updates

    fun put(key: String, value: String) {
      values[key] = value
    }
  }

  @Test
  fun `parses valid remote config values and falls back on malformed inputs`() = runTest {
    val provider = FakeRemoteConfigProvider(
      mutableMapOf(
        RemoteConfigKeys.NAV_BACK_STACK_BEHAVIOR to "ADD",
        RemoteConfigKeys.THEME_SEED_COLOR_HEX to "#1A2B3C",
        RemoteConfigKeys.APP_ICON_VARIANT to "RED_ON_BLACK",
        RemoteConfigKeys.SCRAPE_SCORING_WEIGHTS to """{"dimensions":{"technical":0.5}}""",
      ),
    )
    val repo = RemoteConfigRepository(provider)

    assertEquals(NavBackStackBehavior.ADD, repo.config.value.navBackStackBehavior)
    assertEquals("#1A2B3C", repo.config.value.themeSeedColorHex)
    assertEquals(AppIconVariant.RED_ON_BLACK, repo.config.value.appIconVariant)
    assertEquals("""{"dimensions":{"technical":0.5}}""", repo.config.value.scrapeScoringWeightsJson)

    // Update with invalid values -> falls back to defaults
    provider.put(RemoteConfigKeys.NAV_BACK_STACK_BEHAVIOR, "UNKNOWN_MODE")
    provider.put(RemoteConfigKeys.THEME_SEED_COLOR_HEX, "not-a-hex")
    provider.put(RemoteConfigKeys.APP_ICON_VARIANT, "INVALID_ICON")
    provider.put(RemoteConfigKeys.SCRAPE_SCORING_WEIGHTS, "   ")

    assertTrue(repo.refresh())
    assertEquals(NavBackStackBehavior.DEDUPLICATE, repo.config.value.navBackStackBehavior)
    assertEquals(RemoteConfigValues.DEFAULT_THEME_SEED_COLOR_HEX, repo.config.value.themeSeedColorHex)
    assertEquals(AppIconVariant.ORIGINAL, repo.config.value.appIconVariant)
    assertNull(repo.config.value.scrapeScoringWeightsJson)
  }
}
