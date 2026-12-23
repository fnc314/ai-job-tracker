# Implementation Plan: Modular Release & Parallel Documentation Workflows

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** repository-wide (`.github/workflows/`, `frontend/apps/android/build.gradle.kts`)  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 55471618-f199-4273-a3f3-86c0116e83ff  

---

## 1. Executive Summary & Goals

Currently, `.github/workflows/pages.yml` runs all documentation generation steps sequentially inside a single `build` job (Dokka API docs, Mise task docs, Android Navigation Graph Robolectric rendering, and `buildDocsSite`), alongside `deploy-backend.yml`. This makes release builds slow, couples unrelated toolchains (Android SDK + JDK 21 + Robolectric vs. Dokka vs. Mise), and prevents re-running or invoking individual documentation generators independently.

In addition, `:frontend:apps:android:testDebugUnitTest` (`NavGraphRobolectricRenderTest`) has been failing in CI with `MavenArtifactFetcher` -> `HttpURLConnection` `IOException` when Robolectric attempts to download `android-all-instrumented` at test runtime.

This plan decomposes the release pipeline into a clean 3-tier reusable GitHub Actions workflow architecture:

1. **Tier 1 — Individual Documentation Contribution Workflows** (each runnable standalone via `workflow_dispatch` and callable via `workflow_call`, running in parallel):
   - `.github/workflows/docs-dokka.yml` — generates Dokka HTML into `dokka/` and uploads artifact `docs-dokka`
   - `.github/workflows/docs-mise-tasks.yml` — generates Mise task docs into `docs/mise/` and uploads artifact `docs-mise-tasks`
   - `.github/workflows/docs-navgraph.yml` — generates Android navgraph JSON & Compose preview thumbnails into `build/docs/navgraph/` and uploads artifact `docs-navgraph`
2. **Tier 2 — Website Assembly & Pages Deployment Workflow**:
   - `.github/workflows/docs-site.yml` — invokes all three Tier 1 workflows in parallel, downloads their artifacts into the expected repository paths, runs `./gradlew :buildDocsSite`, and deploys `build/gh-pages` to GitHub Pages.
3. **Tier 3 — Release Orchestrator Workflow** (triggered on `version/*` tag push from `mise run release`):
   - `.github/workflows/release.yml` (replacing `.github/workflows/pages.yml`) — invokes `docs-site.yml` and `deploy-backend.yml` in parallel.
4. **Robolectric Offline Dependency Fix**:
   - Resolve `org.robolectric:android-all-instrumented:15-robolectric-12650502-i7` through a Gradle configuration in `frontend/apps/android/build.gradle.kts` and pass `-Drobolectric.offline=true` + `-Drobolectric.dependency.dir=...` to `Test` tasks so CI never relies on Robolectric's uncached `HttpURLConnection` fetcher.

---

## 2. Architecture & Design Principles

```mermaid
flowchart TD
    Tag["git push tag version/* (mise run release)"] --> Release["release.yml (Tier 3 Orchestrator)"]

    Release --> DocsSite["docs-site.yml (Tier 2 Website Assembly & Deploy)"]
    Release --> Backend["deploy-backend.yml (Cloud Run Deployment)"]

    DocsSite --> Dokka["docs-dokka.yml (Tier 1)"]
    DocsSite --> Mise["docs-mise-tasks.yml (Tier 1)"]
    DocsSite --> NavGraph["docs-navgraph.yml (Tier 1)"]

    Dokka -->|artifact: docs-dokka| Assemble["assemble job (:buildDocsSite)"]
    Mise -->|artifact: docs-mise-tasks| Assemble
    NavGraph -->|artifact: docs-navgraph| Assemble

    Assemble -->|pages artifact| DeployPages["deploy job (GitHub Pages)"]
```

### Design Invariants

- **GitHub Actions Nesting Depth**: 3 levels (`release.yml` -> `docs-site.yml` -> `docs-*.yml`), well within GitHub's 4-level reusable workflow limit.
- **Artifact Handoff**: Artifacts uploaded by Tier 1 reusable workflows are scoped to the top-level workflow run and downloaded by `docs-site.yml`'s `assemble` job directly into `dokka/`, `docs/mise/`, and `build/docs/navgraph/` before invoking `:buildDocsSite`.
- **Minimal Permissions**: Each reusable workflow declares only the permissions it needs (`contents: read` for Tier 1; `contents: read`, `pages: write`, `id-token: write` for `docs-site.yml`; `contents: read`, `id-token: write` for `deploy-backend.yml`).
- **Gradle Cache Reuse**: Every Gradle-invoking workflow (`docs-dokka.yml`, `docs-navgraph.yml`, `docs-site.yml`, `deploy-backend.yml`) configures `gradle/actions/setup-gradle@v6` with `cache-disabled: false` and `cache-read-only: ${{ github.ref != 'refs/heads/main' && !startsWith(github.ref, 'refs/tags/version/') }}` so `main` and `version/*` tag runs both **read from** and **populate** the Gradle cache (instead of falling back to read-only mode on tag refs).
- **Lint Compliance**: All new and modified workflows must pass `mise run arbitre` (`arbitre --profile correctness`).

---

## 3. Proposed Changes & Implementation Steps

