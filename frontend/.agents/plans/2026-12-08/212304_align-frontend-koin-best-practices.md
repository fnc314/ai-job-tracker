# Implementation Plan: Align Frontend Koin Best Practices

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** frontend  
**Harness:** Antigravity  
**Model:** gemini-4-hydrogen-low  
**Session:** dba86dc5-4888-42ae-91ea-968e01e4f329  

---

> **Additional metadata:**
>
> - **Initial Draft:** Junie (`Junie Lite`, `junie://sessions/session-261208-184748-1bp9`)
> - **Final Revision:** Antigravity (`Gemini 4 Hydrogen (Low)`, `dba86dc5-4888-42ae-91ea-968e01e4f329`)

## 1. Executive Summary & Goals

Align frontend Koin usage with Koin 4.x and KMP best practices: compile-time graph validation, consistent constructor DSL, deterministic startup across platforms, official Koin Navigation 3 integration, and tests for runtime behavior and route presentation.

### Scope

- Apply the existing Koin Compiler Plugin to frontend modules that define Koin bindings or start the application graph.
- Standardize constructor-resolvable bindings on `single<T>()`, `factory<T>()`, and `viewModel<T>()`, retaining explicit builders for custom or platform construction.
- Start the shared graph before platform consumers run and use Android-specific Koin APIs for Android entry points, keeping the startup and entry-point design flexible for future iOS notification lifecycle hooks.
- Replace custom feature-entry registration with Koin Navigation 3 while keeping each destination's toolbar behavior synchronized with its typed route configuration.
- Add focused graph, startup, and route/toolbar tests, and persist the approved plan using frontend repository conventions.

### Out of Scope

- Switching to Koin Annotations or KSP, replacing Koin, or redesigning unrelated UI/navigation behavior.
- Unrelated application or build-system cleanup.

### Acceptance Criteria

- The assembled application graph is compile-checked, and removing a required binding produces a `[KOIN-…]` compiler diagnostic.
- Constructor-based bindings use the Compiler Plugin DSL; custom builders remain explicit and supported.
- Koin is initialized before Android activity/service dependency access and before Compose on each app target.
- Every feature route is provided through Koin Navigation 3, with existing toolbar title/action/chrome behavior preserved and sourced from the route configuration.
- Tests cover app graph composition and route/toolbar configuration without deprecated `checkModules()` or `verify()` graph tests.
- The plan record follows `.agents/plans/TEMPLATE.md`, is registered in `frontend/.agents/plans/README.md`, and uses the Section 5 bookkeeping checklist.

---

## 2. Architecture & Design Principles

### Current Implementation

- `frontend/apps/core/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/app/core/di/AppDI.kt` composes feature and core modules with `includes(...)`; retain this graph-composition pattern.
- `frontend/apps/core/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/app/core/App.kt` starts Koin inside Compose with `KoinApplication`, resolves twelve `FeatureEntryRegistry` implementations, then builds both the `EntryProvider` and `ToolbarRegistry` from that list.
- Feature `*Navigation.kt` files implement `FeatureEntryRegistry` and often `ToolbarRegistrar`. `ToolbarRegistry.kt` holds `ToolbarConfig`, while `JobApplicationsTrackerNavKey.topBarActions` separately declares overlapping toolbar flags; `ScaffoldState.kt` currently reads the registry.
- DI modules mix `singleOf`/`factoryOf`/`viewModelOf` with classic lambdas. The Koin Compiler Plugin alias and pinned versions are already in the catalogs, but the plugin is not applied. The catalogs lack `koin-android` and `koin-compose-navigation3`.
- `JobTrackerApplication.onCreate()` does not start Koin. `MainActivity` and `JobTrackerFirebaseMessagingService` resolve dependencies through `KoinPlatform.getKoin()`. Other app entry points include iOS `MainViewController.kt`, desktop `Main.kt`, and web `main.kt`.
- Existing Koin runtime tests are in AI Apply, Sign-in, and Tracker Edits modules/data tests and use global `startKoin`/`stopKoin`. There is no app graph test or route-to-toolbar consistency test.

### Key Decisions

