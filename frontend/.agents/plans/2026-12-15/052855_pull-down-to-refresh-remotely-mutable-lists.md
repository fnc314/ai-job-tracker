# Implementation Plan: Pull-Down-to-Refresh Across Remotely Mutable Lists

**Status:** Completed  
**Date:** 2026-12-15  
**Target:** frontend  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (Low)  
**Session:** e455ff9d-4d51-4517-be8f-a2b352e2168b  

---

## 1. Executive Summary & Goals

Ensure every frontend experience displaying a list of items that can be remotely changed supports consistent **pull-down-to-refresh** using Material 3's `PullToRefreshBox`, migrating existing experiences *as is* and delegating implementation to `Junie CLI` (`junie --trust-project --task "..."`).

### Current State Audit

| Experience | Screen(s) | Current Status | Required Work |
| :--- | :--- | :--- | :--- |
| **Scrape Results** | `ScrapeScreen`, `ScrapeHistoryScreen` | No `PullToRefreshBox`; `refresh()` clobbers state with `Loading` | Add `isRefreshing` to `Content` states, non-destructive refresh, wrap lists & empty states in `PullToRefreshBox` |
| **Companies** | `CompaniesListScreen` | Already uses `PullToRefreshBox` | Keep *as is*; enable pull gesture on empty state via scrollable `EmptyStateWidget` |
| **Job Applications** | `JobApplicationsListScreen`, `CompanyDetailsScreen` | Already use `PullToRefreshBox` | Keep *as is*; enable pull gesture on empty state via scrollable `EmptyStateWidget` |
| **Job Application Events** | `JobApplicationEventsScreen` | No `PullToRefreshBox`; no `Refresh` intent or `isRefreshing` | Add `Refresh` intent + `isRefreshing` in `JobApplicationDetailViewModel`, wrap `JetLimeEventsTimeline` in `PullToRefreshBox`, make empty timeline scrollable |
| **Job Application Artifacts** | `JobApplicationDetailsScreen` (`ArtifactsList`) | No `PullToRefreshBox` | Wrap `JobApplicationDetailContent` scrollable body (both Compact 1-column and Wide 2-column layouts) in `PullToRefreshBox` wired to `JobApplicationDetailUiIntent.Refresh` |

---

## 2. Architecture & Design Principles

- **Preserve Existing Layouts *As Is***: Wrap existing list and detail containers in Material 3 `PullToRefreshBox` without altering card layouts, navigation, or toolbar actions.
- **Non-Destructive Refresh**: User-initiated pull-to-refresh must set `isRefreshing = true` on the active `Content` state rather than resetting to `Loading` (which would unmount the list and flash a full-screen spinner).
- **Empty-State Pull Support**: `PullToRefreshBox` relies on nested scroll events; empty-state placeholders inside a `PullToRefreshBox` must include `.verticalScroll(rememberScrollState())` so users can pull to refresh even when 0 items are displayed.
- **Repository Standards**: Follow `AGENTS.md` (2-space indentation, complete KDoc on all `public` declarations, `MaterialTheme.spacing.*` tokens, Detekt & Konsist compliance).
- **Junie CLI Delegation**: Partition execution into 3 focused, module-scoped `junie --trust-project --task "..."` invocations (`core:widgets`, `features:scrape`, `features:job-application-details`).

---

## 3. Proposed Changes & Implementation Steps

### 3.1 Core Widgets (`frontend/core/widgets`)

- **[MODIFY]** `frontend/core/widgets/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/widgets/EmptyStateWidget.kt`
  - Add `.verticalScroll(rememberScrollState())` to the root `Box` so nested scroll events propagate to an enclosing `PullToRefreshBox` (enables empty-state pull-to-refresh on `CompaniesListScreen` and `JobApplicationsListScreen` *as is*).

### 3.2 Scrape Results (`frontend/features/scrape/data` & `frontend/features/scrape/ui`)

