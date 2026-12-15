# Implementation Plan: Scrape Frontend Top-Level Destination, Full-Page History & Mobile Role Triage

**Status:** In Progress  
**Date:** 2026-12-02  
**Target:** `frontend`  
**Harness:** Antigravity  
**Model:** gemini-4-neon-high  
**Session:** 25e5b33c-33f3-405f-9c8b-94f3be407770  
**Depends On:** [`142800_scrape-top-level-destination-and-mobile-ui.md`](../../../../.agents/plans/2026-12-02/142800_scrape-top-level-destination-and-mobile-ui.md)  

---

## 1. Executive Summary & Goals

Implement the `Scrape` mobile-first Compose Multiplatform experience split cleanly across **`frontend/features/scrape`** (top-level feed + full-page history screen + launch bottom sheet) and **`frontend/features/scrape-result`** (focused role investigation destination), plus shared upgrades in **`core/navigation`**, **`core/widgets` (`FitTier` + `FitBadge` + `FitBadgeText`)**, **`features/ai-apply`**, **`apps/core`**, and **`apps/android/navgraph`**.

### Visual Assets & HTML Preview

- **Interactive HTML Concept Gallery:** [`142800_scrape-plan-preview.html`](./142800_scrape-plan-preview.html)

![Scrape Bottom Navigation Icon Comparison — Option A Explore (Default), Option B FindInPage, Option C Plagiarism](./142800_assets/scrape_icon_options.svg)

````carousel
![Scrape Feed with Plain-Text Source, 4-Line Stacked Cards, Top-Bar History Icon & Full-Surface Swipe Reveal](./142800_assets/scrape_mockup_feed_plain_source.jpg)
<!-- slide -->
![Launch New Scrape Sheet with >=48dp touch targets and whole-chip tap-to-dismiss role keywords](./142800_assets/scrape_mockup_launch_sheet.jpg)
<!-- slide -->
![Full-Page ScrapeHistoryRoute with top-right Date sort toggle, airy 3-line cards, Delete icon, AlertDialog speed bump, and 3-beat CRT collapse/slide-right/reflow animation](./142800_assets/scrape_mockup_history_screen.svg)
<!-- slide -->
![Scrape Result Investigation Screen with FitBadge, clickable Open Posting / Recruiters / Team Peers links, AI Fit Assessment, and Apply handoff](./142800_assets/scrape_mockup_detail_screen.jpg)
````

---

## 2. Architecture & Design Principles

### Module & Dependency Layout (`UI -> Domain <- Data`)

- `frontend/features/scrape/{domain,data,ui,module}` — Owns `ScrapeRoute`, `ScrapeHistoryRoute`, `SwipeRevealPostingCard`, `LaunchScrapeSheet`, and session caching/soft-delete orchestration.
- `frontend/features/scrape-result/{domain,data,ui,module}` — Owns `ScrapeResultRoute(postingId: String)`, `ScrapeResultScreen`, detail hydration, AI ranking, and status updates.
- Auto-registered via `registerProjectCollection("features", depth = 2)` in [`frontend/settings.gradle.kts`](../../../settings.gradle.kts) and cataloged in `gradle/local.versions.toml`.

### Resting Feed Card & Full-Surface Swipe Reveal Breakpoints

