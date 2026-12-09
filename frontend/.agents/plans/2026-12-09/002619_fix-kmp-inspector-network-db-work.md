# Implementation Plan: Fix KMP Inspector Database, Network & WorkManager Capture

**Status:** Completed  
**Date:** 2026-12-09  
**Target:** `frontend`  
**Harness:** Antigravity  
**Model:** gemini-3.1-pro  
**Session:** `dba86dc5-4888-42ae-91ea-968e01e4f329`  
**Depends On:** [`232723_cross-platform-background-sync.md`](../2026-12-08/232723_cross-platform-background-sync.md)  

---

## 1. Executive Summary & Goals

Inspection of the `kmp-inspector` `1.0.4` library sources alongside our frontend wiring revealed four concrete reasons why KMP Inspector's **Database**, **Network**, and **Background Work** panels appear empty on Android/iOS:

1. **Database panel permanently empty after toggling Inspector ON:** `RoomInspector.attach(database, fileName)` returns immediately if `Inspector.enabled == false`. Because `AppSettings.enableKmpInspector` defaults to `false`, `App.kt` sets `Inspector.enabled = false` before `DatabaseHolder(createLocalDatabase())` is lazily resolved by Koin — so `attachInspector()` silently bails out and is never invoked again when the user enables the toggle in Settings.
2. **Firestore traffic invisible to `kmp-inspector-ktor`:** Applications, details, companies, events, and artifacts flow through native Firebase Firestore (`RemoteDataSource.android.kt`, gRPC), bypassing Ktor `HttpClient`. Only Cloud Run REST calls pass through `KmpInspectorPlugin`.
3. **Coil image loads bypass `KmpInspectorPlugin`:** `CreateImageLoader.*.kt` calls zero-arg `KtorNetworkFetcherFactory()`, spawning a private un-instrumented `HttpClient` instead of an inspector-enabled client.
4. **Android Background Work (`WorkManagerCollector`) startup order race:** `JobTrackerApplication.onCreate()` calls `KmpInspector.install(this)` *before* `initApp { workManagerFactory() }`. Since default `WorkManagerInitializer` is removed in `AndroidManifest.xml`, `WorkManagerCollector.start()` catches an `IllegalStateException` and silently aborts.

This plan fixes all four gaps cleanly while ensuring:

- **Structured Firestore telemetry** appears in KMP Inspector's **Network** panel (`method`, `firestore://<project>/<path>`, status code, duration, protocol `"firestore-grpc"`, JSON summary/payload, and error diagnostics) whenever `Inspector.enabled` is true.
- **Coil image traffic** uses a dedicated public instrumented Ktor `HttpClient` (with `KmpInspectorPlugin` installed, and **without** `BearerAuthPlugin` so Firebase ID tokens are never sent to third-party company logo hosts).
- **Sensitive headers** (`Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie`) are redacted from Inspector exports via `Inspector.redactHeaders(...)`.
- **All logging** in touched files routes through `AppLogger` with clean, consistent tags (deferring a repo-wide holistic tagging convention to a dedicated follow-up plan).

---

## 2. Design Decisions (Confirmed)

- **Firestore structured Network panel format:** Confirmed (`firestore://dev-fnc314-ai-job-tracker/<collection>/<doc?>`, matching Firebase Console paths like `/applications/<id>/artifacts/<artifactId>`, protocol `"firestore-grpc"`, HTTP-style status mapping `200`/`404`/`403`/`401`/`500`/`null`, and bounded JSON summaries/payloads).
- **Header redaction:** Confirmed (`Inspector.redactHeaders(setOf("Authorization", "X-Api-Key", "Cookie", "Set-Cookie"))`).
- **Database attachment ownership & toggle-off semantics:** Owned cleanly by `DatabaseHolder.syncInspectorAttachment(enabled)`. Note that `kmp-inspector-room3` `1.0.4` exposes no `RoomInspector.detach()` API; when `Inspector.enabled` is toggled `false`, `Inspector.setDatabase(...)` short-circuits immediately (`if (!enabled) return`) so no table reads are published, while keeping `inspectorAttached` inside `DatabaseHolder` ensures `RoomInspector.attach(...)` is invoked at most once (preventing duplicate `Inspector.onOpen` listeners on repeated toggles).

---

## 3. Agentic Orchestration & Execution Split

Most implementation work is delegated to **Junie CLI (`junie`)**, with exact `junie://sessions/<id>` tracking captured in this table during execution.

