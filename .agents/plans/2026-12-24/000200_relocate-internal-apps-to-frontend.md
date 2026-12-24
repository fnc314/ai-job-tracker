# Implementation Plan: Relocate `internal/apps/*` and `frontend/apps/browser-extensions/*`

**Status:** Completed  
**Date:** 2026-12-24  
**Target:** repository-wide (`internal/`, `frontend/`, `settings.gradle.kts`, `build.gradle.kts`, `gradle/`, `.config/mise/`)  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 55471618-f199-4273-a3f3-86c0116e83ff  

---

## 1. Executive Summary & Goals

The standalone `internal/` included build currently contains only two terminal UI apps (`internal/apps/terminal/roadmap` and `internal/apps/terminal/gradle-build-viewer`). Maintaining a separate included build for two terminal apps adds unnecessary composite-build overhead (an extra Gradle settings evaluation, separate build cache, separate `local.bundles.internal`, and separate Detekt/Dokka wiring).

This plan relocates `internal/apps/*` into `frontend/apps/internal/*`, relocates `frontend/apps/browser-extensions/*` into `frontend/browser-extensions/*`, and retires the standalone `internal/` included build:

- `internal/apps/terminal/roadmap` → `frontend/apps/internal/terminal/roadmap` (`:apps:internal:terminal:roadmap`)
- `internal/apps/terminal/gradle-build-viewer` → `frontend/apps/internal/terminal/gradle-build-viewer` (`:apps:internal:terminal:gradle-build-viewer`)
- `frontend/apps/browser-extensions/{core,chromium,firefox,safari}` → `frontend/browser-extensions/{core,chromium,firefox,safari}` (`:browser-extensions:{core,chromium,firefox,safari}`)

---

## 2. Architecture & Design Principles

- **1:1 Physical-to-Gradle-Path Mapping**: Matches `frontend`'s existing nested project layout (`:apps:cli`, `:apps:terminal`, `:apps:desktop`, `:apps:android`, `:apps:web`, and now `:apps:internal:terminal:roadmap` and `:apps:internal:terminal:gradle-build-viewer`).
- **Automatic Coordinates & Reporting**: `ProjectCoordinatesConventionPlugin` automatically assigns `dev.fnc314.aijobtracker.apps.internal.terminal.*` groups and applies `ProjectBuildReportPlugin`, so both apps remain included in `:collectBuildReports`, Dokka, and Detekt via `local.bundles.frontend`.
- **Clean Retirement of `internal/`**: Removes `includeBuild("internal")`, `local.bundles.internal`, `internal/settings.gradle.kts`, and `internal/build.gradle.kts`.

---

## 3. Proposed Changes & Implementation Steps

### Component 1: Relocate App & Browser Extension Modules

- **[MOVE]** `internal/apps/terminal/roadmap/` → `frontend/apps/internal/terminal/roadmap/`
- **[MOVE]** `internal/apps/terminal/gradle-build-viewer/` → `frontend/apps/internal/terminal/gradle-build-viewer/`
- **[MOVE]** `frontend/apps/browser-extensions/` → `frontend/browser-extensions/`
- **[DELETE]** `internal/settings.gradle.kts`, `internal/build.gradle.kts`, and empty `internal/` directory.

---

### Component 2: Gradle Settings, Catalog & Root Build Wiring

- **[MODIFY]** `frontend/settings.gradle.kts` — include `:apps:internal:terminal:roadmap`, `:apps:internal:terminal:gradle-build-viewer`, and update `:apps:browser-extensions:*` → `:browser-extensions:*`.
- **[MODIFY]** `frontend/browser-extensions/{chromium,firefox,safari}/build.gradle.kts` — update `projects.apps.browserExtensions.core` → `projects.browserExtensions.core` and relative paths if needed.
- **[MODIFY]** `settings.gradle.kts` — remove `includeBuild("internal")`.
- **[MODIFY]** `build.gradle.kts` — remove `dokka(local.bundles.internal)` and `buildReport(local.bundles.internal)`.
- **[MODIFY]** `gradle/local.versions.toml` — replace `internal-apps-terminal-*` + `internal` bundle with `frontend-apps-internal-terminal-*` inside the `frontend` bundle, and update browser-extension group coordinates (`apps.browser-extensions.*` → `browser-extensions.*`).