```text
Front Card Surface (Resting — 4-Line Vertical Stack, Large-Font Safe):
┌──────────────────────────────────────────────┐
│ Senior Software Engineer, Android            │  <- 1. Role: titleLarge (max 2 lines, ellipsis)
│ Duolingo  [NEW]                              │  <- 2. Employer: titleSmall + NEW badge (FlowRow wraps cleanly)
│ Pittsburgh, PA · Hybrid                      │  <- 3. Location: bodySmall (smaller than employer, wraps cleanly)
│ [Fit 91]                          Greenhouse │  <- 4. FitBadge (start) & plain-text Source (end, no pill/box) [ONE LINE via SpaceBetween FlowRow]
└──────────────────────────────────────────────┘

Action Surface Revealed on Swipe Left OR Swipe Right (front surface translates cleanly out of the clipped card; ZERO text compression):
┌──────────────────────────────────────────────┐
│ Principal Android Architect                  │  <- titleLarge semibold, max 2 lines, ellipsis
│ Stripe                                       │  <- titleSmall, FontWeight.Normal, muted
│                                              │
│   [ ➤ Apply (Primary) ]  [ 🔍 Investigate ]   │  <- Centered equal-width FlowRow buttons
│   [ ✦ Rank (Tertiary) ]  [ ⊘ Ignore (Err) ]   │     with uniform gaps & icons
└──────────────────────────────────────────────┘

Responsive Wrap Breakpoints Across Widths (Center-Aligned Rows, Equal Button Width >= Max Label Width):
- Wide / Tablet:   [  Apply  ] [Investigate] [  Rank  ] [ Ignore ]   (4x1 row)
- Medium Phone:    [  Apply  ] [Investigate] [  Rank  ]
                               [   Ignore  ]                         (3 + 1 centered)
- Compact Phone:   [  Apply  ] [Investigate]
                   [  Rank   ] [  Ignore   ]                         (2x2 grid)
- Narrow / Large:  [     Apply     ]
                   [  Investigate  ]
                   [     Rank      ]
                   [    Ignore     ]                                 (1x4 centered column)
```

### Full-Page `ScrapeHistoryRoute` Card Stack & CRT Removal Animation

```text
TopAppBar (TopBarActions.DetailWithCustomActions):
  [ ← Back ]                Scrape History                 [ Date ↓ ]

History Card (Airy 3-Line Stack):
┌───────────────────────────────────────────────────────────┐
│ Dec 2, 2026 · 2:15 PM   [Viewing]           ( 🗑 Delete ) │  <- 1. Timestamp + state + 48dp Delete icon
│ 8 portals                                                 │  <- 2. Middle row: # of portals (no posting line)
│ 248 discovered  ·  12 High  |  44 Medium  |  192 Low      │  <- 3. Bottom row (FlowRow): # discovered · FitBadgeText tiers
└───────────────────────────────────────────────────────────┘
                     ^Primary     ^Tertiary    ^Error (muted " | " dividers)

Confirmed Delete Animation (after AlertDialog speed bump):
  Beat 1 (~180ms): Vertical TV-off collapse -> flat center line  (scaleY: 1f -> 0.06f, TransformOrigin.Center)
  Beat 2 (~200ms): Slide collapsed line out right               (translationX: 0f -> +width, alpha: 1f -> 0f)
  Beat 3 (~220ms): Remaining cards slide together to fill gap   (Modifier.animateItem() / shrinkVertically())
```

### Konsist & Design-System Invariants

- All `ui` modules depend on `projects.core.widgets` (never directly on `projects.core.designSystem` in `build.gradle.kts`).
- Zero hardcoded `.dp` literals (`MaterialTheme.spacing.*`, `iconSizes.*`, `componentSizes.*`); zero `Color(...)` calls outside `core/design-system`.
- Indexed string format specifiers only (`%1$s`, `%1$d`).
- All `public` declarations require explicit visibility + KDoc and MUST NOT contain infrastructure tool names (`Firestore`, `Firebase`, `Ktor`, `Room`, `GCS`).
- All `*DataSource` interfaces/impls inside `features/*` are `internal`; `internal` `*Impl` classes live in `.impl` packages.
- Every Single-Abstract-Method interface is `fun interface` with `operator fun invoke(...)`.
- Every interactive UI composable accepts `modifier: Modifier = Modifier` as its first optional parameter.

---

## 3. Proposed Changes & Implementation Steps

### Phase 0.5: Shared UI Contracts, Split Screens & Deterministic `@Preview` Suite

Goal: Build and visually inspect real Jetpack Compose renders (`@Preview` + `mise run frontend:navgraph`) backed by deterministic fixture stubs before wiring live HTTP data sources.

#### 3.1 `frontend/core/navigation`

