# Implementation Plan: Cross-Platform Background Sync & Persisted Cache Eviction

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** `frontend`  
**Harness:** Antigravity  
**Model:** gemini-3.1-pro  
**Session:** `dba86dc5-4888-42ae-91ea-968e01e4f329`  
**Depends On:** [`212304_align-frontend-koin-best-practices.md`](./212304_align-frontend-koin-best-practices.md)  

---

## 1. Executive Summary & Goals

Commit `f3d9bebc` introduced `CacheFreshnessTracker` (TTL + write-triggered invalidation), explicit `OperationResult<T>` error handling, non-null Koin Compiler Plugin DI wiring, and canonical `location` maps across Firestore and the frontend. However, three structural gaps remain:

1. **Cold-start freshness amnesia:** `CacheFreshnessTracker` keeps timestamps in memory only. Every app cold start treats Room as stale even if it synced 30 seconds ago, and a backgrounded process never refreshes until the user manually opens a screen or pulls to refresh.
2. **No background cache refresh or live Room reactivity across KMP targets:** Incoming backend email syncs, CLI updates (`mise run tracker`), or push notifications do not proactively refresh the local Room/cache store in the background, and active screens do not reactively observe Room table updates.
3. **Redundant nested iOS template directory:** `frontend/apps/ios/iosApp/iosApp/` duplicates `iOSApp.swift`, `ContentView.swift`, `Info.plist`, `Assets.xcassets`, and `Preview Content` inside Xcode's `PBXFileSystemSynchronizedRootGroup` (`path = iosApp`), risking duplicate `@main struct iOSApp` symbol collisions.

This plan introduces a **unified, KMP-first background synchronization and cache-eviction architecture** that:

- Persists cache freshness timestamps via `SettingsStorage` so TTL decisions survive process death.
- Exposes user-configurable background sync preferences (`backgroundSyncEnabled`, `backgroundSyncIntervalMinutes`) in `AppSettings` and `SettingsScreen` (defaulting to `30m` on mobile and `15m` on desktop/web).
- Coordinates authenticated, deduplicated, explicit-result (`OperationResult<SyncReport>`) background syncs via a shared `BackgroundSyncCoordinator`.
- Uses **delta-gated company sync**: `ApplicationsBackgroundSyncTask` compares an applications snapshot fingerprint (IDs + statuses + `updatedAt`) before/after sync; only when a delta is detected (meaning `@backend` Eventarc may have recalculated company totals/metrics) does `CompaniesBackgroundSyncTask` refresh `companies`, avoiding wasteful Firestore reads when nothing changed.
- Wires `JobApplicationDao.observeAll()` (and a `MutableStateFlow` fallback on non-Room targets) into `JobApplicationsListViewModel` so background updates refresh the open list UI live without manual pull-to-refresh.
- Implements idiomatic target schedulers for **Android (`WorkManager` + `koin-androidx-workmanager`)**, **iOS (`BGTaskScheduler` / `BGAppRefreshTask`)**, **Desktop JVM (coroutine scheduler + window focus)**, and **Web (`jsMain` + `wasmJsMain` Page Visibility / online / interval listeners)**, plus Android FCM push-triggered immediate sync.
- Removes the duplicate nested `frontend/apps/ios/iosApp/iosApp/` folder so Xcode has a single canonical `iosApp/` directory.

---

## 2. Agentic Orchestration & Execution Split

This plan is designed for hybrid execution between **Antigravity (AGY)** and **Junie CLI (`junie`)**, with explicit handoff boundaries and session ID tracking so execution can also cleanly hand off if Gemini quota runs low.