- **Keep the DSL and module boundaries:** Do not introduce annotations or KSP. Preserve feature/layer modules and `includes(...)`; the Compiler Plugin checks both existing and converted DSL forms.
- **Use shared KMP startup:** Add a `commonMain` `initApp(platformConfig: KoinAppDeclaration? = null)` that calls `startKoin`, invokes platform configuration, then loads `appModule`. Android supplies `androidContext`; iOS, desktop, and web invoke it from their existing entry points before composing `App()`.
- **Use Android entry-point injection:** Add `koin-android` and replace direct global lookups in `MainActivity` and the Firebase service with Android `by inject()` entry-point APIs; keep normal layers constructor-injected.
- **Adopt Koin Navigation 3:** Feature-owned Koin modules declare typed `navigation<Route> { ... }` entries; `App.kt` supplies `koinEntryProvider()` to `NavDisplay`. Apply documented experimental opt-ins only at API use sites.
- **Make the route the toolbar source of truth:** The active `JobApplicationsTrackerNavKey` owns the full `ToolbarConfig` (title resource, back/settings actions, navigation chrome, and custom-action support). The same active route is handled by Koin Navigation 3 and read by `AppScaffold`, preventing a separate feature registry from drifting; app-wide top-level labels/icons remain in the scaffold.

### Architecture Diagram

```mermaid
graph LR
  A[Android Application] --> I[common initApp]
  B[iOS entry point] --> I
  C[Desktop entry point] --> I
  D[Web entry point] --> I
  I --> M[appModule]
  M --> F[Feature Koin modules]
  F --> R[Typed Nav3 route entries]
  F --> T[Route-owned ToolbarConfig]
  R --> P[koinEntryProvider]
  P --> N[NavDisplay]
  N --> S[AppScaffold]
  T --> S
```

### Risks

- Navigation 3 integration APIs are experimental; keep opt-ins local and verify compatibility with the pinned Koin release.
- Confirm Koin Compiler Plugin `1.2.4` compatibility with Kotlin `2.5.0` before enabling it; the indexed documentation reviewed previously only covered `1.2.3`. Do not downgrade Kotlin—if compatibility fails, surface the issue with possible plans of action and be prepared to modify the plan mid-execution.
  - **Resolution (2026-12-08):** Confirmed `1.2.4` has Kotlin `2.5.0` incompatibilities (`#148`, `#152`, invisible `*Of` bindings). User approved bumping `koin-compiler` to `1.3.0-Beta1` (first release verified against Kotlin `2.5.0`) while keeping Kotlin `2.5.0` and stable Koin `4.2.2`.
- Moving startup out of Compose can break previews or services that run before UI composition unless every platform initializes at its entry point.
- Toolbar behavior has overlapping route and registry representations; migrate all special cases before removing the old contract.

---

## 3. Proposed Changes & Implementation Steps

> **Execution & Handoff Protocol:** AGY (recommended: Gemini 4 Neon (High)) owns Stages 1, 3, and 4; Junie CLI owns Stage 2 (invoked via `/Users/fnc314/.local/bin/junie` or manually). If Gemini tokens run dry before the plan is complete, Junie CLI takes over the remaining `[AGY | Junie CLI fallback]` stages. Record the executing harness and `sessionId` for each stage in Section 5 as it completes.

### Stage 1: Enable Koin compiler-plugin graph checking [AGY]

Every frontend module that contributes Koin definitions or starts the app graph is checked at compile time.

- Apply the existing compiler-plugin catalog alias through `KoinDependenciesConventionPlugin.kt` and the `frontend/apps/core` graph module.
- Ensure the convention plugin has the Koin Gradle plugin on its implementation classpath; retain pinned versions unless compatibility checking requires a supported adjustment.
- Enable compile safety and build the assembled app graph before converting definitions.
- Temporarily remove a required definition to confirm a `[KOIN-…]` compile diagnostic, then restore it.

### Stage 2: Normalize frontend Koin bindings and module tests [Junie CLI]

Constructor-resolvable frontend bindings consistently use the Koin Compiler Plugin DSL while custom construction remains explicit.

