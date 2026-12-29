# Implementation Plan: Firebase Remote Config Integration

**Status:** In Progress  
**Date:** 2026-12-29  
**Target:** `backend` and `frontend` (cross-subsystem)  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** `9c4b40db-5150-45a3-b80d-e55b0b646a05`  

---

## 1. Executive Summary & Goals

Introduce **Firebase Remote Config** as the centralized remote defaults layer across all UI targets built on `frontend/core/widgets` (**Android, iOS, Web [JS & WasmJS], Desktop**) and backend/non-UI surfaces (**Backend Cloud Run**, **CLI** partial support for `/scrape` weights; **Terminal** no UI remote config).

### Configurable Parameters

1. **`nav_back_stack_behavior`** (`String`: `"DEDUPLICATE"` | `"ADD"`) — default `NavBackStackBehavior`
2. **`theme_seed_color_hex`** (`String`: e.g. `"#2F5597"`) — default Material 3 theme seed color
3. **`app_icon_variant`** (`String`: `AppIconVariant` enum name, e.g. `"ORIGINAL"`) — default app icon variant
4. **`scrape_scoring_weights`** (`JSON`: serialized `ScoringWeights`) — default `/scrape` ranking weights

### Precedence Model (Remote Defaults + User Overrides)

- **UI Settings (`NavBackStackBehavior`, Theme Seed Color, App Icon):**
  1. Explicit local user choice in `AppSettings` (highest precedence)
  2. Firebase Remote Config value
  3. Hardcoded in-app fallback (`NavBackStackBehavior.DEDUPLICATE`, `"#2F5597"`, `AppIconVariant.ORIGINAL`)
- **`/scrape` Weights (`ScoringWeights`):**
  1. Explicit user override in Firestore `meta/scoring-weights` (highest precedence)
  2. Firebase Remote Config `scrape_scoring_weights` parameter (migrated baseline defaults)
  3. Hardcoded `ScoringWeights.DEFAULT`
  - Resetting weights to defaults in Settings deletes/clears the Firestore override document so Remote Config defaults take effect again.

---

## 2. Architecture & Design Principles

### Platform SDK Strategy

Use official Firebase SDKs on every platform where Firebase ships one, and a backend-proxied Ktor client for JVM targets that lack a Firebase client SDK:

```mermaid
flowchart TD
    FRC["Firebase Remote Config\n(remote_config.json)"]

    FRC -->|Firebase Android SDK\ncom.google.firebase:firebase-config| Android["Android\nAndroidRemoteConfigProvider"]
    FRC -->|Firebase Apple SDK\nSPM FirebaseRemoteConfig + Swift bridge| iOS["iOS\nIosRemoteConfigProvider"]
    FRC -->|Firebase JS SDK v11\nfirebase-remote-config-bridge.js| Web["Web (JS & WasmJS)\nWebRemoteConfigProvider"]
    FRC -->|Firebase Admin SDK\nfirebase-admin RemoteConfig| Backend["Backend (Ktor)\nRemoteConfigService + GET /config/remote"]

    Backend -->|Authenticated HTTP + TTL cache| Desktop["Desktop (JVM)\nJvmRemoteConfigProvider"]
    Backend -->|ScoringConfigRepository fallback| CLI["CLI (non-UI)\n/scrape weights only"]
```

### Module Placement & Boundaries

- **New KMP Core Module**: `frontend/core/remote-config` (`projects.core.remoteConfig`) — mirrors `core:auth` and keeps Firebase SDK dependencies cleanly isolated.
  - Exposes `RemoteConfigRepository`, `RemoteConfigValues`, `RemoteConfigProvider`, and `coreRemoteConfigModule`.
  - Wired into `appModule` in `frontend/apps/core/src/commonMain/.../di/AppDI.kt`.
- **Non-UI Surfaces**:
  - `frontend/apps/cli`: No dependency on `core:remote-config`. Gets `/scrape` weights automatically via `ScoringConfigRepository` / `/settings/scoring-weights` (which resolves Firestore override -> Firebase Remote Config -> `ScoringWeights.DEFAULT`).
  - `frontend/apps/terminal`: No Remote Config dependency.

