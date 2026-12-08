# Implementation Plan: Migrate Local Plugins from `libs.versions.toml` to `tools.versions.toml`

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (Low)  
**Session:** dd24c906-e6ef-4870-96d0-40d67645c1eb  

---

## 1. Executive Summary & Goals

`gradle/libs.versions.toml` currently mixes 3rd-party external plugins with 17 repository-owned `local-*` convention plugins (`dev.fnc314.aijobtracker.*`), even though `gradle/tools.versions.toml` already exists as the catalog for internal build-tooling plugins (`projects-*`).

**Goals:**

1. Add the 2 missing project convention plugins (`projects-detekt-aggregate`, `projects-backend-service`) to `gradle/tools.versions.toml`.
2. Remove all 17 `local-*` plugin entries from `gradle/libs.versions.toml` so `libs.versions.toml` is strictly 3rd-party.
3. Update `gradle/tools/plugins-projects/` (`CatalogTypes.kt`, plugin implementations, and `build.gradle.kts`) and all `**/build.gradle.kts` call sites from `libs.plugins.local.*` to `tools.plugins.projects.*`.

---

## 2. Architecture & Design Principles

- **Strict catalog separation:** `libs.versions.toml` = 3rd-party dependencies/plugins only; `local.versions.toml` = internal project coordinates; `tools.versions.toml` = internal Gradle build-logic plugins (`docs-*`, `settings-*`, `projects-*`).
- **Canonical plugin IDs:** All `gradle/tools/plugins-projects` plugins use `dev.fnc314.aijobtracker.gradletools.projects.*` IDs from `tools.versions.toml`.

---

## 3. Proposed Changes & Implementation Steps

1. **Update `gradle/tools.versions.toml` and `gradle/libs.versions.toml`**
   - Add `projects-detekt-aggregate` and `projects-backend-service` to `gradle/tools.versions.toml`.
   - Remove all 17 `local-*` entries from `gradle/libs.versions.toml`.
2. **Update `gradle/tools/plugins-projects/`**
   - Move `LOCAL_DETEKT`, `LOCAL_DETEKT_AGGREGATE`, `LOCAL_BACKEND_SERVICE`, `LOCAL_KOTLIN_JVM` in `CatalogTypes.kt` from `Plugins` to `ToolsPlugins` (`PROJECTS_*`).
   - Update `CatalogTypes.Plugins.LOCAL_*` references in `plugins-projects/src/` to `CatalogTypes.ToolsPlugins.PROJECTS_*`.
   - Update `gradle/tools/plugins-projects/build.gradle.kts` to register plugin IDs from `tools.plugins.projects.*`.
3. **Update all `build.gradle.kts` call sites**
   - Replace `libs.plugins.local.` with `tools.plugins.projects.` across all `**/build.gradle.kts` files.

---

## 4. Verification Plan & Testing Checklist

- [x] `./gradlew help --quiet` succeeds across root and all 8 included builds.
- [x] `mise run detekt` passes with 0 issues across all 90 tasks.

---

## 5. Bookkeeping (MANDATORY)

*All steps below are mandatory.*

- [x] Plan persisted at `.agents/plans/2026-12-08/005345_migrate-local-plugins-to-tools-catalog.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