| Stage | Scope | Primary Owner | Handoff / Verification Boundary | Execution Session ID |
| :--- | :--- | :--- | :--- | :--- |
| **Stage 1** | Move idempotent Room 3 inspector attachment into `DatabaseHolder.syncInspectorAttachment(enabled)` (`attachInspector(database): Boolean`), wire `App.kt` toggle effect to call `databaseHolder.syncInspectorAttachment(settings.enableKmpInspector)`; fix `JobTrackerApplication.kt` `KmpInspector.install()` ordering after `workManagerFactory()`; call `Inspector.redactHeaders(...)` + clean `AppLogger` tags | **Junie CLI** (orchestrated by AGY) | `:apps:core:jvmTest`, `:apps:android:compileDebugKotlin`, `mise run detekt frontend` | `junie://sessions/session-261209-003431-1jsu` |
| **Stage 2** | Dedicated public instrumented Ktor `HttpClient` (`createPublicHttpClient()` in `core:network`, no `BearerAuthPlugin`) wired into Coil `KtorNetworkFetcherFactory(httpClient = ...)` across all `CreateImageLoader.*.kt` targets + clean `AppLogger` tags in `DefaultImageLoadEventListener` | **Junie CLI** (orchestrated by AGY) | `:core:network:jvmTest`, `:core:widgets:jvmTest`, `:apps:core:jvmTest`, `mise run detekt frontend` | `junie://sessions/session-261209-004028-w779` |
| **Stage 3** | Structured Firestore telemetry recorder (`RemoteOperationRecorder` in `core:data` with `expect`/`actual` platform bridge emitting `Inspector.recordRequest(NetworkRequest(...))` on Android/iOS + `AppLogger` across all targets) wired into `RemoteDataSource.android.kt` + unit tests for status mapping & JSON summary truncation | **Junie CLI** (orchestrated by AGY) | `:core:data:jvmTest` (new telemetry tests), `:apps:android:compileDebugKotlin`, `mise run detekt frontend` | `junie://sessions/session-261209-004434-55jb` |
| **Stage 4** | Multi-target verification (`android`, `desktop`, `web js/wasmJs`, `iosSimulatorArm64`), Detekt & `git diff --check`, walkthrough artifact, plan bookkeeping, commit & push | **Antigravity** | Full multi-target build green + 0 Detekt violations | `dba86dc5-4888-42ae-91ea-968e01e4f329` |

---

## 4. Architecture & Data Flow

```mermaid
flowchart LR
    subgraph Startup["Android Startup (JobTrackerApplication)"]
        InitKoin["1. initApp { androidContext(); workManagerFactory() }"] --> InstallInsp["2. KmpInspector.install(this)\n+ Inspector.redactHeaders(...)"]
        InstallInsp --> WM["WorkManagerCollector\n(sees initialized WorkManager)"]
    end

    subgraph Runtime["Runtime Capture (when Inspector.enabled == true)"]
        Toggle["App.kt LaunchedEffect(enableKmpInspector)"] -->|"syncInspectorAttachment(enabled)"| Reattach["DatabaseHolder\n(idempotent one-time attach)"]
        Reattach --> RoomPanel["KMP Inspector:\nDatabase Panel (Room 3)"]

        BackendHttp["Backend REST\n(createJsonHttpClient)"] --> KtorPlugin["KmpInspectorPlugin"]
        CoilHttp["Coil ImageLoader\n(createPublicHttpClient — no BearerAuth)"] --> KtorPlugin
        KtorPlugin --> NetPanel["KMP Inspector:\nNetwork Panel"]

        Firestore["RemoteDataSource.android.kt\n(Firestore gRPC)"] --> Recorder["RemoteOperationRecorder\n(structured NetworkRequest + AppLogger)"]
        Recorder --> NetPanel
        Recorder --> LogPanel["KMP Inspector:\nLogs Panel (via AppLogger)"]
    end
```

---

## 5. Proposed Changes & Implementation Steps

### Stage 1 — `DatabaseHolder`-Owned Room 3 Attachment, `WorkManagerCollector` Startup Order & Header Redaction

#### [MODIFY] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/database/DatabaseBuilder.kt` & platform `DatabaseBuilder.*.kt`

- Change `public expect fun attachInspector(database: AppDatabase): Boolean`:
  - **`androidMain` & `iosMain`:** Return `false` if `!Inspector.enabled` (logging cleanly via `AppLogger.d("DatabaseInspector")`), otherwise call `RoomInspector.attach(database, fileName = "job_tracker.db")`, log attach via `AppLogger.d("DatabaseInspector")`, and return `true`.
  - **`jvmMain`, `jsMain`, `wasmJsMain`:** No-op returning `false`.