### Coding & Standards Compliance

- Explicit visibility (`public`/`internal`/`private`) and complete KDoc on all non-`private` declarations (enforced by Konsist).
- 2-space indentation and Detekt compliance (`mise run dev:detekt`).
- No hardcoded dp/color literals in Compose UI.
- Real-time / next-startup loading strategy: activate cached/fetched values on startup, fetch fresh values asynchronously on launch (with `minimumFetchInterval` = 12h in release, 0s in debug), and observe real-time updates where supported (Android & iOS).

---

## 3. Proposed Changes & Implementation Steps

### 3.1 Firebase Project & Template Configuration

#### [NEW] `remote_config.json` (repo root)

Define the canonical Firebase Remote Config template with default values for all 4 parameters:

- `nav_back_stack_behavior`: `"DEDUPLICATE"`
- `theme_seed_color_hex`: `"#2F5597"`
- `app_icon_variant`: `"ORIGINAL"`
- `scrape_scoring_weights`: compact JSON matching `ScoringWeights.DEFAULT` (or migrated from current Firestore `meta/scoring-weights`).

#### [MODIFY] `firebase.json`

Add the `remoteconfig` mapping:

```json
{
  "firestore": {
    "rules": "firestore.rules",
    "indexes": "firestore.indexes.json"
  },
  "remoteconfig": {
    "template": "remote_config.json"
  }
}
```

#### [MODIFY] `gradle/libs.versions.toml`

Update `firebase-remote-config` to `com.google.firebase:firebase-config` (without `-ktx`, matching Firebase BoM `35.3.0` where `-ktx` artifacts were merged into main modules).

#### [REFRESH] `google-services.json` & `GoogleService-Info.plist`

Regenerate `frontend/apps/android/google-services.json` and `frontend/apps/ios/iosApp/GoogleService-Info.plist` from Firebase (`npx -y firebase-tools@latest apps:sdkconfig` or Firebase Console) so both native apps have up-to-date Firebase app & Remote Config credentials.

---

### 3.2 Backend (`backend/service`)

#### [NEW] `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/RemoteConfigService.kt`

- Uses `com.google.firebase.remoteconfig.FirebaseRemoteConfig.getInstance().getTemplate()` (from `firebase-admin`).
- Parses the 4 parameters (`nav_back_stack_behavior`, `theme_seed_color_hex`, `app_icon_variant`, `scrape_scoring_weights`) with in-memory TTL caching (e.g., 5 minutes) and graceful fallback to defaults if Firebase Admin is uninitialized or unreachable.
- Exposes `getRemoteConfig(): RemoteConfigSnapshot` and `getDefaultScoringWeights(): ScoringWeights`.

#### [NEW] `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/RemoteConfigRoutes.kt`

- Registers `GET /config/remote` (authenticated) returning JSON `RemoteConfigSnapshot` for Desktop JVM clients.
- Wire into backend Ktor routing.

#### [MODIFY] `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/ScoringConfigRepository.kt`

- Inject `remoteConfigService: RemoteConfigService = RemoteConfigService()`.
- Update `getScoringConfig()` resolution chain:
  1. Firestore `meta/scoring-weights` (user override) -> `source = "FIRESTORE"`
  2. `remoteConfigService.getDefaultScoringWeights()` -> `source = "REMOTE_CONFIG"`
  3. `ScoringWeights.DEFAULT` -> `source = "DEFAULT"`
- Add `resetScoringConfig(): ScoringWeightsResponse` that deletes `meta/scoring-weights` in Firestore and returns the active Remote Config (or hardcoded) baseline.

#### [MODIFY] `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/SettingsRoutes.kt`

- Add `DELETE /settings/scoring-weights` invoking `repository.resetScoringConfig()`.

---

### 3.3 Frontend Core: `frontend/core/remote-config`

#### [NEW] `frontend/core/remote-config/build.gradle.kts`

