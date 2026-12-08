# Implementation Plan: Toolbar Registry & Scaffold Manager

**Status:** Completed  
**Date:** 2026-12-07  
**Target:** `frontend` (`frontend:apps:core`, `frontend:core:navigation`, `frontend:features:*:module`)  
**Harness:** Antigravity  
**Model:** Gemini 4 Hydrogen (Low)  
**Session:** 4190e959-5299-4026-8cce-f0bbf1b136bc  

---

## 1. Executive Summary & Goals

Replace the ad-hoc `TopBarActions` + `TopBarActionsSlot` + `TopBarTitleSummarySlot` + `when (currentDestination)` pattern in `AppScaffold.kt` with a declarative **ToolbarRegistry** and a **ScaffoldManager** that observes navigation state and applies the registered toolbar/chrome configuration to `AppScaffold`.

## 2. Architecture & Design Principles

- **ToolbarConfig**: Immutable configuration per route (`KClass<out JobApplicationsTrackerNavKey>`):
  - `matches: (JobApplicationsTrackerNavKey) -> Boolean` (defaults to exact `route::class.isInstance(destination)`) — encapsulates when the config applies, eliminating `when` blocks.
  - `title: @Composable (JobApplicationsTrackerNavKey) -> String`
  - `showBackButton: Boolean`
  - `showSettingsIcon: Boolean`
  - `showNavigationChrome: Boolean` (bottom bar / nav rail visibility)
  - `supportsCustomActions: Boolean`
- **ToolbarRegistry**: Central registry keyed by `KClass<out JobApplicationsTrackerNavKey>` for uniqueness, with `resolve(destination: JobApplicationsTrackerNavKey?): ToolbarConfig` performing a direct map lookup (with `matches` predicate support and a `ToolbarConfig.Default` fallback).
- **ScaffoldManager**: Observes `navigator.currentDestination` (and `isAuthenticated`), resolves the active `ToolbarConfig` from `ToolbarRegistry`, resets dynamic action/summary slots on destination change, and exposes a clean `ScaffoldState` to `AppScaffold`.
- **Clean Architecture & KDoc**: All public declarations in `frontend/core/navigation` and `frontend/apps/core` documented with KDoc; 2-space indentation; Detekt + Konsist compliant.

## 3. Proposed Changes & Implementation Steps

### `frontend/core/navigation`

1. **[NEW] `ToolbarRegistry.kt`**:
   - Define `ToolbarConfig` (with `matches`, `title`, `showBackButton`, `showSettingsIcon`, `showNavigationChrome`, `supportsCustomActions`).
   - Define `ToolbarRegistry` (keyed by `KClass<out JobApplicationsTrackerNavKey>`) and `ToolbarRegistrar` (`fun interface` / `operator fun invoke(registry: ToolbarRegistry)`), mirroring `FeatureEntryRegistry`.
2. **[MODIFY] `TopBarAction.kt`**:
   - Keep `TopBarActionsSlot` and `LocalTopBarActionsSlot` / `LocalTopBarTitleSummarySlot` for dynamic screen-level actions.

### `frontend/apps/core` & Feature Modules (Full Migration)

1. **[NEW] `ScaffoldManager.kt`**:
   - Composable/state holder `rememberScaffoldManager(navigator, isAuthenticated, registry)` that observes `navigator.currentDestination`, clears stale dynamic slots on route change, and produces `ScaffoldState` (`title`, `config`, `showNav`, `isCompact`).
2. **[MIGRATE] Feature `*Navigation.kt` / `:module` DI**:
   - Each feature (`sign-in`, `job-applications-list`, `job-application-details`, `companies-list`, `company-details`, `scrape`, `scrape-result`, `ai-apply`, `tracker-edits`, `settings`, `add-job-application`, `documents-viewer`) registers its route `ToolbarConfig` via `ToolbarRegistrar` in Koin, collected in `App.kt` alongside `FeatureEntryRegistry`.
3. **[MODIFY] `AppScaffold.kt`**:
   - Full migration: remove all `when (currentDestination)` branching and consume `ScaffoldState` from `ScaffoldManager`.

## 4. Verification Plan & Testing Checklist

- [ ] Run `./gradlew :frontend:core:navigation:jvmTest :frontend:apps:core:jvmTest`
- [ ] Run `./gradlew :frontend:apps:android:compileDebugKotlin`
- [ ] Run `mise run detekt`

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-07/153402_toolbar-registry-and-scaffold-manager.md`
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
