package dev.fnc314.aijobtracker.gradletools.settings

import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings

/**
 * Settings convention plugin enabling the local Gradle build cache (`isEnabled = true`,
 * `isPush = true`).
 *
 * The local cache directory itself is left to the environment (e.g., `~/.gradle/init.d` locally
 * or Gradle's default cache directory on CI) so all included builds share one consistent location.
 */
public class BuildCacheSettingsPlugin : Plugin<Settings> {

  /**
   * Enables the local build cache and push support for [target].
   */
  override fun apply(target: Settings) {
    target.buildCache { cache ->
      cache.local { localCache ->
        localCache.isEnabled = true
        localCache.isPush = true
      }
    }
  }
}