- **[MODIFY]** `frontend/features/scrape/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/data/source/impl/NetworkScrapeDataSourceImpl.kt`
  - Filter `getPortalOptions()` to only include search portal skills (`descriptor.id.endsWith("-search")`) so workflow skills like `job-scraper` ("Job Scraper") are excluded from `LaunchScrapeSheet` and cannot trigger a `400 Bad Request` on `POST /jobs/scrape`. Update `NetworkScrapeDataSourceImplTest.kt` to assert `job-scraper` is filtered out.
- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeUiState.kt`
  - Add `val isRefreshing: Boolean = false` and `val errorMessage: String? = null` to `ScrapeUiState.Content`.
  - Add `data object DismissError : ScrapeUiIntent`.
- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeViewModel.kt`
  - Update `refresh(isUserRefresh: Boolean = false)` so user-initiated refreshes set `isRefreshing = true` on existing `Content` instead of resetting to `Loading`, preserve `activeSessionId` if still present in refreshed `sessions`, and clear `isRefreshing = false` on completion/error.
  - When `Launch`, `ApplyPostingAction`, or user-initiated `Refresh` fails while already in `ScrapeUiState.Content`, keep `Content` intact and set `errorMessage` (clearing `isRefreshing = false`) instead of clobbering the screen with `ScrapeUiState.Error`.
  - Handle `ScrapeUiIntent.DismissError` by clearing `errorMessage = null`, and wire `ScrapeUiIntent.Refresh` to `refresh(isUserRefresh = true)`.
- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeScreen.kt`
  - Wrap the postings list and empty-filter state in `PullToRefreshBox(isRefreshing = current.isRefreshing, onRefresh = { viewModel.onIntent(ScrapeUiIntent.Refresh) })`, with `verticalScroll(rememberScrollState())` on the empty-filter state.
  - Replace bare `Text(current.message)` in `ScrapeUiState.Error` with `ErrorBannerWidget(message = current.message, onRetry = { viewModel.onIntent(ScrapeUiIntent.Refresh) })` wrapped in a vertically scrollable `PullToRefreshBox`.
  - Render a dismissible `ErrorBannerWidget` (with Retry / Dismiss) inside `ScrapeUiState.Content` when `current.errorMessage != null`.
  - Add a `LaunchedEffect(Unit)` tab-reentry check: if `state is ScrapeUiState.Error`, automatically trigger `ScrapeUiIntent.Refresh` so switching tabs never leaves Scrape permanently stuck in an error state.
- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeHistoryViewModel.kt`
  - Add `val isRefreshing: Boolean = false` to `ScrapeHistoryUiState.Content`, introduce `internal sealed interface ScrapeHistoryUiIntent` (`data object Refresh`, `data class Archive(val sessionId: String)`), and expose a single entry point `fun onIntent(intent: ScrapeHistoryUiIntent)` (handling both non-destructive `Refresh` and `Archive` internally, keeping `refresh()` and `archive()` private).
- **[MODIFY]** `frontend/features/scrape/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/scrape/ui/ScrapeHistoryScreen.kt`
  - Wrap the `LazyColumn` and empty-sessions placeholder in `PullToRefreshBox` wired to `viewModel.onIntent(ScrapeHistoryUiIntent.Refresh)`, with `verticalScroll(rememberScrollState())` on the empty state.
  - Wire `onAnimationFinished` to `viewModel.onIntent(ScrapeHistoryUiIntent.Archive(session.sessionId))`.
  - Replace bare `Text(current.message)` in `ScrapeHistoryUiState.Error` with `ErrorBannerWidget(message = current.message, onRetry = { viewModel.onIntent(ScrapeHistoryUiIntent.Refresh) })`.

### 3.3 Job Application Events & Artifacts (`frontend/features/job-application-details/ui`)

- **[MODIFY]** `frontend/features/job-application-details/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/JobApplicationDetailUiState.kt`
  - Add `public val isRefreshing: Boolean = false` (with `@property isRefreshing` KDoc) to `JobApplicationDetailUiState.Content`.
- **[MODIFY]** `frontend/features/job-application-details/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/JobApplicationDetailUiIntent.kt`
  - Add `public data object Refresh : JobApplicationDetailUiIntent` (with KDoc).