- [`TopLevelDestination.kt`](../../../core/navigation/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/navigation/TopLevelDestination.kt): Add `Scrape` entry and map `"TOP_LEVEL_DESTINATION_SCRAPE", "SCRAPE" -> Scrape`.
- [`TopBarAction.kt`](../../../core/navigation/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/navigation/TopBarAction.kt): Add `public val TopLevelWithCustomActions: TopBarActions = TopBarActions(showSettingsIcon = true, showBackButton = false, hasCustomActions = true)`.
- [`NavigationIds.kt`](../../../core/navigation/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/navigation/NavigationIds.kt): Add `@JvmInline public value class ScrapePostingId(public val value: String)`.
- [`AppNavigator.kt`](../../../core/navigation/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/navigation/AppNavigator.kt): Add `navigateToScrapeHistory()`, `navigateToScrapeResult(postingId: ScrapePostingId)`, and `navigateToApply(initialUrl: String = "", initialCompany: String = "", initialRole: String = "", initialDescription: String = "")`.

#### 3.2 `frontend/core/widgets` — [`FitBadge.kt`](../../../core/widgets/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/widgets/FitBadge.kt)

- Introduce `public enum class FitTier` (`Primary` `>= 85`, `Secondary` `70..84`, `Tertiary` `55..69`, `Error` `<= 54`) + `FitTier.fromScore(score: Int)` helper.
- Update `FitBadge(score: Int, ...)` to use M3 container/onContainer prominence pairs:
  - `Primary`: `colorScheme.primary` / `onPrimary`
  - `Secondary`: `colorScheme.secondaryContainer` / `onSecondaryContainer`
  - `Tertiary`: `colorScheme.tertiaryContainer` / `onTertiaryContainer`
  - `Error`: `colorScheme.errorContainer` / `onErrorContainer`
- Add `public fun FitBadgeText(tier: FitTier, text: String, modifier: Modifier = Modifier, ...)` and `public fun FitBadgeText(score: Int, ...)` rendering borderless color-coordinated inline text (`colorScheme.primary`, `secondary`, `tertiary`, `error`).

#### 3.3 `frontend/features/scrape/{domain,data,ui,module}`

- **`domain`:**
  - Models: `ScrapeSessionSummary` (`sessionId`, `createdAtIso`, `isImported`, `portalCount`, `discoveredCount`, `highFitCount`, `mediumFitCount`, `lowFitCount`), `ScrapedPostingCard`, `ScrapePortalInfo`, `ScrapeFilterState`, `ScrapeDateSortOrder` (`NEWEST_FIRST`, `OLDEST_FIRST`), `ScrapeLaunchConfig`.
  - `ScrapeRepository` interface + SAM UseCases (`GetScrapeSessionsUseCase`, `GetSessionPostingsUseCase`, `LaunchScrapeUseCase`, `ArchiveScrapeSessionUseCase`, `UpdatePostingStatusUseCase`, `RankPostingUseCase`).
- **`data` (Phase 0.5 Fixture Stub → Phase 1 Network):**
  - Phase 0.5 provides `internal interface ScrapeDataSource` backed by a fixture `StubScrapeDataSourceImpl` in `.impl` returning representative sessions (including imported runs) and varied-score postings (`91`, `76`, `61`, `48`) so `@Preview` and Android debug runs work without network blocking.
