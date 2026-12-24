# Self-Contained Ejectable `gradle/tools/build-viewer` Plugins & Scoped Invocation Root

- **Status:** Completed
- **Date:** 2026-12-24
- **Target:** Repository-Wide (`gradle/tools/build-viewer/`, `gradle/tools/plugins-projects/`, `frontend/apps/internal/terminal/gradle-build-viewer/`, `.config/mise/tasks/dev/build-viewer.zsh`)
- **Harness:** `agy-cli`
- **Model:** Gemini
- **Session:** `55471618-f199-4273-a3f3-86c0116e83ff`

---

## Goal Description

Fully encapsulate and isolate the **Gradle build-analysis plugins and JSON report schema** (settings plugin, project/root reporting plugins, and shared data model) inside a **self-contained, consumer-agnostic, ejectable composite build** at `gradle/tools/build-viewer/` — ready to be extracted into its own standalone repository and published/consumed like `version-catalogs-builder` and `project-collections`.

The Gradle plugins produce the canonical JSON (`workspace-report.json` and optional loopback HTTP endpoint) without coupling to any specific UI consumer. Our existing Mordant TUI remains in `frontend/apps/internal/terminal/gradle-build-viewer/` and is updated as a consumer of the enriched schema with **invocation-site root scoping** (`--root` / `AIJT_BUILD_VIEWER_ROOT`).

---

## User Review Required

> [!IMPORTANT]
> **Option A Selected + Conditional `autoApply` Extension:**
>
> - **Default (`autoApply = false`):** `BuildViewerSettingsPlugin` captures the official `includeBuild` topology (`name`, physical `dir`, `officialPath`) without registering `gradle.beforeProject`, keeping the build 100% compatible with Gradle Isolated Projects. Everything currently working (`ProjectCoordinatesConventionPlugin` -> `ProjectBuildReportPlugin` + `buildReport(local.bundles.*)`) continues to work without breaking.
> - **Opt-in (`buildViewer { autoApply.set(true) }`):** Conditionally registers `settings.gradle.beforeProject { ... }` to auto-apply the project reporting plugin across all subprojects for consumers who want zero-boilerplate setup (when Isolated Projects is disabled).

> [!NOTE]
> **Invocation Root Precedence:**
>
> 1. Explicit CLI flag `--root <path>`
> 2. Environment variable `AIJT_BUILD_VIEWER_ROOT`
> 3. Current working directory (`$PWD`) if inside the repo, otherwise repo root (directory containing `gradlew`)

---

## Proposed Architecture (`gradle/tools/build-viewer/`)

```mermaid
flowchart TD
    Root["gradle/tools/build-viewer (ejectable, consumer-agnostic)"]
    Model[":model — @Serializable report & topology schema"]
    SettingsPlugin[":plugin-settings — BuildViewerSettingsPlugin + buildViewer { autoApply }"]
    ProjectPlugin[":plugin-project — ProjectBuildReportPlugin & RootBuildReportPlugin"]
    Json["workspace-report.json / loopback HTTP"]
    Tui["frontend/apps/internal/terminal/gradle-build-viewer (consumer)"]

    SettingsPlugin --> Model
    ProjectPlugin --> Model
    ProjectPlugin --> Json
    Tui -.->|consumes JSON| Json
```

- **Zero coupling to `ai-job-tracker` or any UI:** Uses neutral package `dev.fnc314.gradle.plugins.buildviewer.*` and plugin IDs:
  - `dev.fnc314.gradle.plugins.build-viewer.settings`
  - `dev.fnc314.gradle.plugins.build-viewer.project`
  - `dev.fnc314.gradle.plugins.build-viewer.root`
