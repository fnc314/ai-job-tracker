## `dev:build-viewer`

Collect Gradle build reports across included builds and launch the interactive gradle-build-viewer TUI

- **Usage:** `dev:build-viewer [FLAGS] [gradle_args]…`

### Arguments

- **`[gradle_args]…`** — Additional Gradle flags or -P/-D properties forwarded after --

### Flags

- **`-p --port <port>`** — Loopback HTTP server port (forwarded as -PbuildReportPort=&lt;port>)
- **`--serve-only`** — Start the local loopback HTTP server (:serveBuildReport) without launching the TUI
- **`-r --refresh`** — Force fresh report collection across all projects (--rerun-tasks)
- **`--offline`** — Skip Gradle collection and open the cached workspace-report.json directly
- **`--summary`** — Print a non-interactive workspace summary and exit
- **`--project <path>`** — Initial project filter query
- **`--root <dir>`** — Build-viewer root directory (default: current directory or repo root; also AIJT_BUILD_VIEWER_ROOT)