---

### Component 3: Plugins & Mise Task References

- **[MODIFY]** `gradle/tools/plugins-projects/.../report/RootBuildReportPlugin.kt` — point `viewerBin` and `installDist` dependency at `frontend/apps/internal/terminal/gradle-build-viewer` (`gradle.includedBuild("frontend").task(":apps:internal:terminal:gradle-build-viewer:installDist")`).
- **[MODIFY]** `gradle/tools/plugins-projects/.../config/ProjectCoordinatesConventionPlugin.kt` — remove obsolete `"ai-job-tracker_internal"` branch.
- **[MODIFY]** `.config/mise/tasks/roadmap/edit.zsh` — update path to `frontend/apps/internal/terminal/roadmap` and namespace the binary variable as `AIJT_ROADMAP_TUI_BIN`.
- **[MODIFY]** `.config/mise/tasks/dev/build-viewer.zsh` — update path to `frontend/apps/internal/terminal/gradle-build-viewer` and namespace variables as `AIJT_BUILD_VIEWER_BIN` / `AIJT_BUILD_REPORT_JSON`.
- **[MODIFY]** `.config/mise/tasks/frontend/extension/{build,publish}.zsh` — update `:apps:browser-extensions:*` → `:browser-extensions:*`.

---

### Component 4: Dokka Merging, Deep Nesting & Missing Plugin Audit

- **[AUDIT & MODIFY]** Every leaf project across `frontend` (including `:browser-extensions:{core,chromium,firefox,safari}` and `:apps:internal:terminal:{roadmap,gradle-build-viewer}`), `backend`, `records`, and `gradle/tools`:
  - Ensure every leaf project applies `tools.plugins.docs.leaf` (directly or via its convention plugin) so no project is silently omitted from Dokka aggregation.
  - Ensure every leaf project is registered in `gradle/local.versions.toml` and included in its subsystem bundle (`local.bundles.frontend`, `local.bundles.backend`, `local.bundles.records`, `local.bundles.tools`).
  - Add missing `README.md` module documentation files to every project that applies documentation plugins (e.g., `frontend/apps/internal/terminal/{roadmap,gradle-build-viewer}/README.md`, `frontend/browser-extensions/{core,chromium,firefox,safari}/README.md`, and any other newly covered leaf projects) so Dokka renders rich module overview pages.
- **[MODIFY]** `frontend/settings.gradle.kts` — use `projectCollections` (`registerProjectCollection(topLevelDir = "browser-extensions")` and nested depth support for `apps/internal/terminal/*`; extend `/Users/fnc314/Code/gradle/plugins/settings/project-collections-settings-gradle-plugin` if needed to support mixed-depth discovery cleanly).
- **[AUDIT & MODIFY]** `gradle/tools/plugins-docs/.../tree/NavigationTreeGenerator.kt` — verify multi-level nesting (3+ levels such as `frontend/apps/internal/terminal/*` and `frontend/browser-extensions/*`) builds the collapsible Dokka navigation tree accurately with zero missing or flattened nodes.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

1. **Relocated App Tests & Detekt**:

   ```zsh
   ./gradlew -p frontend :apps:internal:terminal:gradle-build-viewer:detekt :apps:internal:terminal:gradle-build-viewer:test :apps:internal:terminal:gradle-build-viewer:installDist
   ./gradlew -p frontend :apps:internal:terminal:roadmap:detekt :apps:internal:terminal:roadmap:test :apps:internal:terminal:roadmap:installDist
   ```

2. **Root Build Report Collection**:

   ```zsh
   ./gradlew :collectBuildReports
   mise run dev:build-viewer --offline --summary
   ```

   Confirm `internal` included build is gone and both apps appear under `ai-job-tracker_frontend`.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-24/000200_relocate-internal-apps-to-frontend.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
