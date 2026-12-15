# Implementation Plan: Material 3 Expressive Waveform Indicator & Scrape In-Progress Experience

**Status:** Completed  
**Date:** 2026-12-15  
**Target:** frontend  
**Harness:** Antigravity  
**Model:** gemini-4-neon  
**Session:** e455ff9d-4d51-4517-be8f-a2b352e2168b  

---

## 1. Executive Summary & Goals

Add a dedicated **"scrape in progress"** experience to the Scrape flow and introduce a reusable **Material 3 Expressive animated waveform indicator** (`ExpressiveWaveformIndicator`) in `frontend/core/widgets` to denote long-running API calls app-wide (`ScrapeScreen`, `AiApplyScreen`, and `JobApplicationDetailsScreen`), delegating implementation to `Junie CLI`.

---

## 2. Architecture & Design Principles

- **Pure Compose Multiplatform Waveform**: Implement `ExpressiveWaveformIndicator` using `Canvas` + `rememberInfiniteTransition()` with smooth organic/pseudo-random amplitude modulation so it works identically across Android, iOS, Desktop, JS, and WasmJS without experimental API lock-in.
- **Design System Tokens**: Use `MaterialTheme.colorScheme.primary` (active wave), `MaterialTheme.colorScheme.secondaryContainer` (track), and `MaterialTheme.spacing.*` / `MaterialTheme.componentSizes.*` tokens (zero literal `dp` constants per `AGENTS.md`).
- **Repository Standards**: 2-space indentation, complete KDoc on all `public` declarations, `modifier: Modifier = Modifier` as the first optional parameter, Detekt & Konsist compliance.
- **Junie CLI Delegation**: Partition execution into 4 focused, module-scoped `TERM=xterm-256color script -q /dev/null junie --trust-project --task "..."` invocations (`core:widgets`, `features:scrape`, `features:ai-apply`, `features:job-application-details`).

---

## 3. Proposed Changes & Implementation Steps

### 3.1 Core Widgets (`frontend/core/widgets`)

- **[NEW]** `frontend/core/widgets/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/widgets/ExpressiveWaveformIndicator.kt`
  - Public `@Composable fun ExpressiveWaveformIndicator(modifier: Modifier = Modifier, message: String? = null)` rendering a Material 3 Expressive animated wavy progress bar with optional status `message` and accessibility `contentDescription`.

### 3.2 Scrape In-Progress Experience (`frontend/features/scrape/ui`)

- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeUiState.kt`
  - Add `val isScraping: Boolean = false` to `ScrapeUiState.Content`.
- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeViewModel.kt`
  - In `ScrapeUiIntent.Launch`, set `isScraping = true` on `Content` before calling `launchScrape(...)`, and clear `isScraping = false` on completion/error.
- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeScreen.kt`
  - Render `ExpressiveWaveformIndicator(message = ...)` banner when `current.isScraping` is `true`, disable the `+ New Scrape` button while `current.isScraping`, and replace bare `Text("Loading scraped roles…")` with `LoadingWidget`.
- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeHistoryScreen.kt`
  - Replace bare `Text("Loading scrape history…")` with `LoadingWidget`.

### 3.3 App-Wide Long-Running API Calls

- **[MODIFY]** `frontend/features/ai-apply/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/aiapply/ui/AiApplyScreen.kt`
  - Replace both `LinearProgressIndicator` usages (evaluation/submission and artifact drafting) with `ExpressiveWaveformIndicator`.
- **[MODIFY]** `frontend/features/job-application-details/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/JobApplicationDetailsScreen.kt`
  - Replace `LinearProgressIndicator` (when `state.isUpdating`) with `ExpressiveWaveformIndicator`.

### 3.4 Async Scrape Jobs & Push Notifications (`backend/service` & `frontend/features/scrape`)

- **Root Cause**: `POST /jobs/scrape` executes all requested portals synchronously inside the HTTP handler, while Ktor/OkHttp on Android defaults to a 10s socket timeout — causing `SocketTimeoutException` when many or all portals are selected.
- **[NEW]** `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/ScrapeJobRunner.kt` (modeled on `ArtifactJobRunner.kt`):
  - Accepts `POST /jobs/scrape?async=true` and returns `202 Accepted` immediately with `ScrapeJobSnapshot(jobId, status = "RUNNING", totalPortals, completedPortals = 0, ...)`.
  - Runs portals concurrently in a background `CoroutineScope(SupervisorJob() + Dispatchers.IO)` with per-portal error isolation, updating `completedPortals` / `portalStatuses` in memory & Firestore (`scrape-jobs/{jobId}`) as each portal finishes.
  - Persists the final `scrape-sessions/{sessionId}` and `scraped-postings`, marks the job `SUCCESS` with `sessionId`, and dispatches an FCM push notification via `NotificationDispatchService` when complete.
