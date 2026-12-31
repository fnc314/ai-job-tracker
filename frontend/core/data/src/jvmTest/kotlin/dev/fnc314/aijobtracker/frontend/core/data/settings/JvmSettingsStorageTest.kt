package dev.fnc314.aijobtracker.frontend.core.data.settings

import java.util.UUID
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class JvmSettingsStorageTest {

  private fun withIsolatedStorage(block: (JvmSettingsStorage) -> Unit) {
    val nodePath = "dev/fnc314/tools/jobtracker-test/${UUID.randomUUID()}"
    val prefs = Preferences.userRoot().node(nodePath)
    try {
      block(JvmSettingsStorage(prefs))
    } finally {
      prefs.removeNode()
    }
  }

  @Test
  fun shortKeysRoundTripUnchanged() = withIsolatedStorage { storage ->
    val key = "job_tracker_app_settings"
    assertNull(storage.getString(key))

    storage.putString(key, "value-1")
    assertEquals("value-1", storage.getString(key))
  }

  @Test
  fun longKeysExceedingMaxKeyLengthRoundTripWithoutThrowing() = withIsolatedStorage { storage ->
    val longKey =
      "cache_freshness:applications:detail:perry-street-software--senior-ruby-developer-senior-mobile-developer"
    storage.putString(longKey, "1735600000000")
    assertEquals("1735600000000", storage.getString(longKey))
  }

  @Test
  fun distinctLongKeysWithSharedPrefixDoNotCollide() = withIsolatedStorage { storage ->
    val prefix = "cache_freshness:applications:detail:" + "a".repeat(60)
    val keyA = "$prefix-alpha"
    val keyB = "$prefix-beta"

    storage.putString(keyA, "value-a")
    storage.putString(keyB, "value-b")

    assertEquals("value-a", storage.getString(keyA))
    assertEquals("value-b", storage.getString(keyB))
  }
}