- **Standalone Gradle build:** Has its own `settings.gradle.kts` (no dependency on `ai-job-tracker`'s `plugins-settings` or `local.versions.toml`), so ejecting it to its own repo is a clean directory move.

---

## Proposed Changes

### 1. New Self-Contained Plugin Build (`gradle/tools/build-viewer/`)

#### [NEW] `gradle/tools/build-viewer/settings.gradle.kts`

- Declares `rootProject.name = "gradle-build-viewer"` and includes `:model`, `:plugin-settings`, and `:plugin-project`.

#### [NEW] `gradle/tools/build-viewer/model/`

- Shared Kotlin/JVM library with `kotlinx.serialization` containing:
  - `WorkspaceBuildReport` (adds `includedBuilds: List<IncludedBuildInfo>`)
  - `IncludedBuildInfo(name, dir, officialPath)`
  - `ProjectBuildReport` (adds `localPath` alongside full composite `path`, and workspace-root-relative `projectDir`)
  - `ReportedExtension`, `ReportedDependency`, `ReportedTask`

#### [NEW] `gradle/tools/build-viewer/plugin-settings/`

- `BuildViewerSettingsPlugin` (`dev.fnc314.gradle.plugins.build-viewer.settings`) with `BuildViewerSettingsExtension`:

  ```kotlin
  buildViewer {
    autoApply.set(false) // default: Isolated-Projects safe; true enables gradle.beforeProject auto-apply
  }
  ```

- Captures `settings.gradle.includedBuilds` (`name`, physical `dir` relative to `settings.rootDir`, `officialPath`) in `settingsEvaluated` so `:collectBuildReports` includes official `includeBuild` topology.

#### [NEW] `gradle/tools/build-viewer/plugin-project/`

- Relocates `ProjectBuildReportPlugin`, `ReportProjectBuildInfoTask`, `RootBuildReportPlugin`, `CollectBuildReportsTask`, and `ServeBuildReportTask` out of `gradle/tools/plugins-projects` (dropping any hardcoded `ai-job-tracker` TUI path from the plugin).
- Emits full composite `path` (`:frontend:browser-extensions:safari`, `:plugins-projects`), `localPath` (`:browser-extensions:safari`, `:`), and workspace-root-relative `projectDir` (`frontend/browser-extensions/safari`, `gradle/tools/plugins-projects`).
- Supports `-PbuildReportRoot=<rel-path>` on `:collectBuildReports`.

---

### 2. Wire `gradle/tools/build-viewer` into `ai-job-tracker`

#### [MODIFY] `settings.gradle.kts`, `gradle/tools.versions.toml`, `build.gradle.kts`, `gradle/tools/plugins-projects/`

- Add `includeBuild("gradle/tools/build-viewer")` in `pluginManagement` and root `settings.gradle.kts`.
- Apply `dev.fnc314.gradle.plugins.build-viewer.settings` in root `settings.gradle.kts` (with default `autoApply = false`).
- Update `ProjectCoordinatesConventionPlugin` to apply `dev.fnc314.gradle.plugins.build-viewer.project` and remove the old `report/` package from `gradle/tools/plugins-projects` (updating `plugins-projects/api/*.api` via `updateKotlinAbi`).

---

### 3. Consumer Updates (`frontend/apps/internal/terminal/gradle-build-viewer/` & `.config/mise/tasks/dev/build-viewer.zsh`)

#### [MODIFY] `frontend/apps/internal/terminal/gradle-build-viewer/`

- Stays in `frontend/apps/internal/terminal/gradle-build-viewer/` as a JSON consumer.
- Adds `--root <rel-path>` CLI option (default `""` = repo root):
  - Filters projects to those under the active root.
  - Displays `Dir:` relative to the active root and shows `[root: <rel-path>]` in the header bar.
  - Overview pane displays `Path:` (official composite path), `Local Path:`, `Included Build:` (with physical `includeBuild` dir), and `Dir:` (relative to invocation root).

#### [MODIFY] `.config/mise/tasks/dev/build-viewer.zsh`

- Add `--root <dir>` flag and `AIJT_BUILD_VIEWER_ROOT` env var (defaulting to `.` / `$PWD` if inside repo, else repo root where `gradlew` lives).
- When rooted at a subdirectory (e.g. `frontend/apps`), scope Gradle collection to only the matching project(s) under that root instead of analyzing all 97 projects, and pass `--root <rel-path>` to the TUI.

---

## Verification Plan

### Automated Tests

1. `./gradlew -p gradle/tools/build-viewer check` (unit tests for `:model`, `:plugin-settings`, `:plugin-project`).
2. `./gradlew -p gradle/tools/plugins-projects updateKotlinAbi` followed by `./gradlew -p gradle/tools/plugins-projects check`.
3. `./gradlew -p frontend :apps:internal:terminal:gradle-build-viewer:test :apps:internal:terminal:gradle-build-viewer:installDist`.
4. `./gradlew :collectBuildReports` (Configuration Cache stored, all included builds + `includedBuilds` topology present).

### Manual Verification

1. Repo root: `mise run dev:build-viewer --summary` -> all included builds, `plugins-projects` shows `Path: :plugins-projects` and `Dir: gradle/tools/plugins-projects`.
2. Subdirectory: `(cd frontend/apps && mise run dev:build-viewer --summary)` -> analyzes only `frontend/apps/*` with `Dir:` relative to `frontend/apps`.
3. Env var: `AIJT_BUILD_VIEWER_ROOT=gradle/tools mise run dev:build-viewer --summary` -> shows only `gradle/tools/*` builds.