| Stage | Scope | Primary Owner | Handoff / Verification Boundary | Execution Session ID |
| :--- | :--- | :--- | :--- | :--- |
| **Stage 1** | Persisted `CacheFreshnessTracker`, `AppSettings` sync prefs, `BackgroundSyncContracts`, `BackgroundSyncCoordinator` + core unit tests | **Antigravity** | Core contracts compile & `:core:data:jvmTest` passes | `dba86dc5-4888-42ae-91ea-968e01e4f329` |
| **Stage 2** | Reactive Room `observeJobApplications()` in `job-applications-list`, `ApplicationsBackgroundSyncTask` (with delta fingerprint), delta-gated `CompaniesBackgroundSyncTask` + `CompaniesListRepositoryImpl` freshness + feature unit tests | **Junie CLI** (orchestrated by AGY) | Feature unit tests pass (`job-applications-list`, `companies-list`) + `mise run detekt frontend` | `junie://sessions/session-261208-234611-yi23` |
| **Stage 3** | Settings UI (`SettingsUiIntent`, `SettingsUiModel`, `SettingsViewModel`, `SettingsScreen` toggle + interval selector) + Settings unit tests | **Junie CLI** (orchestrated by AGY) | `:features:settings:ui:jvmTest` passes + Detekt clean (no literal Compose dimensions) | `junie://sessions/session-261208-235653-a2tp` |
| **Stage 4** | Android `WorkManager` + `koin-androidx-workmanager` (`libs.versions.toml`, `AndroidManifest.xml`, `SyncJobApplicationsWorker`, `AndroidBackgroundSyncScheduler`, `JobTrackerApplication`, `JobTrackerFirebaseMessagingService`), iOS `BGTaskScheduler` + remove nested `iosApp/iosApp/`, Desktop & Web schedulers, `AppDI` + `App.kt` auth/settings wiring | **Antigravity** | All 4 targets compile (`android`, `desktop`, `web js/wasmJs`, `iosSimulatorArm64`), `:apps:core:jvmTest` + `:apps:android:testDebugUnitTest` + `mise run detekt frontend` pass | `dba86dc5-4888-42ae-91ea-968e01e4f329` |

> [!NOTE]
> Whenever Antigravity invokes `junie` CLI (via `TERM=xterm-256color junie --trust-project --skip-update-check --disable-plan-mode ...`), the returned `junie://sessions/<session-id>` will be recorded verbatim in the **Execution Session ID** column above before proceeding to the next stage.

---

## 3. Architecture & Design Principles

```mermaid
flowchart TD
    Auth["AuthRepository.authState"] -->|"Authenticated & enabled -> schedule\nUnauthenticated or disabled -> cancel + invalidate"| Lifecycle["App.kt Sync Lifecycle Effect"]
    Settings["AppSettings\n(backgroundSyncEnabled,\nbackgroundSyncIntervalMinutes)"] --> Lifecycle
    Lifecycle --> Scheduler["BackgroundSyncScheduler\n(interface in core:data)"]

    subgraph PlatformTargets["Platform Schedulers"]
        Android["Android: WorkManager\nPeriodicWork + OneTimeWork\n(koin-androidx-workmanager)"]
        IOS["iOS: BGTaskScheduler\nBGAppRefreshTask + Swift bridge"]
        Desktop["Desktop JVM: CoroutineScope\nPeriodic loop + WindowFocusListener"]
        Web["Web JS/WasmJS:\nvisibilitychange + online + setInterval"]
    end

    FCM["Android FCM / Future iOS APNs"] -->|"triggerImmediateSync(PUSH_NOTIFICATION)"| Scheduler
    Scheduler --> PlatformTargets
    PlatformTargets --> Coord["BackgroundSyncCoordinator\n(Mutex + Auth check + SyncStatus StateFlow)"]

    Coord -->|"Step 1: always check TTL / force"| AppsTask["ApplicationsBackgroundSyncTask\n-> JobApplicationsListRepository"]
    AppsTask -->|"deltaDetected == true?"| CompTask["CompaniesBackgroundSyncTask\n-> CompaniesListRepository\n(picks up backend metrics/totals)"]

    AppsTask --> Room["Room 3 (JobApplicationDao)"]
    AppsTask --> Fresh["CacheFreshnessTracker\n(persisted in SettingsStorage)"]
    CompTask --> Fresh

    Room -->|"observeAll() Flow"| ListVM["JobApplicationsListViewModel\n(live UI refresh)"]
```

### Core Design Invariants

