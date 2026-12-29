# Implementation Plan: Top-Level Navigation Back-Stack Deduplication & Company Profile Link

**Status:** Completed  
**Date:** 2026-12-29  
**Target:** `frontend`  
**Harness:** Antigravity  
**Model:** Gemini  
**Session:** 75f802e7-24ff-4b53-aa63-92b757b82965  

---

## 1. Executive Summary & Goals

This plan addresses two UX issues in `@frontend`:

1. **Top-Level Navigation Back-Stack Behavior (via `NavBackStackBehavior` enum in Settings):**
   - Currently, `AppNavigatorImpl.navigateTo(topLevelDestination)` unconditionally calls `navigator.navigate(route)` (`backStack.add(key)`). Switching between top-level tabs `D -> C -> D -> C` pushes duplicate entries (`[A, D, C, D, C]`), requiring 4 back presses to unwind.
   - Introduce an explicit `@Serializable public enum class NavBackStackBehavior` (`ADD`, `DEDUPLICATE`), persist it in `AppSettings`, and expose a segmented selector in `SettingsScreen` so you can compare both paradigms.
   - When `DEDUPLICATE` is selected, navigating to a top-level destination that already exists on `NavBackStack` pops all entries above its existing occurrence, restoring the original instance instead of pushing a duplicate.

2. **Company Profile Tile Navigation in `JobApplicationDetailsScreen`:**
   - `CompanyProfileSection` in `frontend/features/job-application-details/ui` currently renders a non-clickable `OutlinedCard`.
   - Wire `OutlinedCard(onClick = ...)` with a trailing chevron affordance and connect `onCompanyClick` in `JobApplicationDetailsModule` to `navigator.navigateToCompanyDetails(CompanyId(companyId))`.

---

## 2. Architecture & Design Decisions

> [!IMPORTANT]
> **Default Behavior:** `AppSettings.navBackStackBehavior` defaults to `NavBackStackBehavior.DEDUPLICATE` so the deduplicated back-stack behavior is active out of the box while remaining switchable to `ADD` in Settings.

### `NavBackStackBehavior` Enum & Semantics

```mermaid
flowchart LR
  S1["BackStack: [A, D, C]"] -->|"Tap D (DEDUPLICATE)"| S2["Pop C -> [A, D]"]
  S1 -->|"Tap D (ADD)"| S3["Push D -> [A, D, C, D]"]
```

- `Navigator.navigate(key, behavior = NavBackStackBehavior.ADD)` uses an exhaustive `when (behavior)` expression:
  - `NavBackStackBehavior.ADD`: pushes `key` via `backStack.add(key)`.
  - `NavBackStackBehavior.DEDUPLICATE`: searches `backStack.indexOfLast { it == key }`; if found (`existingIndex >= 0`), removes entries from the top until `backStack.size == existingIndex + 1`, restoring the original instance; otherwise pushes `key`.
- `AppNavigatorImpl` receives `private val topLevelBackStackBehavior: () -> NavBackStackBehavior = { NavBackStackBehavior.ADD }`, backed by `rememberUpdatedState(settings.navBackStackBehavior)` in `App.kt`. Switching the setting takes effect immediately without recreating `AppNavigatorImpl` or resetting the active back stack.

---

## 3. Proposed Changes & Implementation Steps

### 3.1 Core Navigation & Data

#### [NEW] [NavBackStackBehavior.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/core/navigation/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/navigation/NavBackStackBehavior.kt)

- Define `@Serializable public enum class NavBackStackBehavior` with KDoc:

  ```kotlin
  @Serializable
  public enum class NavBackStackBehavior {
    /** Always pushes a new entry onto the top of the back stack. */
    ADD,

    /** Pops back to the existing instance on the back stack if present, otherwise pushes. */
    DEDUPLICATE,
  }
  ```

#### [MODIFY] [Navigator.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/core/navigation/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/navigation/Navigator.kt)

- Update `navigate` signature to accept `behavior: NavBackStackBehavior = NavBackStackBehavior.ADD` and dispatch via `when (behavior)`:

  ```kotlin
  /**
   * Navigates to [key] according to [behavior].
   *
   * @param key Target navigation key.
   * @param behavior Back-stack insertion strategy ([NavBackStackBehavior.ADD] or
   *   [NavBackStackBehavior.DEDUPLICATE]).
   */
  public fun navigate(
    key: JobApplicationsTrackerNavKey,
    behavior: NavBackStackBehavior = NavBackStackBehavior.ADD,
  ) {
    when (behavior) {
      NavBackStackBehavior.ADD -> {
        backStack.add(key)
      }

      NavBackStackBehavior.DEDUPLICATE -> {
        val existingIndex = backStack.indexOfLast { it == key }
        if (existingIndex >= 0) {
          while (backStack.size > existingIndex + 1) {
            backStack.removeLastOrNull()
          }
        } else {
          backStack.add(key)
        }
      }
    }
  }
  ```

#### [MODIFY] [build.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/core/data/build.gradle.kts)

- Add `api(projects.core.navigation)` in `commonMain.dependencies` so `AppSettings` can expose `NavBackStackBehavior` directly without duplicating the enum.

#### [MODIFY] [AppSettings.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/settings/AppSettings.kt)

- Add `public val navBackStackBehavior: NavBackStackBehavior = NavBackStackBehavior.DEDUPLICATE` to `AppSettings` with KDoc.

---

