# Settings Convention Plugins (`gradletools.settings.*`)

Settings convention plugins for the root and subsystem Gradle builds (`backend`, `frontend`, `internal`, `records`, `tests`).

## Available Plugins

### `dev.fnc314.aijobtracker.gradletools.settings.repositories` (`RepositorySettingsPlugin`)

- Enables `TYPESAFE_PROJECT_ACCESSORS`.
- Configures `pluginManagement.repositories` and `dependencyResolutionManagement.repositories` with:
  - `google()` (filtered to `androidx`, `com.android`, `com.google`)
  - `mavenCentral()`
  - `gradlePluginPortal()`
- Locks `dependencyResolutionManagement.repositoriesMode` to `RepositoriesMode.PREFER_SETTINGS`.

### `dev.fnc314.aijobtracker.gradletools.settings.build-cache` (`BuildCacheSettingsPlugin`)

- Configures the local Gradle build cache (`isEnabled = true`, `isPush = true`) at:
  - `<GRADLE_USER_HOME>/build-cache/ai-job-tracker/<settingsDir.name>`

## Usage

```kotlin
pluginManagement {
  includeBuild("gradle/tools/plugins-settings")
}

plugins {
  id("dev.fnc314.aijobtracker.gradletools.settings.repositories")
  id("dev.fnc314.aijobtracker.gradletools.settings.build-cache")
}
```