- **Zero circular dependencies:** `core:data` defines `BackgroundSyncTask`, `BackgroundSyncScheduler`, `SyncSchedulePolicy`, `SyncTrigger`, `SyncStatus`, `SyncTaskResult`, and `SyncReport`. Feature modules implement `BackgroundSyncTask` without `core:data` depending on features. `apps:core` assembles `BackgroundSyncCoordinator` using Koin's `getAll<BackgroundSyncTask>()`.
- **Delta-gated companies sync:** `BackgroundSyncTask` supports `val runOnlyOnDelta: Boolean` (default `false`; `true` for `CompaniesBackgroundSyncTask`). `ApplicationsBackgroundSyncTask` reports `SyncTaskResult(itemCount, hasDelta)` by comparing `(id, status, updatedAt)` tuples against the previous local snapshot. Companies only sync when applications changed (or on manual refresh / TTL expiry when viewing Companies), avoiding unnecessary Firestore reads when backend company metrics haven't changed.
- **Explicit state objects, zero `try`/`catch` in callers:** Every sync task and `BackgroundSyncCoordinator.sync(...)` returns `OperationResult<SyncReport>`. Unauthenticated or disabled skips are explicit fields on `SyncReport`.
- **Koin Compiler Plugin compliance (Kotlin `2.5.0`, Koin `4.2.2`, Compiler Plugin `1.3.0-Beta1`):**
  - Zero nullable or `= null` DI service parameters.
  - Android `SyncJobApplicationsWorker` registered with `worker<SyncJobApplicationsWorker>()` and `workManagerFactory()` in `JobTrackerApplication`, with default `androidx.work.WorkManagerInitializer` removed in `AndroidManifest.xml`.
- **Coding standards (`AGENTS.md`):** Full KDoc on every `public` declaration (`expect`/`actual` included), 2-space indentation, zero literal Compose dimensions (use `MaterialTheme.spacing.*`), Detekt clean across `frontend`.

---

## 4. Proposed Changes & Implementation Steps

### Stage 1 — Persisted Freshness, Settings Model & Shared Sync Contracts (`frontend/core/data`)

#### [MODIFY] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/settings/AppSettings.kt`

- Add background sync preferences with KDoc and safe backwards-compatible defaults:
  - `public val backgroundSyncEnabled: Boolean = true`
  - `public val backgroundSyncIntervalMinutes: Int = DEFAULT_SYNC_INTERVAL_MINUTES` (platform default helper: `30` on Android/iOS, `15` on Desktop/Web; allowed choices in Settings: `15`, `30`, `60`, `120` minutes).

#### [MODIFY] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/cache/CacheFreshnessTracker.kt`

- Inject non-null `SettingsStorage` so timestamps persist under `"cache_freshness:<key>"` (epoch millis) with key registry `"cache_freshness:__keys"`.
- Cold-start reads hydrate from `SettingsStorage` so freshly-synced Room data is immediately recognized as fresh across restarts, and expired data triggers automatic revalidation.
- `invalidate(key)`, `invalidatePrefix(prefix)`, and `invalidateAll()` evict both in-memory and persisted timestamps.

#### [NEW] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/sync/BackgroundSyncContracts.kt`

- Public KDoc-documented types:
  - `enum class SyncTrigger { PERIODIC, PUSH_NOTIFICATION, APP_FOREGROUND, MANUAL }`
  - `data class SyncSchedulePolicy(val interval: Duration = 30.minutes, val requireUnmeteredNetwork: Boolean = false, val requireBatteryNotLow: Boolean = true)`
  - `data class SyncTaskResult(val itemCount: Int, val hasDelta: Boolean)`
  - `data class SyncTaskOutcome(val taskName: String, val itemCount: Int, val hasDelta: Boolean, val skipped: Boolean, val succeeded: Boolean, val errorMessage: String? = null)`
  - `data class SyncReport(val trigger: SyncTrigger, val completedAt: Instant, val skippedUnauthenticated: Boolean = false, val skippedDisabled: Boolean = false, val outcomes: List<SyncTaskOutcome> = emptyList())`
  - `sealed interface SyncStatus` (`Idle`, `Syncing(trigger)`, `Succeeded(report)`, `Failed(message, lastReport)`)
  - `interface BackgroundSyncTask` (`val name: String`, `val cacheKey: String`, `val minInterval: Duration`, `val runOnlyOnDelta: Boolean`, `suspend fun sync(forceRefresh: Boolean): OperationResult<SyncTaskResult>`)
  - `interface BackgroundSyncScheduler` (`fun schedulePeriodicSync(policy: SyncSchedulePolicy)`, `fun triggerImmediateSync(trigger: SyncTrigger)`, `fun cancelAll()`)

#### [NEW] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/sync/BackgroundSyncCoordinator.kt`