### 3.2 App Shell Wiring (`frontend/apps/core`)

#### [MODIFY] [AppNavigatorImpl.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/apps/core/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/app/core/impl/AppNavigatorImpl.kt)

- Add `private val topLevelBackStackBehavior: () -> NavBackStackBehavior = { NavBackStackBehavior.ADD }` constructor parameter.
- Update `navigateTo(topLevelDestination: TopLevelDestination)` to pass `behavior = topLevelBackStackBehavior()`:

  ```kotlin
  override fun navigateTo(topLevelDestination: TopLevelDestination) {
    val route = routeResolver(topLevelDestination)
    navigator.navigate(route, behavior = topLevelBackStackBehavior())
  }
  ```

#### [MODIFY] [App.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/apps/core/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/app/core/App.kt)

- Capture `val navBackStackBehavior by rememberUpdatedState(settings.navBackStackBehavior)`.
- Pass `topLevelBackStackBehavior = { navBackStackBehavior }` to `AppNavigatorImpl`.

---

### 3.3 Settings Feature (`frontend/features/settings/ui`)

#### [MODIFY] [SettingsUiIntent.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/settings/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/settings/ui/SettingsUiIntent.kt)

- Add `public data class ChangeNavBackStackBehavior(public val behavior: NavBackStackBehavior) : SettingsUiIntent` with KDoc.
- Add `public val navBackStackBehavior: NavBackStackBehavior = NavBackStackBehavior.DEDUPLICATE` to `SettingsUiModel` with KDoc.

#### [MODIFY] [SettingsViewModel.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/settings/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/settings/ui/SettingsViewModel.kt)

- Map `navBackStackBehavior = settings.navBackStackBehavior` into `SettingsUiModel`.
- Handle `is SettingsUiIntent.ChangeNavBackStackBehavior` by calling `updateSettings { it.copy(navBackStackBehavior = intent.behavior) }`.

#### [MODIFY] [strings.xml](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/settings/ui/src/commonMain/composeResources/values/strings.xml)

- Add localized strings for the Navigation section card:
  - `settings_section_navigation` ("Navigation")
  - `settings_navigation_back_stack_label` ("Top-Level Back Stack Behavior")
  - `settings_navigation_back_stack_return` ("Return to Previous")
  - `settings_navigation_back_stack_always_add` ("Always Add")

#### [MODIFY] [SettingsScreen.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/settings/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/settings/ui/SettingsScreen.kt)

- Add a `Navigation` `OutlinedCard` with a `SingleChoiceSegmentedButtonRow` (matching the `UiMode` selector pattern) for `NavBackStackBehavior.DEDUPLICATE` vs `NavBackStackBehavior.ADD`.

---

### 3.4 Company Profile Link (`frontend/features/job-application-details`)

#### [MODIFY] [JobApplicationDetailsScreen.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/job-application-details/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/JobApplicationDetailsScreen.kt)

- Add `onCompanyClick: (String) -> Unit = {}` parameter to `JobApplicationDetailsScreen` and `JobApplicationDetailContent` (keeping `modifier: Modifier = Modifier` as the first optional parameter).
- Update `CompanyProfileSection(company: Company, onClick: () -> Unit, modifier: Modifier = Modifier)`:
  - Use clickable `OutlinedCard(onClick = onClick, ...)`.
  - Add a trailing `Icons.AutoMirrored.Filled.KeyboardArrowRight` icon in the header `Row` (with `Modifier.weight(1f)` on the title) to indicate navigability.

#### [MODIFY] [JobApplicationDetailsModule.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/job-application-details/module/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/module/JobApplicationDetailsModule.kt)

- Import `CompanyId` and wire `onCompanyClick = { companyId -> navigator.navigateToCompanyDetails(CompanyId(companyId)) }` in `navigation<JobApplicationDetailRoute>`.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

1. **New Unit Tests:**
   - Add `NavigatorTest.kt` in `frontend/core/navigation/src/commonTest/` verifying:
     - `D -> C -> D` with `NavBackStackBehavior.DEDUPLICATE` restores `[A, D]` (1 back press to `A`).
     - `D -> C -> D -> C` with `NavBackStackBehavior.ADD` keeps `[A, D, C, D, C]` (4 back presses).
     - `A -> B -> Detail -> C -> B` with `NavBackStackBehavior.DEDUPLICATE` pops back to `[A, B]`.
   - Update `SettingsViewModelTest.kt` to verify `ChangeNavBackStackBehavior` updates `SettingsUiModel` and persists to `AppSettings`.
2. **Build, Lint & Architecture Checks:**

   ```zsh
   ./gradlew -p frontend :core:navigation:jvmTest :features:settings:ui:jvmTest :features:job-application-details:ui:jvmTest :apps:core:jvmTest :apps:android:compileDebugKotlin --console=plain
   mise run dev:detekt frontend
   mise run dev:konsist
   ```

### Manual Verification

1. Open the app, navigate `Applications -> Companies -> Scrape -> Companies` with **Return to Previous** selected — verify pressing hardware/toolbar back once returns to `Applications`.
2. Switch to **Always Add** in Settings, repeat `Companies -> Scrape -> Companies -> Scrape` — verify back unwinds each visit.
3. Open any Job Application Detail screen and tap the **Company Profile** card — verify it navigates to `CompanyDetailsScreen` for that company and back returns to the application detail screen.

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-29/031842_top-level-navigation-dedup-and-company-link.md` (kebab-case title)
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
