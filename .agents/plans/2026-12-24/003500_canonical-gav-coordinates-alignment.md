# Implementation Plan: Canonical GAV Coordinate Alignment Across `local.versions.toml` & Included Builds

**Status:** Completed  
**Date:** 2026-12-24  
**Target:** repository-wide (`gradle/local.versions.toml`, `gradle/tools.versions.toml`, `gradle/tools/plugins-projects/`, `gradle/tools/plugins-docs/`, `gradle/tools/plugins-settings/`)  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 55471618-f199-4273-a3f3-86c0116e83ff  

---

## 1. Executive Summary & Audit Findings

Auditing [gradle/local.versions.toml](../../../gradle/local.versions.toml) and `ProjectCoordinatesConventionPlugin.kt` revealed **three systematic GAV redundancies/inconsistencies**:

1. **Repeated artifact names in `group` (all 68 `frontend` modules)**:
   - Every frontend module currently appends its own `name` to `group` (e.g. `dev.fnc314.aijobtracker.apps.cli:cli`, `dev.fnc314.aijobtracker.core.data:data`, `dev.fnc314.aijobtracker.features.scrape.ui:ui`, `dev.fnc314.aijobtracker.browser-extensions.chromium:chromium`).
   - Additionally, `frontend` is omitted from the group prefix.
2. **Inconsistent root group prefix & missing intermediate segments**:
   - Uses `dev.fnc314.aijobtracker` instead of the canonical repo slug `dev.fnc314.ai-job-tracker`.
   - `backend-ai-client` drops `.ai` (`dev.fnc314.aijobtracker.backend:client` instead of `dev.fnc314.ai-job-tracker.backend.ai:client`).
3. **Verbose prefixed artifact names in `gradle/tools`**:
   - `dev.fnc314.aijobtracker.tools:ai-job-tracker_gradle-tools_plugins-projects` repeats the repo & parent path in the artifact name.

---

## 2. Canonical GAV Rule

Every Gradle project in the repository follows a **single deterministic rule**:

```text
group   = dev.fnc314.ai-job-tracker[.<subsystem>][.<parent-path-segments>]
artifact = <project.name>
version = local.versions.version (version.ref = "version")
```

| Project Path | Current GAV | Canonical GAV |
| :--- | :--- | :--- |
| `frontend` (root) | `dev.fnc314.aijobtracker.frontend:ai-job-tracker_frontend` | `dev.fnc314.ai-job-tracker:frontend` |
| `frontend:apps:cli` | `dev.fnc314.aijobtracker.apps.cli:cli` | `dev.fnc314.ai-job-tracker.frontend.apps:cli` |
| `frontend:apps:internal:terminal:gradle-build-viewer` | `dev.fnc314.aijobtracker.apps.internal.terminal.gradle-build-viewer:gradle-build-viewer` | `dev.fnc314.ai-job-tracker.frontend.apps.internal.terminal:gradle-build-viewer` |
| `frontend:browser-extensions:chromium` | `dev.fnc314.aijobtracker.browser-extensions.chromium:chromium` | `dev.fnc314.ai-job-tracker.frontend.browser-extensions:chromium` |
| `frontend:core:data` | `dev.fnc314.aijobtracker.core.data:data` | `dev.fnc314.ai-job-tracker.frontend.core:data` |
| `frontend:features:scrape:ui` | `dev.fnc314.aijobtracker.features.scrape.ui:ui` | `dev.fnc314.ai-job-tracker.frontend.features.scrape:ui` |
| `backend:ai:client` | `dev.fnc314.aijobtracker.backend:client` | `dev.fnc314.ai-job-tracker.backend.ai:client` |
| `backend:skills:search:ashby` | `dev.fnc314.aijobtracker.backend.skills.search:ashby` | `dev.fnc314.ai-job-tracker.backend.skills.search:ashby` |
| `records:proto` | `dev.fnc314.aijobtracker.records:proto` | `dev.fnc314.ai-job-tracker.records:proto` |
| `gradle/tools/plugins-projects` | `dev.fnc314.aijobtracker.tools:ai-job-tracker_gradle-tools_plugins-projects` | `dev.fnc314.ai-job-tracker.gradle.tools:plugins-projects` |

---

## 3. Proposed Changes & Implementation Steps

### Component 1: Unified `ProjectCoordinatesConventionPlugin`

- **[MODIFY]** `gradle/tools/plugins-projects/.../config/ProjectCoordinatesConventionPlugin.kt`:
  - Replace hardcoded `when (rootProject.name)` branches with the canonical parent-path formula:
    - Derive `subsystem = rootProject.name.removePrefix("ai-job-tracker_")`.
    - Derive `parentSegments = path.split(':').filter { it.isNotEmpty() }.dropLast(1)`.
    - Set `group = (listOf("dev.fnc314.ai-job-tracker", subsystem) + parentSegments).joinToString(".")` (or `"dev.fnc314.ai-job-tracker"` for a subsystem root project).
- **[MODIFY]** `gradle/tools/plugins-{projects,docs,settings}/build.gradle.kts` & `settings.gradle.kts`:
  - Set `group = "dev.fnc314.ai-job-tracker.gradle.tools"` and clean `rootProject.name` (`plugins-projects`, `plugins-docs`, `plugins-settings`), updating ABI reference dump filenames if needed.

---

### Component 2: Version Catalog Alignment

- **[MODIFY]** `gradle/local.versions.toml` — update all `[libraries]` `group` / `name` coordinates to match the canonical GAV rule (zero repeated artifact names).
- **[MODIFY]** `gradle/tools.versions.toml` — update `tools-plugins-{settings,projects,docs}` to `group = "dev.fnc314.ai-job-tracker.gradle.tools"`, `name = "plugins-*"`.

---

### Component 3: Any Hardcoded GAV References

- **[AUDIT & MODIFY]** Search the repo for any hardcoded `dev.fnc314.aijobtracker.` GAV strings in Gradle build scripts or tests (note: Kotlin package names `package dev.fnc314.aijobtracker...` remain untouched, as hyphens are invalid in Kotlin package identifiers).

---

## 4. Verification Plan & Testing Checklist

1. **Plugins ABI & Check**:

   ```zsh
   ./gradlew -p gradle/tools/plugins-projects updateKotlinAbi && ./gradlew -p gradle/tools/plugins-projects check
   ./gradlew -p gradle/tools/plugins-docs check
   ./gradlew -p gradle/tools/plugins-settings check
   ```

2. **Full Composite Resolution & Build Report Verification**:

   ```zsh
   ./gradlew :collectBuildReports
   mise run dev:build-viewer --offline --summary
   ```

   Confirm all 91 projects resolve cleanly with zero repeated artifact names in `workspace-report.json`.
3. **Dokka Resolution**:

   ```zsh
   ./gradlew :dependencies --configuration dokka
   ```

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-24/003500_canonical-gav-coordinates-alignment.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