- Constructor params (all non-null): `authTokenProvider: AuthTokenProvider`, `appSettingsRepository: AppSettingsRepository`, `cacheFreshness: CacheFreshnessTracker`, `tasks: List<BackgroundSyncTask>`, `clock: Clock`.
- `Mutex`-guarded `sync(trigger: SyncTrigger, forceRefresh: Boolean = ...)`:
  1. Checks `appSettingsRepository.settings.value.backgroundSyncEnabled` (unless `trigger == SyncTrigger.MANUAL`).
  2. Checks `authTokenProvider.getIdToken()` is non-blank.
  3. Runs non-delta tasks first (`!task.runOnlyOnDelta`), tracking `anyDeltaDetected`.
  4. Runs delta-gated tasks (`task.runOnlyOnDelta`) **only** when `anyDeltaDetected || trigger == SyncTrigger.MANUAL`; otherwise records them as `skipped = true`.
  5. Emits `SyncStatus` updates via `StateFlow<SyncStatus>` and returns `OperationResult<SyncReport>`.

#### [MODIFY] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/di/CoreDataModule.kt`

- Update `CacheFreshnessTracker` binding: `single { CacheFreshnessTracker(get()) }`.

---

### Stage 2 — Reactive Room Observation & Feature Sync Tasks (`job-applications-list` & `companies-list`)

#### [MODIFY] `frontend/features/job-applications-list/data/.../LocalJobApplicationsListDataSource.kt` & `LocalJobApplicationsListDataSourceImpl.kt`

- Add `fun observeJobApplications(): Flow<List<JobApplication>>`:
  - Room-backed targets: maps `databaseHolder.dao.observeAll()` via `JobApplicationMapper.toDomainList`.
  - Non-Room targets (Web): exposes `MutableStateFlow<List<JobApplication>>` updated on `saveJobApplications` / `clearAndSaveJobApplications`.

#### [MODIFY] `frontend/features/job-applications-list/domain/...` & `ui/.../JobApplicationsListViewModel.kt`

- Add `ObserveJobApplicationsUseCase` (delegating to `JobApplicationsListRepository.observeApplications()`) bound in `JobApplicationsListDomainModule`.
- In `JobApplicationsListViewModel.init`, collect `observeApplications()` so whenever a background sync writes updated rows into Room/local cache, `rawApplications` updates and re-runs `applyFilterAndSort()` automatically — refreshing the visible list live without losing the user's active filter/sort selection.

#### [NEW] `frontend/features/job-applications-list/data/.../sync/ApplicationsBackgroundSyncTask.kt`

- Implements `BackgroundSyncTask` (`runOnlyOnDelta = false`, `minInterval = CacheFreshnessTracker.DEFAULT_APPLICATIONS_TTL`):
  - Snapshots `(id, status, updatedAt)` from local cache before calling `repository(forceRefresh = true)`.
  - Compares snapshots after sync to emit `OperationResult.Success(SyncTaskResult(itemCount = fresh.size, hasDelta = changed))`.
- Registered in `JobApplicationsListDataModule`: `single<ApplicationsBackgroundSyncTask>() bind BackgroundSyncTask::class`.

#### [MODIFY] `frontend/features/companies-list/data/.../CompaniesListRepositoryImpl.kt` & `CompaniesListDataModule.kt`

- Inject `CacheFreshnessTracker` into `CompaniesListRepositoryImpl` (`KEY_COMPANIES_LIST`, `DEFAULT_COMPANIES_TTL = 30.minutes`).
- Add `CompaniesBackgroundSyncTask` (`runOnlyOnDelta = true`, `minInterval = CacheFreshnessTracker.DEFAULT_COMPANIES_TTL`) bound via `single<CompaniesBackgroundSyncTask>() bind BackgroundSyncTask::class`.

---

### Stage 3 — Settings UI Controls (`frontend/features/settings/ui`)

#### [MODIFY] `frontend/features/settings/ui/.../SettingsUiState.kt`, `SettingsUiIntent.kt`, `SettingsViewModel.kt`, `SettingsScreen.kt`