- KMP module supporting `android`, `jvm`, `iosArm64`, `iosSimulatorArm64`, `js`, `wasmJs`.
- Dependencies: `kotlinx-coroutines-core`, `kotlinx-serialization-json`, `core:navigation`, `core:data`, `core:network`, `core:logging`, and `libs.firebase.remote.config` + `libs.kotlinx.coroutinesPlayServices` on `androidMain`.

#### [NEW] `commonMain` Contract & Repository

- `RemoteConfigKeys`: constants for the 4 parameter keys.
- `RemoteConfigValues`: `@Serializable data class` holding typed values (`navBackStackBehavior: NavBackStackBehavior`, `themeSeedColorHex: String`, `appIconVariant: AppIconVariant`, `scrapeScoringWeightsJson: String?`).
- `RemoteConfigProvider` (`interface`): `suspend fun fetchAndActivate(): Boolean`, `fun getString(key: String): String?`, `fun observeUpdates(): Flow<Unit>`.
- `RemoteConfigRepository`: wraps `RemoteConfigProvider`, parses typed `RemoteConfigValues`, exposes `val config: StateFlow<RemoteConfigValues>`, and handles safe fallback on invalid/malformed remote strings.
- `coreRemoteConfigModule`: Koin module binding `RemoteConfigProvider` (via `platformRemoteConfigModule()`) and `RemoteConfigRepository`.

#### [NEW] Platform Implementations

1. **`androidMain` (`AndroidRemoteConfigProvider`)**:
   - Uses `Firebase.remoteConfig`, sets in-app defaults via `setDefaultsAsync(...)`, calls `fetchAndActivate().await()`, and registers `addOnConfigUpdateListener` for real-time updates.
2. **`iosMain` (`IosRemoteConfigProvider` + `IosRemoteConfigBridge`)**:
   - Kotlin/Native bridge interface `IosRemoteConfigBridge` registered from Swift in `iOSApp.swift` during `init()`.
   - Swift implementation uses Apple's `FirebaseCore` (`FirebaseApp.configure()` if `GoogleService-Info.plist` is present) and `FirebaseRemoteConfig` (`RemoteConfig.remoteConfig()`, `setDefaults`, `fetchAndActivate`, `addOnConfigUpdateListener`).
   - Add `firebase-ios-sdk` (`FirebaseCore`, `FirebaseRemoteConfig`) via Swift Package Manager to `frontend/apps/ios/iosApp.xcodeproj/project.pbxproj`.
3. **`jsMain` & `wasmJsMain` (`WebRemoteConfigProvider`)**:
   - Add `frontend/apps/web/src/webMain/resources/firebase-remote-config-bridge.js` importing `getRemoteConfig`, `fetchAndActivate`, `getValue` from `https://www.gstatic.com/firebasejs/11.1.0/firebase-remote-config.js` and exposing `window.__aiJobTrackerRemoteConfig` (mirroring `firebase-auth-bridge.js`).
   - Load script in `frontend/apps/web/src/webMain/resources/index.html`.
   - Kotlin JS/WasmJS externals call `window.__aiJobTrackerRemoteConfig`, falling back gracefully to defaults when `firebase-config.js` is absent.
4. **`jvmMain` (`JvmRemoteConfigProvider`)**:
   - Fetches `GET /config/remote` via Ktor `HttpClient` (authenticated via `AuthTokenProvider`) and caches the last fetched JSON in `SettingsStorage` for instant startup/offline support.

---

### 3.4 Settings & App Integration (`core:data`, `apps:core`, `features:settings`)

#### [MODIFY] `frontend/core/data/.../settings/AppSettings.kt`

- Track whether the user has explicitly overridden each remote-configurable preference (e.g., `userOverriddenKeys: Set<String>` property with backwards-compatible defaults so existing persisted JSON deserializes cleanly).
- Add helper `resolveWith(remote: RemoteConfigValues): AppSettings` so:
  - Uncustomized fields use `remote.*`
  - Explicitly customized fields use the user's saved value.

#### [MODIFY] `frontend/apps/core/.../di/AppDI.kt` & `App.kt`