- **`ui`:**
  - Navigation keys: `ScrapeRoute : JobApplicationsTrackerNavKey` (`TopBarActions.TopLevelWithCustomActions`) and `ScrapeHistoryRoute : JobApplicationsTrackerNavKey` (`TopBarActions.DetailWithCustomActions`), registered via `ScrapeEntryRegistry`.
  - `ScrapeScreen`: Contributes `History` icon button (`Icons.Filled.History`, `>=48dp`) to `LocalTopBarActionsSlot` and active session summary to `LocalTopBarTitleSummarySlot`; renders `ScrapeSessionSummaryStrip` (`+ New Scrape`), horizontal `ScrapeFilterBar`, and `LazyColumn` of `SwipeRevealPostingCard`s.
  - `SwipeRevealPostingCard`: Clipped rounded container hosting full-width `ActionSurface` behind symmetric 3-detent `AnchoredDraggableState` (`SwipedStart`, `Resting`, `SwipedEnd` — NO full-dismiss).
    - Resting surface strictly follows 4-line stack: Role (`titleLarge`, max 2 lines) → Employer (`titleSmall`, lighter weight) + `NEW` pill (`FlowRow`) → Location (`bodySmall`) → `FitBadge` (start) + plain-text `Source` (`labelMedium`, `onSurfaceVariant`, zero pill/border) in `FlowRow(fillMaxWidth(), SpaceBetween)`.
    - Action surface displays full `titleLarge` title (max 2 lines) + normal-weight `titleSmall` company + centered `FlowRow` of 4 equal-width M3 icon buttons (`Apply` [Primary], `Investigate` [Secondary], `Rank` [Tertiary], `Ignore` [Error]).
  - `ScrapeHistoryScreen`: Populates `LocalTopBarActionsSlot` with **Date-only sort toggle** (`Date ↓` / `Date ↑`); renders airy 3-row cards (`Timestamp + Viewing/Imported + >=48dp Delete` → `# portals` → `# discovered · FitBadgeText High | Medium | Low`); shows `DeleteScrapeConfirmDialog` speed bump; executes `CrtDismissibleHistoryCard` (`Animatable` `scaleY` 1→0.06 TV-off collapse, then `translationX` slide right + alpha fade, then `Modifier.animateItem()` reflow) and invokes `ArchiveScrapeSessionUseCase`.
  - `LaunchScrapeSheet`: `ModalBottomSheet` with `>=48dp` interactive touch targets (`minimumInteractiveComponentSize()`) and whole-chip tap-to-dismiss on role keyword `InputChip`s (`"Tap any chip to remove"`).
- **`ScrapePreviews.kt` (Android Preview Suite):**
  - `ScrapeFeedLightPreview`, `ScrapeFeedDarkPreview`
  - `ScrapeFeedLargeFontPreview` (`fontScale = 1.5f` and `fontScale = 2.0f`)
  - `SwipeActionSurfaceFlowPreview` (`4×1`, `3+1 centered`, `2×2`, `1×4`)
  - `FitBadgeProminencePreview` (both `FitBadge` pills & `FitBadgeText` samples, light & dark)
  - `ScrapeHistoryScreenPreview` (Light & Dark), `ScrapeHistoryDeleteDialogPreview`, `LaunchScrapeSheetPreview`, `ScrapeFeedEmptyPreview`, `ScrapeExpandedTwoPanePreview`

#### 3.4 `frontend/features/scrape-result/{domain,data,ui,module}`

- **`domain` & `data`:** `ScrapePostingDetail` model, `ScrapeResultRepository`, SAM UseCases (`GetScrapePostingDetailUseCase`, `RankScrapePostingUseCase`, `UpdateScrapePostingStatusUseCase`), and Phase 0.5 fixture `StubScrapeResultDataSourceImpl`.
- **`ui`:** `ScrapeResultRoute(public val postingId: String) : JobApplicationsTrackerNavKey` (`TopBarActions.Detail`), `ScrapeResultScreen` with `FitBadge`, clickable `Open Posting ↗` / `Recruiters ↗` / `Team Peers ↗` (`Modifier.clickableUrl`), AI Fit Assessment card, skill `AssistChip`s, stripped JD body, and `Ignore` / `AI Rank` / `Apply` bar + `ScrapeResultPreviews.kt`.

#### 3.5 `frontend/apps/core` & `frontend/apps/android/navgraph`

- [`AppScaffold.kt`](../../../apps/core/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/app/core/ui/AppScaffold.kt): Insert `TopLevelDestination.Scrape` (`Icons.Filled.Explore` / `Icons.Outlined.Explore`) into 4-tab nav bar/rail between `Companies` and `Apply`; wire `ScrapeRoute`, `ScrapeHistoryRoute`, and `ScrapeResultRoute` into `App.kt`, `AppDI.kt`, `AppNavigatorImpl.kt`, and `apps/core/composeResources/values/strings.xml`.
- `apps/android/navgraph`: Register `ScrapeKey`, `ScrapeHistoryKey`, and `ScrapeResultKey` in `AppNavKeys.kt` and `@NavDestination` / `@NavPreview` in `AppNavScreens.kt`.