- In `createLocalDatabase()`: remove the premature one-shot `?.also { attachInspector(it) }` call (delegating lifecycle-aware attachment to `DatabaseHolder`) and log any database initialization error via `AppLogger.e("DatabaseBuilder", error) { ... }` instead of silently swallowing it.

#### [MODIFY] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/database/DatabaseHolder.kt`

- Own attachment state inside `DatabaseHolder`:

  ```kotlin
  public class DatabaseHolder(public val database: AppDatabase?) {
    private var inspectorAttached: Boolean = false

    public val dao: JobApplicationDao?
      get() = database?.jobApplicationDao()

    /**
     * Synchronizes Room 3 attachment with the KMP Inspector enabled state.
     *
     * Attaches the live database at most once when [enabled] is `true`, avoiding duplicate
     * `Inspector.onOpen` listeners. `kmp-inspector-room3` does not expose a detach API; when
     * [enabled] is `false`, `Inspector.enabled` guards prevent further snapshots from publishing.
     *
     * @param enabled Current KMP Inspector enabled state.
     */
    public fun syncInspectorAttachment(enabled: Boolean) {
      val db = database ?: return
      if (!enabled || inspectorAttached) return
      if (attachInspector(db)) {
        inspectorAttached = true
      }
    }
  }
  ```

#### [MODIFY] `frontend/apps/core/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/app/core/App.kt`

- Inject `DatabaseHolder` via `koinInject<DatabaseHolder>()`.
- Inside `LaunchedEffect(settings.enableKmpInspector)`:

  ```kotlin
  LaunchedEffect(settings.enableKmpInspector) {
    setInspectorEnabled(settings.enableKmpInspector)
    databaseHolder.syncInspectorAttachment(settings.enableKmpInspector)
  }
  ```

#### [MODIFY] `frontend/apps/android/src/main/kotlin/dev/fnc314/aijobtracker/frontend/app/android/JobTrackerApplication.kt`

- Move `KmpInspector.install(this)` **after** `initApp { androidContext(this@JobTrackerApplication); workManagerFactory() }` so `WorkManagerCollector.start(this)` attaches to the initialized Koin WorkManager instance instead of failing silently.
- Call `Inspector.redactHeaders(setOf("Authorization", "X-Api-Key", "Cookie", "Set-Cookie"))` immediately after `KmpInspector.install(this)`.

---

### Stage 2 — Instrumented Public `HttpClient` for Coil ImageLoader

#### [MODIFY] `frontend/core/network/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/network/NetworkClient.kt`

- Add `public fun createPublicHttpClient(): HttpClient`:
  - Wraps `createPlatformHttpClient().config { installInspector() }`.
  - Intentionally omits `BearerAuthPlugin` and `RemoteNetworkConfig.apiKey` so third-party image CDN requests (company logos) never receive Firebase bearer tokens or internal API keys.

#### [MODIFY] `frontend/core/widgets/build.gradle.kts` & `frontend/core/widgets/src/commonMain/.../di/CoreWidgetsModule.kt` + `CreateImageLoader.*.kt`

- Add `implementation(projects.core.network)` to `frontend/core/widgets/build.gradle.kts`.
- Pass `KtorNetworkFetcherFactory(httpClient = { createPublicHttpClient() })` in `CreateImageLoader.android.kt`, `CreateImageLoader.ios.kt`, `CreateImageLoader.jvm.kt`, `CreateImageLoader.js.kt`, and `CreateImageLoader.wasmJs.kt`.
- Ensure `DefaultImageLoadEventListener` logs errors cleanly via `AppLogger.e("ImageLoader") { ... }` with an explicit tag.

---

### Stage 3 — Structured Firestore Recordings in KMP Inspector Network Panel

#### [NEW] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/source/RemoteOperationTelemetry.kt`

- Platform-agnostic structured telemetry model & formatter (100% unit-testable in `commonTest`):
  - `internal enum class RemoteOperationKind(val httpMethod: String)` (`GET_COLLECTION` → `"GET"`, `GET_DOCUMENT` → `"GET"`, `OBSERVE_COLLECTION` → `"GET"`, `SET_DOCUMENT` → `"PUT"`, `UPDATE_DOCUMENT` → `"PATCH"`).
  - `internal data class RemoteOperationRecord(...)`: `operation`, `path`, `source` (`"SERVER"` / `"CACHE_FALLBACK"` / `"SNAPSHOT"`), `durationMillis`, `statusCode`, `reasonPhrase`, `requestPayloadJson`, `responseSummaryJson`, `errorText`.
  - `internal object RemoteOperationFormatter`:
    - Maps Firestore/SDK exceptions to clean HTTP-style status codes (`PERMISSION_DENIED` → `403`, `UNAUTHENTICATED` → `401`, `NOT_FOUND` → `404`, `UNAVAILABLE` / offline → `null` transport error, fallback → `500`).
    - Serializes bounded JSON summaries (capped at `4096` chars) for written fields (`setDocument`/`updateDocument`), single-doc metadata, and collection counts (`{"collection":"applications","count":175,"source":"SERVER"}`).
