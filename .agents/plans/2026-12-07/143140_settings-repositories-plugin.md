# Implementation Plan: Settings Repository & Feature Preview Plugin

**Status:** Completed  
**Date:** 2026-12-07  
**Target:** repository-wide (`gradle/tools/plugins-settings` and `settings.gradle.kts`)  
**Harness:** Antigravity  
**Model:** gemini-4-hydrogen-low  
**Session:** 4190e959-5299-4026-8cce-f0bbf1b136bc  

---

## 1. Executive Summary & Goals

Convert the repository configuration (`google` with `mavenContent` group filters, `mavenCentral()`, `gradlePluginPortal()`, `RepositoriesMode.PREFER_SETTINGS`) and `enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")` from `/Users/fnc314/.gradle/init.d/root.init.gradle.kts` into a reusable Gradle `Settings` plugin inside `gradle/tools/plugins-settings`.

## 2. Architecture & Design Principles

- Follow `gradle/tools/plugins-settings` conventions (`explicitApi()`, full KDoc on all public declarations, 2-space indentation, ABI validation via `api/`).
- Keep `pluginManagement.repositories` in `settings.gradle.kts` only as needed to bootstrap included builds and `foojay-resolver-convention` / `version-catalogs-builder`.

## 3. Proposed Changes & Implementation Steps

### `gradle/tools/plugins-settings`

1. **[NEW] `RepositorySettingsPlugin.kt`**:
   - Package: `dev.fnc314.aijobtracker.gradletools.settings`
   - Implements `Plugin<Settings>`:
     - Calls `settings.enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")`.
     - Configures `settings.pluginManagement.repositories { addDefaultRepos() }`.
     - Configures `settings.dependencyResolutionManagement` with `RepositoriesMode.PREFER_SETTINGS` and `repositories { addDefaultRepos() }`.
     - Defines `addDefaultRepos()` (`google` with `androidx`, `com.android`, `com.google` group filters, `mavenCentral()`, `gradlePluginPortal()`).
2. **[MODIFY] `gradle/tools/plugins-settings/build.gradle.kts`**:
   - Register `settings-repositories` (`id = "dev.fnc314.aijobtracker.gradletools.settings.repositories"`, `implementationClass = "dev.fnc314.aijobtracker.gradletools.settings.RepositorySettingsPlugin"`).
3. **[MODIFY] `gradle/tools/plugins-settings/api/ai-job-tracker_gradle-tools_plugins-settings.api`**:
   - Update ABI dump to include `RepositorySettingsPlugin`.

### Root `settings.gradle.kts`

1. **[MODIFY] `settings.gradle.kts`**:
   - Apply `id("dev.fnc314.aijobtracker.gradletools.settings.repositories")` in `plugins { ... }`.
   - Remove duplicated inline `enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")` and `dependencyResolutionManagement` repository block.

## 4. Verification Plan & Testing Checklist

- [x] Run `./gradlew -p gradle/tools/plugins-settings check` (includes ABI validation).
- [x] Run `./gradlew help --quiet` from root to verify settings evaluation and `TYPESAFE_PROJECT_ACCESSORS`.

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-07/143140_settings-repositories-plugin.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
- [ ] Create a new minor release