- Include `coreRemoteConfigModule` in `appModule`.
- Trigger `remoteConfigRepository.refresh()` in `App.kt` `LaunchedEffect(isInspectionMode)` on startup.
- Observe effective settings (`settings` merged with `remoteConfig`) for:
  - `seedColor` -> `JobTrackerTheme`
  - `navBackStackBehavior` -> `AppNavigatorImpl`
  - `appIconVariant` -> `LaunchedEffect(effectiveAppIconVariant) { AppIconSwitcher.applyIcon(effectiveAppIconVariant) }`

#### [MODIFY] `frontend/features/settings/...`

- `ScoringWeightsRepositoryImpl`:
  - `refresh()` reads Firestore override -> Backend HTTP (which includes Remote Config fallback) -> `RemoteConfigRepository` `scrapeScoringWeightsJson` -> `ScoringWeights.DEFAULT`.
  - `resetWeights()` calls `DELETE /settings/scoring-weights` (or deletes Firestore doc) so Remote Config defaults take effect.
- `SettingsViewModel` / `SettingsScreen`:
  - Updating Theme Seed Color, App Icon, or `NavBackStackBehavior` marks that key as user-overridden.
  - Optional "Reset to Default" action clears the override flag so the Remote Config default applies again.

---

### 3.5 Minimal iOS Simulator Testing Setup

- Inspect installed Xcode runtimes and device types (`xcrun simctl list runtimes`, `xcrun simctl list devicetypes`).
- Provision (or reuse) the quickest, smallest iOS Simulator device (e.g., `iPhone SE (3rd generation)` or smallest available iPhone runtime) as a dedicated local test target.
- Verify building, installing, and launching `frontend/apps/ios/iosApp.xcodeproj` (`xcodebuild` + `xcrun simctl boot` / `install` / `launch`) alongside a physical Android device (no Android Emulator provisioning needed) so Remote Config and future features can be verified on both mobile platforms.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

1. **Unit Tests**:
   - `RemoteConfigRepositoryTest` (`commonTest`): verify parsing of all 4 keys, malformed value fallback, and reactive `StateFlow` updates.
   - `AppSettingsRemoteOverrideTest` (`commonTest`): verify remote defaults apply when uncustomized, and local user overrides take precedence when set.
   - `ScoringConfigRepositoryTest` (`backend`): verify precedence chain `FIRESTORE` -> `REMOTE_CONFIG` -> `DEFAULT` and `DELETE /settings/scoring-weights` reset behavior.
2. **Build & Static Analysis**:
   - `mise run dev:detekt`
   - `mise run dev:konsist`
   - `./gradlew :frontend:core:remote-config:allTests :backend:service:test`
   - Verify Android (`assembleDebug`), Desktop (`compileKotlin`), Web (`jsBrowserProductionWebpack` / `wasmJs`), and iOS (`linkDebugFrameworkIosSimulatorArm64`) builds succeed.

### Manual Verification

1. Regenerate `google-services.json` and `GoogleService-Info.plist` and verify both native apps initialize Firebase cleanly.
2. Deploy `remote_config.json` to Firebase (after user review) via `npx -y firebase-tools@latest deploy --only remoteconfig`.
3. Configure the quickest, smallest, simplest iOS/iPadOS/macOS Simulator testing device (e.g., an iPhone SE / minimal iOS Simulator via `xcrun simctl`) alongside a physical Android device (no Android Emulator provisioning needed) so we can verify Remote Config (and future features) on both Android and iOS.
4. Change `theme_seed_color_hex`, `nav_back_stack_behavior`, `app_icon_variant`, and `scrape_scoring_weights` in Firebase Console.
5. Verify uncustomized clients (Android, iOS, Web, Desktop) pick up the new defaults, while a client with an explicit local override retains its local choice until reset.
6. Verify CLI `/scrape` uses Firestore override when present and Remote Config default when Firestore override is cleared.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-29/034712_firebase-remote-config.md`
- [x] Registry `.agents/plans/README.md` row added / status synchronized
- [ ] Craft a single commit of all changed files (or logical commits per subsystem)
- [ ] Push `git push origin main`