### Phase 1: Backend MVP Wiring & `AiApplyRoute` Prefill Handoff

1. **Swap Fixture Stubs to Network Implementations:**
   - Implement `NetworkScrapeDataSourceImpl` and `NetworkScrapeResultDataSourceImpl` using injected `HttpClient` (`RemoteNetworkConfig.baseUrl` + `X-Api-Key`) backed by Ktor `MockEngine` unit tests:
     - `GET /skills`
     - `GET /scrape/sessions?limit=30`
     - `GET /scrape/sessions/{sessionId}`
     - `POST /jobs/scrape`
     - `DELETE /scrape/sessions/{sessionId}`
     - `GET /scrape/postings/{postingId}`
     - `POST /scrape/postings/{postingId}/detail`
     - `POST /scrape/postings/{postingId}/rank`
     - `PATCH /scrape/postings/{postingId}/status`
2. **`Apply` Handoff into Existing [`AiApplyNavigation.kt`](../../../features/ai-apply/ui/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/aiapply/ui/AiApplyNavigation.kt):**
   - Upgrade `AiApplyRoute` from `data object` to `@Serializable public data class AiApplyRoute(val initialUrl: String = "", val initialCompany: String = "", val initialRole: String = "", val initialDescription: String = "") : JobApplicationsTrackerNavKey`.
   - Update `AppScaffold.kt` checks (`currentDestination is AiApplyRoute`), add `ApplyAssistantUiIntent.PrefillFromScrape` + `LaunchedEffect` in `AiApplyScreen.kt`, and update `AppNavigator.navigateToApply(...)`.

---

## 4. Verification Plan & Testing Checklist

### Phase 0.5 Checks & Visual Review Gate

- [x] `./gradlew -p frontend :core:widgets:jvmTest :core:navigation:jvmTest`
- [x] `./gradlew -p frontend :apps:android:compileDebugKotlin :apps:desktop:compileKotlin`
- [ ] `mise run frontend:navgraph` (not rerun because the export script overwrites existing generated navigation artifacts)
- [x] User approved visual review of the `@Preview` suite (`ScrapeFeedLargeFontPreview`, `SwipeActionSurfaceFlowPreview`, `FitBadgeProminencePreview`, `ScrapeHistoryScreenPreview`, `LaunchScrapeSheetPreview`)

### Phase 1 Automated Checks

- [x] `./gradlew -p frontend :features:scrape:domain:jvmTest :features:scrape:data:jvmTest :features:scrape:ui:jvmTest :features:scrape:module:jvmTest`
- [x] `./gradlew -p frontend :features:scrape-result:domain:jvmTest :features:scrape-result:data:jvmTest :features:scrape-result:ui:jvmTest :features:scrape-result:module:jvmTest`
- [x] `./gradlew -p frontend :features:ai-apply:ui:jvmTest :apps:android:compileDebugKotlin :apps:desktop:compileKotlin`
- [x] `mise run dev:detekt`
- [x] `mise run dev:konsist`
- [x] `mise run dev:guards`

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-02/142800_scrape-mobile-ui-and-navigation.md` with companion visual assets in `./142800_assets/` and `./142800_scrape-plan-preview.html`
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized (`Draft / Proposed`)
- [x] Complete Phase 0.5 UI & `@Preview` visual sign-off (user approved)
- [x] Complete Phase 1 Ktor & `AiApplyRoute` integration + automated verification gates
- [ ] Run `mise run frontend:navgraph` (skipped because it overwrites existing generated navigation artifacts)
- [ ] Complete live Firestore/Cloud Run deployment and end-to-end smoke verification (blocked pending required Firestore-rules review)
- [ ] Synchronize Status to `Completed` and finalize root commit (`feat(frontend,backend,records): scrape top-level destination and mobile ui`) + push
