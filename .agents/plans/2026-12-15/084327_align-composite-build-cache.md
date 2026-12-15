# Implementation Plan: Align Composite Build Cache Configuration

**Status:** Draft / Proposed  
**Date:** 2026-12-15  
**Target:** repository-wide  
**Harness:** Junie  
**Model:** gpt-6-luna  
**Session:** junie-session-261215-082310-rqn8  

---

## 1. Executive Summary & Goals

Resolve Gradle's warning that the root build cache configuration differs from the early-evaluated `:plugins-docs`, `:plugins-projects`, and `:plugins-settings` included builds. Configure those three builds with the same local-cache enablement, push policy, and directory as the root build while keeping the existing root cache convention unchanged.

## 2. Architecture & Design Principles

- Root `settings.gradle.kts` applies `dev.fnc314.aijobtracker.gradletools.settings.build-cache`. Its `BuildCacheSettingsPlugin` enables the local cache and cache pushes, using `${gradle.gradleUserHomeDir}/build-cache/ai-job-tracker/${settingsDir.name}`; for the root settings directory, this resolves to `build-cache/ai-job-tracker/ai-job-tracker` under Gradle User Home.
- The three plugin-management builds are evaluated before root settings configuration and do not inherit its cache setup. The settings convention plugin is hosted in `plugins-settings`, so relying on that plugin in every bootstrap settings file would introduce a bootstrap dependency.
- Configure the bootstrap builds explicitly with matching values and the exact root cache directory: `gradle.gradleUserHomeDir.resolve("build-cache/ai-job-tracker/ai-job-tracker")`.
- This follows Gradle's [composite build cache guidance](https://docs.gradle.org/9.9.4/userguide/build_cache.html#sec:build_cache_composite).

## 3. Proposed Changes & Implementation Steps

Add the same explicit local-cache configuration to each of the following settings files:

- `gradle/tools/plugins-docs/settings.gradle.kts`
- `gradle/tools/plugins-projects/settings.gradle.kts`
- `gradle/tools/plugins-settings/settings.gradle.kts`

Use this configuration in each file:

```kotlin
buildCache {
  local {
    isEnabled = true
    isPush = true
    directory = gradle.gradleUserHomeDir.resolve("build-cache/ai-job-tracker/ai-job-tracker")
  }
}
```

Keep the root settings plugin and other included builds unchanged; the explicit settings blocks avoid depending on a convention plugin during plugin-management bootstrap evaluation.

## 4. Verification Plan & Testing Checklist

- [ ] Run `./gradlew help --warning-mode all --console=plain` and confirm the cache-configuration warning no longer names `:plugins-docs`, `:plugins-projects`, or `:plugins-settings`.
- [ ] Run `./gradlew buildAll --console=plain` to verify the composite build still configures and executes successfully.
- [ ] Run `git diff --check`.
- [ ] Confirm all three bootstrap settings use `isEnabled = true`, `isPush = true`, and the exact root cache directory.

## 5. Bookkeeping

- [ ] Plan persisted at `.agents/plans/2026-12-15/084327_align-composite-build-cache.md` (kebab-case title)
- [ ] Registry `README.md` row added / status synchronized
- [ ] Craft a single commit of all changed files
- [ ] Stage changed files and craft a commit message based on the name of this file
- [ ] Push `git push origin main`
