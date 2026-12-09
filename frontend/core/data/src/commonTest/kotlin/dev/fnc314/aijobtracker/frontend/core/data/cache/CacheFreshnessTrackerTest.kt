package dev.fnc314.aijobtracker.frontend.core.data.cache

import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class CacheFreshnessTrackerTest {

  private class InMemorySettingsStorage : SettingsStorage {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) {
      map[key] = value
    }
  }

  private class MutableClock(var current: Instant = Instant.parse("2026-12-08T12:00:00Z")) : Clock {
    override fun now(): Instant = current
    fun advanceBy(duration: Duration) {
      current += duration
    }
  }

  @Test
  fun coldStartHydratesPersistedFreshnessFromSettingsStorage() {
    val storage = InMemorySettingsStorage()
    val clock = MutableClock()

    val firstProcess = CacheFreshnessTracker(storage, clock)
    firstProcess.markFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)

    // Simulate process restart with a brand-new tracker backed by the same storage
    clock.advanceBy(2.minutes)
    val secondProcess = CacheFreshnessTracker(storage, clock)
    assertTrue(
      secondProcess.isFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST, 5.minutes),
      "Persisted sync timestamp within TTL must remain fresh across cold starts",
    )
    assertEquals(
      Instant.parse("2026-12-08T12:00:00Z"),
      secondProcess.lastSyncedAt(CacheFreshnessTracker.KEY_APPLICATIONS_LIST),
    )

    // Advance past TTL -> stale
    clock.advanceBy(4.minutes)
    assertFalse(secondProcess.isFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST, 5.minutes))
  }

  @Test
  fun invalidateAndInvalidatePrefixEvictBothMemoryAndPersistedStorage() {
    val storage = InMemorySettingsStorage()
    val clock = MutableClock()

    val tracker = CacheFreshnessTracker(storage, clock)
    tracker.markFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    tracker.markFresh(CacheFreshnessTracker.applicationDetailKey("app-1"))
    tracker.markFresh(CacheFreshnessTracker.applicationDetailKey("app-2"))

    tracker.invalidatePrefix(CacheFreshnessTracker.PREFIX_APPLICATION_DETAIL)

    val coldRestart = CacheFreshnessTracker(storage, clock)
    assertTrue(coldRestart.isFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST, 5.minutes))
    assertFalse(coldRestart.isFresh(CacheFreshnessTracker.applicationDetailKey("app-1"), 5.minutes))
    assertNull(coldRestart.lastSyncedAt(CacheFreshnessTracker.applicationDetailKey("app-2")))

    coldRestart.invalidateAll()
    val afterSignOut = CacheFreshnessTracker(storage, clock)
    assertFalse(afterSignOut.isFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST, 5.minutes))
    assertNull(afterSignOut.lastSyncedAt(CacheFreshnessTracker.KEY_APPLICATIONS_LIST))
  }
}