- `internal expect fun recordRemoteOperationTelemetry(record: RemoteOperationRecord)` with full KDoc on public/expect/actual declarations:
  - **`androidMain` & `iosMain`:** When `Inspector.enabled`, calls `Inspector.recordRequest(NetworkRequest(...))` with `url = "firestore://dev-fnc314-ai-job-tracker/${record.path}"`, `protocol = "firestore-grpc"`, `contentType = "application/json"`, `requestHeaders = [X-Firestore-Operation, X-Firestore-Source]`; also logs a concise tagged entry via `AppLogger.d("RemoteDataSource")` (or `AppLogger.e("RemoteDataSource")` on failure).
  - **`jvmMain`, `jsMain`, `wasmJsMain`:** Logs cleanly via `AppLogger.d("RemoteDataSource")` / `AppLogger.e("RemoteDataSource")` (no Java-25 `kmp-inspector` dependency).

#### [MODIFY] `frontend/core/data/src/androidMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/source/RemoteDataSource.android.kt`

- Measure elapsed duration (`kotlin.time.TimeSource.Monotonic.markNow()`) and emit structured `RemoteOperationRecord` entries on `getCollection`, `getDocument`, `setDocument`, `updateDocument`, and `observeCollection` snapshot emissions/errors.
- Ensure every failure path logs cleanly through `AppLogger` tagged `"RemoteDataSource"`.

#### [NEW] `frontend/core/data/src/commonTest/kotlin/dev/fnc314/aijobtracker/frontend/core/data/source/RemoteOperationFormatterTest.kt`

- Unit tests verifying status code mapping (`PERMISSION_DENIED` → `403`, `UNAUTHENTICATED` → `401`, `NOT_FOUND` → `404`, `UNAVAILABLE` → `null`, generic error → `500`), JSON payload truncation, and collection summary formatting.

---

### Stage 4 — Multi-Target Verification, Walkthrough & Bookkeeping

## 6. Verification Plan & Testing Checklist

### Automated Tests

```bash
mise --cd frontend exec -- gradle \
  :core:data:jvmTest --tests "*RemoteOperationFormatterTest*" --tests "*CacheFreshnessTrackerTest*" --tests "*BackgroundSyncCoordinatorTest*" \
  :core:widgets:jvmTest \
  :apps:core:jvmTest \
  :apps:android:compileDebugKotlin \
  :apps:desktop:compileKotlin \
  :apps:web:compileKotlinJs \
  :apps:web:compileKotlinWasmJs \
  :apps:core:compileKotlinIosSimulatorArm64 \
  --max-workers=2 --console=plain
```

```bash
mise run detekt frontend
git diff --check
```

### Manual Verification (Android Device / Emulator)

1. Launch debug build with **Enable KMP Inspector** initially OFF, then open **Settings** and toggle **Enable KMP Inspector** ON without restarting.
2. Open KMP Inspector overlay:
   - **Database tab:** Confirm `job_tracker.db` appears with `job_applications`, `apply_sessions`, and `apply_messages` tables and live row counts; tap Refresh to confirm live re-read.
   - **Network tab:** Pull to refresh the Applications list and confirm structured `GET firestore://dev-fnc314-ai-job-tracker/applications` (`200`, `firestore-grpc`) AND Coil company logo `GET` requests appear. Tap an application and update status to confirm `PATCH firestore://.../applications/<id>` appears with request fields JSON.
   - **Background Work tab:** Confirm `SyncJobApplicationsWorker` periodic WorkManager job appears under `WorkManager`.
   - **Logs tab:** Confirm cleanly tagged `RemoteDataSource`, `DatabaseInspector`, and `ImageLoader` entries stream through `AppLogger`.

---

## 7. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-09/002619_fix-kmp-inspector-network-db-work.md` (kebab-case title)
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized (`Completed`)
- [x] Implement Stages 1–3 via Junie CLI (recording exact `junie://sessions/<id>` values in Section 3)
- [x] Complete Stage 4 multi-target verification, Detekt, and walkthrough artifact
- [x] Update plan status to `Completed` and synchronize `frontend/.agents/plans/README.md`
- [x] Commit and push cleanly to `origin main`