- Add `backgroundSyncEnabled: Boolean` and `backgroundSyncIntervalMinutes: Int` to `SettingsUiModel`.
- Add `SettingsUiIntent.ToggleBackgroundSync(enabled: Boolean)` and `SettingsUiIntent.ChangeBackgroundSyncInterval(intervalMinutes: Int)`.
- Update `SettingsViewModel.onIntent` to persist both via `updateSettingsUseCase`.
- Render a Material 3 **Background Sync** card in `SettingsScreen` (strictly using `MaterialTheme.spacing.*` and Compose string resources — zero literal dimensions or hardcoded strings):
  - Enable/Disable switch (`backgroundSyncEnabled`).
  - Segmented / chip interval selector (`15m`, `30m`, `1h`, `2h`) enabled when background sync is on.

---

### Stage 4 — Platform Schedulers, iOS Cleanup & App Lifecycle Wiring

#### [MODIFY] `gradle/libs.versions.toml` & `frontend/apps/android/build.gradle.kts`

- Add `androidx-work = "2.12.0"` (`androidx-work-runtime-ktx`, `androidx-work-testing`) and `koin-androidx-workmanager` (`version.ref = "koin"` = `4.2.2`).

#### [MODIFY] `frontend/apps/android/src/main/AndroidManifest.xml`

- Disable default `androidx.work.WorkManagerInitializer` under `InitializationProvider` (`tools:node="remove"`) so Koin's `workManagerFactory()` is the sole WorkManager initializer.

#### [NEW] `frontend/apps/android/.../sync/SyncJobApplicationsWorker.kt`, `AndroidBackgroundSyncScheduler.kt`, `di/AndroidSyncModule.kt`

- `SyncJobApplicationsWorker(appContext, params, coordinator)` registered via Koin Compiler Plugin DSL `worker<SyncJobApplicationsWorker>()`.
- `AndroidBackgroundSyncScheduler` uses `WorkManager.getInstance(context)`:
  - Periodic work (`UNIQUE_PERIODIC_WORK`) with `ExistingPeriodicWorkPolicy.UPDATE`, `NetworkType.CONNECTED`, `requiresBatteryNotLow = true`, exponential backoff.
  - Immediate one-time work (`UNIQUE_IMMEDIATE_WORK`) with `ExistingWorkPolicy.REPLACE` and `OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST`.
- Wire `workManagerFactory()` and `modules(androidSyncModule)` in `JobTrackerApplication.onCreate()`.
- Wire `backgroundSyncScheduler.triggerImmediateSync(SyncTrigger.PUSH_NOTIFICATION)` inside `JobTrackerFirebaseMessagingService.onMessageReceived()`.

#### [DELETE] `frontend/apps/ios/iosApp/iosApp/` (duplicate nested template directory)

- Remove the accidental nested duplicate folder (`Assets.xcassets`, `ContentView.swift`, `Info.plist`, `Preview Content`, `iOSApp.swift`) so `frontend/apps/ios/iosApp/` is the single canonical Xcode synchronized root group referenced by `project.pbxproj`.

#### [MODIFY] `frontend/apps/ios/iosApp/Info.plist`, `frontend/apps/ios/iosApp/iOSApp.swift` & [NEW] `frontend/apps/core/src/iosMain/.../sync/IosBackgroundSyncScheduler.kt`

- Add `fetch` to `UIBackgroundModes` and `BGTaskSchedulerPermittedIdentifiers` (`dev.fnc314.aijobtracker.refresh`) in `frontend/apps/ios/iosApp/Info.plist`.
- Export `IosBackgroundSyncScheduler` + `performIosBackgroundRefresh(onComplete: (Boolean) -> Unit)` (callable from both `BGAppRefreshTask` and future APNs silent-push delegates) in `iosMain`.
- Register `BGTaskScheduler.shared.register(...)` in `iOSApp.swift` `init()` and schedule/revalidate on `@Environment(\.scenePhase)` transitions.

#### [NEW] `frontend/apps/core/src/jvmMain/.../sync/DesktopBackgroundSyncScheduler.kt` & [MODIFY] `frontend/apps/desktop/.../Main.kt`

- Periodic coroutine scheduler on `SupervisorJob() + Dispatchers.IO`, canceled cleanly on window exit, plus window-focus foreground sync trigger.

#### [NEW] `frontend/apps/core/src/jsMain/.../sync/WebBackgroundSyncScheduler.kt` & `wasmJsMain/.../WebBackgroundSyncScheduler.kt`

- `visibilitychange`, `online`, and visibility-gated `setInterval` listeners with clean teardown in `cancelAll()`.

