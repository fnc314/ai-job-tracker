package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Platform abstraction for fetching, activating, and observing Firebase Remote Config values.
 */
public interface RemoteConfigProvider {
  /**
   * Fetches remote config values from the platform backend and activates them.
   *
   * @return `true` if new values were activated, `false` otherwise.
   */
  public suspend fun fetchAndActivate(): Boolean

  /**
   * Reads a string parameter for [key], or `null` if not set.
   *
   * @param key Remote Config parameter key.
   * @return Parameter value or `null`.
   */
  public fun getString(key: String): String?

  /**
   * Emits an event whenever real-time Remote Config updates are activated on supported platforms.
   *
   * @return [Flow] of update notifications.
   */
  public fun observeUpdates(): Flow<Unit> = emptyFlow()
}