- **[MODIFY]** `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/ScrapingRoutes.kt`
  - Support `?async=true` on `POST /jobs/scrape` (keeping sync default backward-compatible for CLI/tests) and add `GET /scrape/jobs/{jobId}` returning `ScrapeJobSnapshot`.
- **[MODIFY]** `frontend/features/scrape/data/.../NetworkScrapeDataSourceImpl.kt` & `ScrapeDataSource.kt`
  - Launch via `POST /jobs/scrape?async=true`, poll `GET /scrape/jobs/{jobId}` every 2s emitting live progress (`completedPortals / totalPortals`), and return `sessionId` when `SUCCESS`.
- **[MODIFY]** `frontend/features/scrape/ui/.../ScrapeUiState.kt`, `ScrapeViewModel.kt`, `ScrapeScreen.kt`
  - Show live portal progress message (e.g. `"Scraping portals (4/12)…"`) beneath `ExpressiveWaveformIndicator` while `isScraping` is `true`.

### 3.5 Junie CLI Delegation Commands

1. **Core Widgets**: `TERM=xterm-256color script -q /dev/null junie --trust-project --task "Create ExpressiveWaveformIndicator.kt in frontend/core/widgets/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/widgets/ implementing a Material 3 Expressive animated waveform indicator using Canvas and rememberInfiniteTransition with smooth organic/pseudo-random wave movement, optional message: String? = null, accessibility semantics, MaterialTheme color/spacing/componentSizes tokens (no literal dp), and full KDoc. Follow AGENTS.md. Do not run gradlew."`
2. **Scrape In-Progress**: `TERM=xterm-256color script -q /dev/null junie --trust-project --task "In frontend/features/scrape/ui: (1) Add val isScraping: Boolean = false to ScrapeUiState.Content; (2) Set isScraping = true during ScrapeUiIntent.Launch in ScrapeViewModel and clear it on completion/error; (3) In ScrapeScreen, render ExpressiveWaveformIndicator(message = \"Scraping job portals…\") when current.isScraping, disable + New Scrape while isScraping, and replace bare loading Text with LoadingWidget; (4) Replace bare loading Text in ScrapeHistoryScreen with LoadingWidget. Follow AGENTS.md. Do not run gradlew."`
3. **AI Apply**: `TERM=xterm-256color script -q /dev/null junie --trust-project --task "In frontend/features/ai-apply/ui/.../AiApplyScreen.kt, replace both LinearProgressIndicator usages (evaluation/submission and artifact drafting) with ExpressiveWaveformIndicator from core:widgets. Follow AGENTS.md. Do not run gradlew."`
4. **Job Application Details**: `TERM=xterm-256color script -q /dev/null junie --trust-project --task "In frontend/features/job-application-details/ui/.../JobApplicationDetailsScreen.kt, replace LinearProgressIndicator (when state.isUpdating) with ExpressiveWaveformIndicator from core:widgets. Follow AGENTS.md. Do not run gradlew."`
5. **Backend Async Scrape Jobs**: `TERM=xterm-256color script -q /dev/null junie --trust-project --task "In backend/service: (1) Create ScrapeJobRunner.kt (modeled on ArtifactJobRunner.kt) to run multi-portal scrapes asynchronously in a background CoroutineScope, tracking per-portal progress in memory and Firestore (scrape-jobs/{jobId}) and dispatching an FCM completion notification via NotificationDispatchService; (2) Update ScrapingRoutes.kt to support POST /jobs/scrape?async=true (returning 202 Accepted with ScrapeJobSnapshot) and GET /scrape/jobs/{jobId}; (3) Add unit tests in SkillAndScrapeRoutesTest.kt. Follow AGENTS.md. Do not run gradlew."`

---

## 4. Verification Plan & Testing Checklist

- [ ] Unit tests pass: `./gradlew :frontend:core:widgets:jvmTest :frontend:features:scrape:ui:jvmTest :frontend:features:ai-apply:ui:jvmTest :frontend:features:job-application-details:ui:jvmTest`
- [ ] Detekt passes: `mise run detekt`
- [ ] Manual verification of `ExpressiveWaveformIndicator` on Android/Desktop during Scrape, AI Apply, and Application Detail updates.

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-15/060517_expressive-waveform-long-running-api-calls.md`
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
