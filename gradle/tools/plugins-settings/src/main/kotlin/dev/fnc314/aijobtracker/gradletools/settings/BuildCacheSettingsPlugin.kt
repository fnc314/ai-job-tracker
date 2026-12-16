package dev.fnc314.aijobtracker.gradletools.settings

import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings

/**
 * Settings convention plugin configuring the local Gradle build cache.
 *
 * On local developer machines, scopes the cache per included build under
 * `<GRADLE_USER_HOME>/build-cache/ai-job-tracker/<settingsDir.name>`. On CI
 * (`CI=true` or `GITHUB_ACTIONS=true`), leaves Gradle's default cache directory
 * (`<GRADLE_USER_HOME>/caches/build-cache-1`) active so `gradle/actions/setup-gradle`
 * automatically persists and restores build cache entries across workflow runs.
 */
public class BuildCacheSettingsPlugin : Plugin<Settings> {

  /**
   * Configures the local build cache for [target], using its settings directory name locally
   * and Gradle's default cache directory on CI.
   */
  override fun apply(target: Settings) {
    val settingsDirName = target.settingsDir.name
    val isCi =
      System.getenv("CI").equals("true", ignoreCase = true) ||
        System.getenv("GITHUB_ACTIONS").equals("true", ignoreCase = true)
    target.buildCache { cache ->
      cache.local { localCache ->
        localCache.isEnabled = true
        localCache.isPush = true
        if (!isCi) {
          localCache.directory = target.gradle.gradleUserHomeDir
            .resolve("build-cache/ai-job-tracker/$settingsDirName")
        }
      }
    }
  }
}
