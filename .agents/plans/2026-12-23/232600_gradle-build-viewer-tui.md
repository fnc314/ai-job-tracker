# Implementation Plan: Self-Reporting Gradle Build Plugins, Local HTTP Server & Terminal Viewer (`gradle-build-viewer`)

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** repository-wide (`gradle/tools/plugins-projects/`, `gradle/tools.versions.toml`, `build.gradle.kts`, `internal/apps/terminal/gradle-build-viewer/`, `.config/mise/tasks/dev/`)  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 55471618-f199-4273-a3f3-86c0116e83ff  

---

## 1. Executive Summary & Goals

Inspecting a composite Gradle monorepo with 8 included builds (`backend`, `frontend`, `records`, `internal`, `tests`, `gradle/tools/plugins-{projects,docs,settings}`) currently requires running verbose, per-project `./gradlew <project>:properties`, `:tasks --all`, and `:dependencies` commands.

This plan introduces a **Gradle-idiomatic, Isolated-Projects-compliant** 3-part architecture:

1. **Self-Reporting Gradle Plugins & Tasks (`gradle/tools/plugins-projects`)**:
   - **`ProjectBuildReportPlugin` (`projects-build-report`)**: Applied to every subproject (wired into base convention plugins), registering `reportProjectBuildInfo` to self-report each project's `:properties`, `:tasks`, applied plugins, configured extensions, configurations, and outgoing dependencies (with versions) into `build/reports/build-info/project-report.json`, exposed via a consumable `buildReportElements` configuration.
   - **`RootBuildReportPlugin` (`projects-build-report-root`)**: Applied to the root project, collecting all per-project JSON reports across the root and included builds into `build/reports/build-info/workspace-report.json` (`:collectBuildReports`), spinning up a lightweight local loopback HTTP server (`127.0.0.1:<port>`), and launching the terminal UI (`:viewBuild`).
2. **Local Loopback HTTP Server**:
   - Serves `GET /api/build-report.json` (the aggregated workspace report) and `GET /health` on `127.0.0.1:<ephemeral-or-configured-port>` using JDK's built-in `com.sun.net.httpserver.HttpServer` (zero extra runtime dependencies).
3. **Vim-Like Terminal UI (`internal/apps/terminal/gradle-build-viewer`)**:
   - Built with Kotlin/JVM, Clikt, Mordant, and `kotlinx.serialization` (akin to `frontend/apps/cli` and `internal/apps/terminal/roadmap`), fetching the JSON over HTTP from the local server (`--url http://127.0.0.1:<port>/api/build-report.json`) and presenting an interactive Vim-like analytical view of all included builds.

---

## 2. Architecture & Design Principles

```mermaid
flowchart TD
    subgraph Subprojects ["Each Project Across Root & Included Builds"]
        P1["Project A\n(projects-build-report)"] -->|reportProjectBuildInfo| J1["project-report.json"]
        P2["Project B\n(projects-build-report)"] -->|reportProjectBuildInfo| J2["project-report.json"]
    end

    J1 -->|buildReportElements| Collect[":collectBuildReports\n(RootBuildReportPlugin)"]
    J2 -->|buildReportElements| Collect

    Collect --> WorkspaceJSON["build/reports/build-info/workspace-report.json"]
    WorkspaceJSON --> Server["Local Loopback HTTP Server\n127.0.0.1:port/api/build-report.json"]
    Server -->|HTTP GET| TUI["internal/apps/terminal/gradle-build-viewer\n(Clikt + Mordant Vim-like TUI)"]
```

### Key Architectural Decisions

- **Isolated Projects & Configuration Cache Safe**:
  - Every project self-reports **only its own** properties, tasks, plugins, extensions, and dependencies at configuration/execution time via `ReportProjectBuildInfoTask`, avoiding cross-project `allprojects {}` coupling.
  - Per-project JSON artifacts are exchanged via typed Gradle outgoing/resolvable configurations (`buildReportElements` / `buildReport`), mirroring the repo's 3-layer Dokka architecture.
- **Zero-Dependency Loopback HTTP Server**:
  - Uses `com.sun.net.httpserver.HttpServer` bound strictly to `127.0.0.1` (loopback only) to serve `workspace-report.json`.
  - `:viewBuild` starts the server on an ephemeral port, launches `apps-terminal-gradle-build-viewer --url http://127.0.0.1:<port>/api/build-report.json`, and shuts down the server cleanly when the TUI exits.
  - `:serveBuildReport` can also be run standalone (e.g., on port `8787`) so developers can attach `gradle-build-viewer` or `curl` from any terminal.
- **Vim-Like TUI (`internal/apps/terminal/gradle-build-viewer`)**:
  - **Left Pane (Tree)**: Included Builds → Subprojects (`j`/`k` or `↑`/`↓`, `h`/`l` or `Enter` expand/collapse, `gg`/`G`, `/` fuzzy filter)
  - **Right Pane (Tabs `1`–`6` or `Tab`/`Shift+Tab`)**:
    1. `Overview & Properties` — coordinates, version, dir, filtered `:properties`
    2. `Dependencies` — outgoing (`→`) and computed incoming/reverse (`←`) project & external dependencies with versions
    3. `Plugins` — applied plugin IDs & classes
    4. `Extensions` — configured extensions & public types
    5. `Tasks` — registered tasks grouped by `group` with descriptions (replaces `:tasks --all`)
    6. `Graph` — ASCII dependency & reverse-impact tree across included builds
  - **Global Keys**: `/` filter, `r` re-fetch from HTTP server, `?` help, `q` / `Esc` quit.
