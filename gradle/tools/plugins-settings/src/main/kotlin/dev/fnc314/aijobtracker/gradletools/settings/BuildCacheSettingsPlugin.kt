package dev.fnc314.aijobtracker.gradletools.settings

import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings

/**
 * Settings convention plugin configuring the local Gradle build cache under
 * `<GRADLE_USER_HOME>/build-cache/ai-job-tracker/<settingsDir.name>`.
 */
public class BuildCacheSettingsPlugin : Plugin<Settings> {

  /** Configures the local build cache for [target] using its settings directory name. */
  override fun apply(target: Settings) {
    val settingsDirName = target.settingsDir.name
    target.buildCache { cache ->
      cache.local { localCache ->
        localCache.isEnabled = true
        localCache.isPush = true
        localCache.directory = target.gradle.gradleUserHomeDir
          .resolve("build-cache/ai-job-tracker/$settingsDirName")
      }
    }
  }
}
