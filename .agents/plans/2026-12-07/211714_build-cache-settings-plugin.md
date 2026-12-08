# Implementation Plan: Build Cache Settings Plugin

**Status:** Completed  
**Date:** 2026-12-07  
**Target:** repository-wide (`gradle/tools/plugins-settings`, `gradle/tools.versions.toml`, root and subsystem `settings.gradle.kts`)  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (Low)  
**Session:** 31c3d215-201b-4ded-8814-59d914179d1f  
**Depends On:** [`143140_settings-repositories-plugin.md`](./143140_settings-repositories-plugin.md)  

---

## 1. Executive Summary & Goals

Extract the repeated local `buildCache` configuration into a reusable `Settings` convention plugin (`dev.fnc314.aijobtracker.gradletools.settings.build-cache`) inside `gradle/tools/plugins-settings` that configures `gradle.gradleUserHomeDir.resolve("build-cache/ai-job-tracker/${target.settingsDir.name}")` with `isEnabled = true` and `isPush = true`, and replace the inline `buildCache { ... }` blocks across the root and all 5 subsystem `settings.gradle.kts` files.

## 2. Architecture & Design Principles

- Follow `gradle/tools/plugins-settings` conventions (`explicitApi()`, full KDoc on all public declarations, 2-space indentation, ABI validation via `api/`).
- Resolve `target.settingsDir.name` (the directory name of the invoking `settings.gradle.kts`, e.g., `ai-job-tracker`, `backend`, `records`) directly inside `apply(target: Settings)` without needing a `settingsEvaluated` callback.

## 3. Proposed Changes & Implementation Steps

### `gradle/tools/plugins-settings`

1. **[NEW] `BuildCacheSettingsPlugin.kt`**:
   - Package: `dev.fnc314.aijobtracker.gradletools.settings`
   - Implements `Plugin<Settings>`:
     - Configures `target.buildCache.local` with `isEnabled = true`, `isPush = true`, and `directory = target.gradle.gradleUserHomeDir.resolve("build-cache/ai-job-tracker/${target.settingsDir.name}")`.
2. **[MODIFY] `gradle/tools/plugins-settings/build.gradle.kts`**:
   - Register `settings-build-cache` (`id = "dev.fnc314.aijobtracker.gradletools.settings.build-cache"`, `implementationClass = "dev.fnc314.aijobtracker.gradletools.settings.BuildCacheSettingsPlugin"`).
3. **[MODIFY] `gradle/tools/plugins-settings/api/ai-job-tracker_gradle-tools_plugins-settings.api`**:
   - Update ABI dump to include `BuildCacheSettingsPlugin`.
4. **[MODIFY] `gradle/tools/plugins-settings/README.md`**:
   - Document `BuildCacheSettingsPlugin` (`dev.fnc314.aijobtracker.gradletools.settings.build-cache`) alongside `RepositorySettingsPlugin`.

### Version Catalog

5. **[MODIFY] `gradle/tools.versions.toml`**:
   - Add `settings-build-cache = { id = "dev.fnc314.aijobtracker.gradletools.settings.build-cache" }` under `[plugins]`.

### Root & Subsystem `settings.gradle.kts`

6. **[MODIFY]** `settings.gradle.kts`, `backend/settings.gradle.kts`, `frontend/settings.gradle.kts`, `internal/settings.gradle.kts`, `records/settings.gradle.kts`, `tests/settings.gradle.kts`:
   - Apply `id("dev.fnc314.aijobtracker.gradletools.settings.build-cache")` in `plugins { ... }`.
   - Remove the inline `buildCache { ... }` block.

## 4. Verification Plan & Testing Checklist

- [x] Run `./gradlew -p gradle/tools/plugins-settings check` (includes ABI validation and plugin validation).
- [x] Run `./gradlew help --quiet` from root and `-p` for `records`, `backend`, `frontend`, `internal`, and `tests`.

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-07/211714_build-cache-settings-plugin.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