- **Repo Standards Compliance**:
  - Explicit visibility modifiers (`public`, `internal`, `private`) and complete KDoc on all non-`private` declarations (enforced by `mise run konsist` and `mise run detekt`).
  - 2-space indentation per `.editorconfig`.

---

## 3. Proposed Changes & Implementation Steps

### Component 1: Self-Reporting Gradle Plugins (`gradle/tools/plugins-projects`)

- **[NEW]** `gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradletools/projects/report/`:
  - `ProjectBuildReportPlugin.kt` — registers `reportProjectBuildInfo` (`ReportProjectBuildInfoTask`) and consumable `buildReportElements` configuration.
  - `ReportProjectBuildInfoTask.kt` — writes `build/reports/build-info/project-report.json` with project coordinates, `:properties`, `:tasks`, applied plugins, extensions, and configurations/dependencies.
  - `RootBuildReportPlugin.kt` — resolves `buildReportElements` across included builds, registers `:collectBuildReports` (`CollectBuildReportsTask`), `:serveBuildReport`, and `:viewBuild`.
  - `CollectBuildReportsTask.kt` — merges all per-project JSONs into `build/reports/build-info/workspace-report.json` and computes reverse/incoming dependency edges.
- **[MODIFY]** `gradle/tools/plugins-projects/build.gradle.kts` & `gradle/tools.versions.toml` — register `projects-build-report` and `projects-build-report-root` plugin IDs.
- **[MODIFY]** Base convention plugins in `gradle/tools/plugins-projects` — apply `ProjectBuildReportPlugin` so all projects self-report automatically.
- **[MODIFY]** Root `build.gradle.kts` — apply `tools.plugins.projects.build.report.root` and wire `buildReport` dependencies for `records`, `tools`, `backend`, `frontend`, and `internal`.

---

### Component 2: Terminal UI (`internal/apps/terminal/gradle-build-viewer`)

- **[MODIFY]** `internal/settings.gradle.kts` — include `:apps-terminal-gradle-build-viewer` mapped to `apps/terminal/gradle-build-viewer`.
- **[MODIFY]** `gradle/local.versions.toml` — add `internal-apps-terminal-gradle-build-viewer` to `[libraries]` and `internal` bundle.
- **[NEW]** `internal/apps/terminal/gradle-build-viewer/build.gradle.kts` — `tools.plugins.projects.kotlin.jvm`, `application`, `libs.plugins.kotlinSerialization`, dependencies on `clikt`, `mordant`, `mordant.jna`, `kotlinx.serialization.json`, `kotlin.test`.
- **[NEW]** `internal/apps/terminal/gradle-build-viewer/src/main/kotlin/dev/fnc314/tools/jobtracker/internal/terminal/gradlebuildviewer/`:
  - `Main.kt` — Clikt CLI (`--url <http-url>`, `--file <json-path>`, `--summary` non-interactive mode)
  - `client/BuildReportClient.kt` — fetches & deserializes `WorkspaceBuildReport` from the local HTTP server (`java.net.http.HttpClient`)
  - `model/WorkspaceBuildReport.kt` & `model/BuildReportIndex.kt` — `@Serializable` models, reverse-dependency lookup, fuzzy search, ASCII graph builder
  - `ui/BuildViewerApp.kt` & `ui/BuildViewerRenderer.kt` — Vim-like split-pane Mordant TUI with raw `stty` key handling
- **[NEW]** `internal/apps/terminal/gradle-build-viewer/src/test/kotlin/.../BuildReportIndexTest.kt` — unit tests for JSON parsing, HTTP client fetch against an in-memory `HttpServer`, reverse-dependency direction calculation, and filtering.

---

### Component 3: Mise Convenience Task & Gradle Flag Forwarding

- **[NEW]** `.config/mise/tasks/dev/build-viewer.zsh` — Mise task (`mise run dev:build-viewer`) with full `#USAGE` metadata exposing Gradle flags and viewer configuration:
  - `-p, --port <port>` — loopback HTTP server port (forwarded as `-PbuildReportPort=<port>`)
  - `--serve-only` — run `:serveBuildReport` without launching the TUI
  - `-r, --refresh` — force fresh report collection (`--rerun-tasks`)
  - `--offline` — skip Gradle collection and open the cached `workspace-report.json`
  - `--summary` — print non-interactive workspace summary and exit
  - `--project <path>` — focus/filter a specific subproject on launch
  - `-- <gradle-args...>` — forward arbitrary Gradle flags and `-P` / `-D` properties directly to `./gradlew` (e.g., `--no-build-cache`, `--info`, `--configuration-cache=false`)

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

1. **Plugin & TUI Unit Tests**:

   ```zsh
   ./gradlew -p gradle/tools/plugins-projects check
   ./gradlew -p internal :apps-terminal-gradle-build-viewer:test
   ```

2. **End-to-End Report Collection & HTTP Summary Smoke Test**:

   ```zsh
   ./gradlew :collectBuildReports
   ./internal/apps/terminal/gradle-build-viewer/build/install/apps-terminal-gradle-build-viewer/bin/apps-terminal-gradle-build-viewer --file build/reports/build-info/workspace-report.json --summary
   ```

3. **Static Analysis & Architecture**:

   ```zsh
   mise run detekt
   mise run konsist
   ```

### Manual Verification

- Run `./gradlew :viewBuild --console=plain` and `mise run dev:build-viewer`.
- Verify the local HTTP server starts on `127.0.0.1`, the TUI loads all included builds over HTTP, and `j`/`k`/`h`/`l`/`/`/`1`–`6`/`r`/`q` work cleanly with zero leaked background server processes on exit.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/232600_gradle-build-viewer-tui.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