#### [MODIFY] `frontend/apps/core/src/commonMain/.../di/AppDI.kt` & `App.kt`

- Bind `Clock` (`Clock.System`), `BackgroundSyncCoordinator` (`single { BackgroundSyncCoordinator(get(), get(), get(), getAll(), get()) }`), and `platformSyncModule()` (`expect`/`actual` providing `BackgroundSyncScheduler` per target; Android provides `AndroidBackgroundSyncScheduler` via `androidSyncModule`).
- In `App.kt`, add `LaunchedEffect(isAuthenticated, settings.backgroundSyncEnabled, settings.backgroundSyncIntervalMinutes)` (skipped in `isInspectionMode`):
  - When authenticated & enabled: calls `backgroundSyncScheduler.schedulePeriodicSync(SyncSchedulePolicy(interval = settings.backgroundSyncIntervalMinutes.minutes))`.
  - When unauthenticated or disabled: calls `backgroundSyncScheduler.cancelAll()`, and on sign-out also calls `cacheFreshness.invalidateAll()`.

---

## 5. Verification Plan & Testing Checklist

### Automated Tests

1. **Shared core tests (`frontend/core/data`):**
   - `CacheFreshnessTrackerTest`: TTL expiration, invalidation, and cold-start persistence across two instances sharing `SettingsStorage`.
   - `BackgroundSyncCoordinatorTest`: unauthenticated skip, disabled skip, mutex coalescing, delta-gated company sync (skipped when applications unchanged, executed when delta detected or manual), explicit `OperationResult` reporting, and `SyncStatus` StateFlow transitions.
2. **Feature & Settings tests:**
   - `JobApplicationsListRepositoryTest` & `JobApplicationsListViewModelTest`: reactive Room/local `Flow` emission updates open ViewModel content automatically when cache rows change in background.
   - `CompaniesListRepositoryTest`: TTL freshness and delta-gated `CompaniesBackgroundSyncTask`.
   - `SettingsViewModelTest`: toggling `backgroundSyncEnabled` and changing `backgroundSyncIntervalMinutes`.
3. **DI & multi-target compilation (`frontend`):**

   ```bash
   mise --cd frontend exec -- gradle \
     :core:data:jvmTest \
     :apps:core:jvmTest \
     :features:job-applications-list:data:jvmTest \
     :features:job-applications-list:ui:jvmTest \
     :features:companies-list:data:jvmTest \
     :features:settings:ui:jvmTest \
     :apps:android:compileDebugKotlin \
     :apps:android:testDebugUnitTest \
     :apps:desktop:compileKotlin \
     :apps:web:compileKotlinJs \
     :apps:web:compileKotlinWasmJs \
     :apps:core:compileKotlinIosSimulatorArm64 \
     --max-workers=2 --console=plain
   ```

4. **Static analysis & hygiene:**

   ```bash
   mise run detekt frontend
   git diff --check
   ```

### Manual Verification

- **Android:** Inspect `adb shell dumpsys jobscheduler | grep aijobtracker` after sign-in; force-run via `adb shell cmd jobscheduler run -f dev.fnc314.aijobtracker <jobId>` or Android Studio **Background Task Inspector** after updating a status via `mise run tracker:status`, and confirm the open Applications list refreshes live. Toggle background sync off in Settings and verify the WorkManager job is cancelled.
- **iOS (Xcode Simulator):** Confirm `frontend/apps/ios/iosApp.xcodeproj` builds cleanly with zero duplicate `@main` symbol errors after removing nested `iosApp/iosApp/`, then simulate refresh via `e -l objc -- (void)[[BGTaskScheduler sharedScheduler] _simulateLaunchForTaskWithIdentifier:@"dev.fnc314.aijobtracker.refresh"]`.
- **Desktop / Web:** Update an application status via CLI, switch back to the Desktop window or Web tab after TTL expiry, and confirm the list updates automatically without clicking Refresh.

---

## 6. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-08/232723_cross-platform-background-sync.md` (kebab-case title)
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized (`Completed`)
- [x] Implement Stages 1–4 (recording Junie CLI session IDs in Section 2) and pass all automated tests + Detekt + multi-target builds
- [x] Update plan status to `Completed` and synchronize `frontend/.agents/plans/README.md`
- [x] Create walkthrough artifact summarizing implementation and verification
- [x] Commit and push cleanly to `origin main`