### Component 1: Robolectric Offline Dependency Resolution

#### [MODIFY] `frontend/apps/android/build.gradle.kts`

- Add a non-consumable, resolvable `robolectricDeps` configuration containing `org.robolectric:android-all-instrumented:15-robolectric-12650502-i7`.
- Register a `syncRobolectricDeps` (`Sync`) task copying `robolectricDeps` into `layout.buildDirectory.dir("robolectric-deps")`.
- Wire `tasks.withType<Test>().configureEach` to depend on `syncRobolectricDeps` and provide `-Drobolectric.offline=true` and `-Drobolectric.dependency.dir=<dir>` via `CommandLineArgumentProvider` (configuration-cache safe).

---

### Component 2: Tier 1 Individual Documentation Workflows

#### [NEW] `.github/workflows/docs-dokka.yml`

- Triggers: `workflow_call`, `workflow_dispatch`.
- Steps: Checkout (`fetch-depth: 0`), Install Zsh, Set up JDK 27, Setup Gradle, Cache Dokka external package lists (`~/.gradle/caches/dokka`), Set up mise (`install: false`), Run `mise run --skip-tools docs:generate` (`shell: zsh {0}`), Upload `dokka/` as artifact `docs-dokka` (`retention-days: 1`).

#### [NEW] `.github/workflows/docs-mise-tasks.yml`

- Triggers: `workflow_call`, `workflow_dispatch`.
- Steps: Checkout, Install Zsh, Set up mise (`install: false`), Run `mise run --skip-tools docs:tasks` (`shell: zsh {0}`), Upload `docs/mise/` as artifact `docs-mise-tasks` (`retention-days: 1`).

#### [NEW] `.github/workflows/docs-navgraph.yml`

- Triggers: `workflow_call`, `workflow_dispatch`.
- Steps: Checkout, Install Zsh, Set up JDK 21 + JDK 27, Setup Gradle, Configure Environment & Android SDK licenses, Copy `google-services.json.example` if missing, Run `./gradlew :exportNavGraphAssets ...`, Upload `build/docs/navgraph/` as artifact `docs-navgraph` (`retention-days: 1`).

---

### Component 3: Tier 2 Website Assembly & Pages Deployment Workflow

#### [NEW] `.github/workflows/docs-site.yml`

- Triggers: `workflow_call`, `workflow_dispatch`.
- Permissions: `contents: read`, `pages: write`, `id-token: write`.
- Concurrency: `group: 'pages'`, `cancel-in-progress: false`.
- Jobs:
  1. `dokka` -> `uses: ./.github/workflows/docs-dokka.yml`
  2. `mise-tasks` -> `uses: ./.github/workflows/docs-mise-tasks.yml`
  3. `navgraph` -> `uses: ./.github/workflows/docs-navgraph.yml`
  4. `assemble` (`needs: [dokka, mise-tasks, navgraph]`):
     - Checkout (`fetch-depth: 0`)
     - Set up JDK 27 + Setup Gradle
     - Download `docs-dokka` -> `dokka`, `docs-mise-tasks` -> `docs/mise`, `docs-navgraph` -> `build/docs/navgraph`
     - Run `./gradlew :buildDocsSite -PsiteOutput=build/gh-pages -PsiteDomain=ai-job-tracker.fnc314.dev`
     - Upload Pages artifact (`actions/upload-pages-artifact@v5`, `path: build/gh-pages`)
  5. `deploy` (`needs: [assemble]`):
     - `environment: name: github-pages`, `actions/deploy-pages@v5`

---

### Component 4: Tier 3 Release Orchestrator

#### [NEW] `.github/workflows/release.yml`

- Triggers: `push: tags: ['version/*']`, `workflow_dispatch`.
- Permissions: `contents: read`, `pages: write`, `id-token: write`.
- Jobs (run in parallel):
  1. `docs-site` -> `uses: ./.github/workflows/docs-site.yml`
  2. `deploy-backend` -> `uses: ./.github/workflows/deploy-backend.yml` (`secrets: inherit`)

#### [DELETE] `.github/workflows/pages.yml`

- Replaced by `release.yml` + `docs-site.yml` + Tier 1 workflows.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

1. **Workflow Linting**:

   ```zsh
   mise run arbitre
   ```

   Confirm 0 errors across all workflow YAML files.
2. **Robolectric Offline Mode Verification**:

   ```zsh
   ./gradlew -p frontend :apps:android:testDebugUnitTest --tests "*NavGraphRobolectricRenderTest*" --rerun-tasks
   ```

   Confirm `BUILD SUCCESSFUL` with zero network fetches by `MavenArtifactFetcher` and valid configuration cache storage.

### Manual Verification

- After committing, pushing, and cutting a release (or triggering `release.yml` / `docs-site.yml` via `workflow_dispatch`), verify in GitHub Actions UI that:
  - `docs-dokka`, `docs-mise-tasks`, and `docs-navgraph` execute in parallel.
  - `assemble` downloads all 3 artifacts and passes `:buildDocsSite` with 0 broken links.
  - `deploy` updates `https://ai-job-tracker.fnc314.dev/` and `deploy-backend` deploys to Cloud Run in parallel.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/152500_modular-release-and-docs-workflows.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