- **[MODIFY]** `frontend/features/job-application-details/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/JobApplicationDetailViewModel.kt`
  - Track `currentApplicationId` on `Load` and handle `Refresh` non-destructively (set `isRefreshing = true` on existing `Content`, reload application, companies with `forceRefresh = true`, events, and artifacts, then set `isRefreshing = false`).
- **[MODIFY]** `frontend/features/job-application-details/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/JobApplicationEventsScreen.kt`
  - Wrap `JetLimeEventsTimeline` in `PullToRefreshBox` wired to `state.isRefreshing` and `JobApplicationDetailUiIntent.Refresh`.
- **[MODIFY]** `frontend/features/job-application-details/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/component/JetLimeEventsTimeline.kt`
  - Add `.verticalScroll(rememberScrollState())` to the `events.isEmpty()` branch.
- **[MODIFY]** `frontend/features/job-application-details/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/JobApplicationDetailsScreen.kt`
  - Wrap `JobApplicationDetailContent`'s scrollable body (`Box(modifier = Modifier.fillMaxSize().weight(1f))`, which hosts `ArtifactsList` in both Compact and Wide layouts) in `PullToRefreshBox` wired to `state.isRefreshing` and `JobApplicationDetailUiIntent.Refresh`.

### 3.4 Junie CLI Delegation Commands

1. `junie --trust-project --task "Update EmptyStateWidget.kt to add verticalScroll(rememberScrollState()) on its root Box so PullToRefreshBox works on empty states. Follow AGENTS.md (2-space indent, KDoc, theme tokens). Run :frontend:core:widgets:jvmTest."`
2. `junie --trust-project --task "In frontend/features/scrape: (1) Filter NetworkScrapeDataSourceImpl.getPortalOptions() to only include search portal skills (descriptor.id.endsWith(\"-search\")) so job-scraper cannot trigger 400 Bad Request, and update NetworkScrapeDataSourceImplTest; (2) Add pull-down-to-refresh (Material 3 PullToRefreshBox) to ScrapeScreen and ScrapeHistoryScreen with non-destructive isRefreshing state, preserving activeSessionId on refresh and supporting pull-to-refresh on empty states; (3) Follow the single-public-function onIntent ViewModel contract in ScrapeHistoryViewModel by introducing ScrapeHistoryUiIntent (Refresh, Archive) and routing all UI actions through onIntent(...); (4) Add errorMessage + DismissError to ScrapeUiState/ScrapeViewModel so Launch/action/refresh failures on Content show a dismissible ErrorBannerWidget instead of clobbering Content, replace bare Error Text with ErrorBannerWidget(onRetry) on both screens, and auto-refresh on ScrapeScreen re-entry if in Error state. Run :frontend:features:scrape:data:jvmTest :frontend:features:scrape:ui:jvmTest."`
3. `junie --trust-project --task "Add pull-down-to-refresh (Material 3 PullToRefreshBox) to JobApplicationEventsScreen and JobApplicationDetailsScreen (covering ArtifactsList). Add isRefreshing to JobApplicationDetailUiState.Content, Refresh intent to JobApplicationDetailUiIntent, non-destructive handleRefresh() in JobApplicationDetailViewModel (with forceRefresh = true for companies), and verticalScroll on JetLimeEventsTimeline empty state. Follow AGENTS.md KDoc rules. Add/update JobApplicationDetailViewModelTest and run :frontend:features:job-application-details:ui:jvmTest."`

---

## 4. Verification Plan & Testing Checklist

- [x] Unit tests pass: `./gradlew :frontend:core:widgets:jvmTest :frontend:features:scrape:data:jvmTest :frontend:features:scrape:ui:jvmTest :frontend:features:job-application-details:ui:jvmTest`
- [x] Detekt passes: `mise run detekt`
- [ ] Architecture & standards tests pass: `./gradlew :tests:architecture:test :tests:standards:test`
- [ ] Manual verification of pull-down-to-refresh (populated & empty states) across Scrape Results, Companies, Job Applications, Job Application Events, and Job Application Artifacts.

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-15/052855_pull-down-to-refresh-remotely-mutable-lists.md`
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