- Convert `singleOf`, `factoryOf`, `viewModelOf`, and simple constructor lambdas across `frontend/core/**/di` and `frontend/features/**/di` to `single<T>()`, `factory<T>()`, and `viewModel<T>()` with compiler DSL interface bindings.
- Retain function builders or classic lambdas only for platform factories, third-party builders, and construction requiring custom logic.
- Update existing AI Apply, Sign-in, and Tracker Edits module/data tests to use isolated Koin application contexts where appropriate.
- Compile and run tests for each converted module group; confirm remaining classic definitions are intentional.

### Stage 3: Centralize KMP startup and Android injection [AGY | Junie CLI fallback]

The shared Koin graph starts before Compose or Android entry-point consumers resolve dependencies.

- Add documented `initApp(platformConfig: KoinAppDeclaration? = null)` in `commonMain`, loading `appModule` with `startKoin`.
- Call it from `JobTrackerApplication.onCreate()` with `androidContext`, and from iOS `MainViewController()`, desktop `main()`, and web `main()` before `App()` composition.
- Add `koin-android`; replace `KoinPlatform.getKoin()` lookups in `MainActivity` and `JobTrackerFirebaseMessagingService` with Android entry-point injection.
- Remove app startup from `App.kt` and retain isolated Koin setup for `AppAndroidPreview`; verify Android startup, notification-intent handling, and service dependency resolution.

### Stage 4: Adopt Koin Navigation 3 and unify toolbar configuration [AGY | Junie CLI fallback]

Feature destinations use Koin's Navigation 3 provider and their toolbar behavior is owned by the same typed route.

- Add `koin-compose-navigation3` to required common source sets and declare each feature's `navigation<Route> { ... }` in its Koin module.
- Replace `FeatureEntryRegistry` aggregation in `App.kt` with `koinEntryProvider()` and remove the manually maintained list of feature registries.
- Move existing `ToolbarConfig` values to corresponding `JobApplicationsTrackerNavKey` route configuration; reconcile duplicate `topBarActions` flags and update `ScaffoldState.kt`/`AppScaffold.kt` to read the current route directly.
- Preserve app-level top navigation items and all existing title, back, settings, navigation-chrome, and custom-action behavior.
- Add `apps/core` graph and route/toolbar tests; compile and run representative Navigation 3 flows across supported KMP targets.

---

## 4. Verification Plan & Testing Checklist

- **Compiler graph check:** Build the app graph and KMP modules after plugin application. Temporarily remove a required definition, confirm a `[KOIN-…]` compile diagnostic, then restore it. Do not add `checkModules()` or `verify()` tests.
- **Binding migration:** Run affected module tests and compile checks after each conversion batch; confirm remaining lambdas are limited to custom/platform construction.
- **Isolated DI tests:** Update existing AI Apply, Sign-in, and Tracker Edits module/data tests to use isolated Koin application contexts where appropriate.
- **App graph:** Add an `apps/core` `commonTest` graph-composition test with platform/test overrides that resolves representative repositories, use cases, and ViewModels from `appModule`.
- **Startup:** Verify Android starts Koin in `JobTrackerApplication` before `MainActivity` notification-intent handling and before Firebase service resolution; smoke-test app startup and notification deep-link handling. Compile iOS, desktop, and web entry points that call `initApp()`.
- **Navigation and toolbar:** Add route-configuration tests for top-level, detail, settings, and custom-action destinations; verify `AppScaffold` uses the route's config and preserves existing flags. Exercise representative Koin Navigation 3 destinations through the app graph.
- **Quality gates:** Run relevant KMP tests/build targets and `mise run detekt`; run `git diff --check`.

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-08/212304_align-frontend-koin-best-practices.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Stage 1 executed (`Harness: Antigravity`, `Session: dba86dc5-4888-42ae-91ea-968e01e4f329`)
- [x] Stage 2 executed (`Harness: Junie`, `Session: junie://sessions/session-261208-214503-aehx`)
- [x] Stage 3 executed (`Harness: Antigravity`, `Session: dba86dc5-4888-42ae-91ea-968e01e4f329`)
- [x] Stage 4 executed (`Harness: Antigravity`, `Session: dba86dc5-4888-42ae-91ea-968e01e4f329`)
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
