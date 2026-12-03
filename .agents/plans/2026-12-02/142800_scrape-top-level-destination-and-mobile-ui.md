# Implementation Plan: `Scrape` Top-Level Destination, Soft-Delete History & Mobile Role Triage

**Status:** Draft / Proposed  
**Date:** 2026-12-02  
**Target:** `records`, `backend`, `firestore.rules`, and `frontend` (cross-subsystem)  
**Harness:** Antigravity  
**Session:** 25e5b33c-33f3-405f-9c8b-94f3be407770  
**Depends On:** [`011500_records-skill-contracts-and-on-the-fly-jar-framework.md`](./011500_records-skill-contracts-and-on-the-fly-jar-framework.md), [`011501_backend-skill-offloading-and-cached-scrape-apis.md`](./011501_backend-skill-offloading-and-cached-scrape-apis.md), [`011502_migrate-search-skills-to-kotlin-and-retire-bun.md`](./011502_migrate-search-skills-to-kotlin-and-retire-bun.md)  

---

## 1. Executive Summary & Goals

Add a new **`Scrape`** `TopLevelDestination` to the Material 3 navigation bar (mobile) and navigation rail (tablet/desktop), build a modular Compose Multiplatform mobile triage experience across [`frontend/.agents/plans/2026-12-02/142800_scrape-mobile-ui-and-navigation.md`](../../../frontend/.agents/plans/2026-12-02/142800_scrape-mobile-ui-and-navigation.md) (`features/scrape` and `features/scrape-result`), and extend `records` + `backend` + `firestore.rules` with notification destination contracts and soft-delete scrape archival into Firestore trash.

### Visual Concept Gallery & Mockups

- **Interactive HTML Concept Gallery:** [`142800_scrape-plan-preview.html`](../../../frontend/.agents/plans/2026-12-02/142800_scrape-plan-preview.html)
- **Navigation Icon Candidates (`Explore` Default vs `FindInPage` vs `Plagiarism`):**

![Scrape Bottom Navigation Icon Comparison — Option A Explore (Default), Option B FindInPage, Option C Plagiarism](../../../frontend/.agents/plans/2026-12-02/142800_assets/scrape_icon_options.svg)

````carousel
![Scrape Feed with Plain-Text Source, 4-Line Stacked Cards, Top-Bar History Icon & Full-Surface Swipe Reveal](../../../frontend/.agents/plans/2026-12-02/142800_assets/scrape_mockup_feed_plain_source.jpg)
<!-- slide -->
![Launch New Scrape Sheet with >=48dp touch targets and whole-chip tap-to-dismiss role keywords](../../../frontend/.agents/plans/2026-12-02/142800_assets/scrape_mockup_launch_sheet.jpg)
<!-- slide -->
![Full-Page ScrapeHistoryRoute with top-right Date sort toggle, airy 3-line cards, Delete icon, AlertDialog speed bump, and 3-beat CRT collapse/slide-right/reflow animation](../../../frontend/.agents/plans/2026-12-02/142800_assets/scrape_mockup_history_screen.svg)
<!-- slide -->
![Scrape Result Investigation Screen with FitBadge, clickable Open Posting / Recruiters / Team Peers links, AI Fit Assessment, and Apply handoff](../../../frontend/.agents/plans/2026-12-02/142800_assets/scrape_mockup_detail_screen.jpg)
````

### Key Outcomes

1. **Top-Level Navigation Entry:** Register `TOP_LEVEL_DESTINATION_SCRAPE` across `records/proto` and `frontend/core/navigation` in 4-tab order `Applications` → `Companies` → **`Scrape`** → `Apply` (default icon Option A: `Icons.Filled.Explore` / `Icons.Outlined.Explore`).
2. **Modular Mobile Triage (`features/scrape` + `features/scrape-result`):**
   - Cached feed with 4-line stacked resting cards (Role 2-line max → Employer + `NEW` → smaller Location → start `FitBadge` + plain-text `Source` on one line), large-font wrapping via `FlowRow`, and symmetric full-surface swipe-to-reveal Action Surface (`Apply`, `Investigate`, `Rank`, `Ignore`).
   - Full-page `ScrapeHistoryRoute` opened from the top-right `History` toolbar icon (`LocalTopBarActionsSlot`), featuring a top-right Date-only sort toggle (`Date ↓` / `Date ↑`), airy 3-line cards (`# portals` + `# discovered · # High | # Medium | # Low` using `FitBadgeText`), and Delete with confirmation `AlertDialog` + 3-beat CRT removal animation.
   - `ScrapeResultRoute(postingId)` for on-demand detail hydration, link inspection, AI ranking, and direct handoff into existing `AiApplyRoute`.
3. **Soft-Delete Trash Archive:** Add `DELETE /scrape/sessions/{sessionId}` in `backend/service` to atomically move deleted sessions from `scrape-sessions/{sessionId}` into Firestore **`scrapes/trash/sessions/{sessionId}`** with `deletedAt` and `purgeAfter` (`+30 days`), accompanied by `firestore.rules` rules via `firestore-rules-author`.
4. **Phased Execution (`Phase 0.5` → `Phase 1`):** Build and visually review real Jetpack Compose `@Preview` renders before wiring Cloud Run MVP endpoints and deploying backend updates.

---

## 2. Architecture & Design Principles

```mermaid
flowchart LR
    Proto["records/proto\nTOP_LEVEL_DESTINATION_SCRAPE"] --> CoreNav["frontend/core/navigation\nTopLevelDestination.Scrape\nScrapePostingId"]
    CoreNav --> AppScaffold["frontend/apps/core\nAppScaffold + App.kt"]
    CoreWidgets["frontend/core/widgets\nFitTier + FitBadge + FitBadgeText"] --> ScrapeMod["features/scrape\nScrapeRoute + ScrapeHistoryRoute"]
    CoreWidgets --> ScrapeResultMod["features/scrape-result\nScrapeResultRoute(postingId)"]
    AppScaffold --> ScrapeMod
    AppScaffold --> ScrapeResultMod
    ScrapeMod -->|"History icon (top-right)"| ScrapeHistory["ScrapeHistoryRoute\n(Date Sort + CRT Delete)"]
    ScrapeMod -->|Card Tap / Investigate| ScrapeResultMod
    ScrapeMod -->|Apply on Action Surface| AiApply["features/ai-apply\nAiApplyRoute(url, company, role, desc)"]
    ScrapeResultMod -->|Apply Button| AiApply
    ScrapeMod -.->|"Phase 1 Ktor\nGET/POST/DELETE /scrape/*"| CloudRun["Cloud Run Backend\nbackend/service"]
    ScrapeResultMod -.->|"Phase 1 Ktor\nGET/POST/PATCH /scrape/postings/*"| CloudRun
    CloudRun -->|Archive on Delete| Trash["Firestore\nscrapes/trash/sessions/{sessionId}"]
```

### Aligned Design & Subsystem Decisions

1. **Navigation Icon & Tab Order:** Default **Option A (`Icons.Filled.Explore` / `Icons.Outlined.Explore`)**; 4-tab order `Applications` → `Companies` → **`Scrape`** → `Apply`. (`FindInPage` and `Plagiarism` remain visual alternatives in `scrape_icon_options.svg`.)
2. **Tiered `FitBadge` & `FitBadgeText` (`core/widgets/FitBadge.kt`):**
   - Extract shared `public enum class FitTier`: **`Primary`** (`>= 85`), **`Secondary`** (`70..84`), **`Tertiary`** (`55..69`), **`Error`** (`<= 54`).
   - `FitBadge` renders Material 3 semantic container pills; `FitBadgeText` renders borderless inline color-coordinated text (`colorScheme.primary`, `secondary`, `tertiary`, `error`) used on `ScrapeHistoryRoute` breakdown lines (`# High` → `Primary`, `# Medium` → `Tertiary`, `# Low` → `Error`).
3. **4-Line Resting Card + Full-Surface Symmetric Swipe Reveal:**
   - Resting cards strictly stack Role (`titleLarge`, max 2 lines) → Employer + `NEW` (`FlowRow`) → Location (`bodySmall`) → `FitBadge` (start) + plain-text `Source` (end, zero pill/border) in a `SpaceBetween` `FlowRow` so every line holds cleanly under large `fontScale`.
   - Swiping left OR right symmetrically slides the front surface cleanly aside inside a clipped card container (no full swipe-to-dismiss, zero text compression) to expose the full-width Action Surface (`titleLarge` title + `titleSmall` normal-weight company + 4 equal-width centered M3 buttons with icons: `Apply` [Primary], `Investigate` [Secondary], `Rank` [Tertiary], `Ignore` [Error], wrapping `4×1` → `3+1 centered` → `2×2` → `1×4`).
4. **Full-Page `ScrapeHistoryRoute`, Top-Right Controls & CRT Soft-Delete:**
   - `ScrapeRoute` top bar hosts **`History`** (`Icons.Filled.History` via `LocalTopBarActionsSlot`, `TopBarActions.TopLevelWithCustomActions`) next to app **`Settings`**, plus active session summary in `LocalTopBarTitleSummarySlot`.
   - `ScrapeHistoryRoute` (`TopBarActions.DetailWithCustomActions`) provides back navigation and a top-right **Date-only sort toggle** (`Date ↓` / `Date ↑` — no other sort criteria).
   - History cards drop query/posting noise and display an airy 3-line stack (`Timestamp + Viewing/Imported + ≥48dp Delete icon` → `# portals` → `# discovered · # High | # Medium | # Low` via `FitBadgeText` in `FlowRow`).
   - Tapping Delete opens an **`AlertDialog` speed bump**; confirming triggers a 3-beat **CRT vertical collapse (`scaleY` 1→0.06) → slide right (`translationX` + fade) → remaining cards reflow (`Modifier.animateItem()`)** and archives the session on the backend.
5. **Firestore Trash Path & Retention Metadata:**
   - Because Firestore paths alternate collection/document segments, archived sessions are stored at **`scrapes/trash/sessions/{sessionId}`** (collection `scrapes` → doc `trash` → subcollection `sessions` → doc `{sessionId}`) with `deletedAt` and `purgeAfter = deletedAt + 30 days`. Automated 30-day purging is deferred to a dedicated follow-up cleanup job once trash semantics are verified.
6. **`LaunchScrapeSheet` Touch Targets & Keyword Iteration Boundary:**
   - Every control (`InputChip`, `FilterChip`, `Switch`, `Slider`, icon buttons) enforces `>=48dp` minimum touch targets; role keyword chips are tappable anywhere on the chip to dismiss. Broader role-keyword discovery/preset UX is explicitly tracked as a follow-up iteration after Phase 0.5 + Phase 1.
7. **Direct `Apply` Handoff:** Tapping `Apply` navigates straight into existing `AiApplyRoute` pre-populated with `initialUrl`, `initialCompany`, `initialRole`, and `initialDescription`.
8. **Repository Invariants:** KMP clean architecture (`domain` / `data` / `ui` / `module`), 2-space indentation, explicit `public` modifiers + KDocs on public APIs (zero tool names like `Firestore`/`Ktor` in public contracts), SAM `fun interface` UseCases with `operator fun invoke`, `internal` DataSources in `.impl` packages, and indexed string format specifiers (`%1$s`, `%1$d`).

---

## 3. Proposed Changes & Implementation Steps

### Phase 0.5: Shared Contracts, Visual UI Shell & Deterministic `@Preview` Gate

1. **`records/proto`:**
   - Edit [`records/proto/src/main/proto/tracker/notification.proto`](../../../records/proto/src/main/proto/tracker/notification.proto) to add `TOP_LEVEL_DESTINATION_SCRAPE = 6;`.
2. **Version Catalog ([`gradle/local.versions.toml`](../../../gradle/local.versions.toml)):**
   - Register `frontend-features-scrape-{domain,data,ui,module}` and `frontend-features-scrape-result-{domain,data,ui,module}` in `[libraries]`, `frontend`, and `frontend-features` bundles.
3. **Frontend Visual Implementation & `@Preview` Suite:**
   - Execute Phase 0.5 detailed in [`142800_scrape-mobile-ui-and-navigation.md`](../../../frontend/.agents/plans/2026-12-02/142800_scrape-mobile-ui-and-navigation.md):
     - `frontend/core/navigation`: `TopLevelDestination.Scrape`, `TopBarActions.TopLevelWithCustomActions`, `ScrapePostingId`, `AppNavigator.navigateToScrapeHistory()` / `navigateToScrapeResult()`.
     - `frontend/core/widgets/FitBadge.kt`: `FitTier`, updated `FitBadge`, new `FitBadgeText`.
     - `frontend/features/scrape/*`: `ScrapeRoute`, `ScrapeHistoryRoute` (Date sort + `AlertDialog` speed bump + 3-beat CRT collapse/slide-right/reflow animation + `FitBadgeText` breakdown), `SwipeRevealPostingCard`, `LaunchScrapeSheet`.
     - `frontend/features/scrape-result/*`: `ScrapeResultRoute(postingId)` investigation UI.
     - `frontend/apps/core` + `frontend/apps/android/navgraph`: Scaffold wiring + `@NavDestination` / `@NavPreview` keys.
     - Fixture-backed preview stubs so all `@Preview` renders & `mise run frontend:navgraph` can be reviewed visually before Phase 1.

### Phase 1: Backend Soft-Delete Archive, `firestore.rules` & Frontend Ktor MVP Integration

1. **Backend Soft-Delete API (`backend/service`):**
   - Update [`ScrapeCacheRepository.kt`](../../../backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/ScrapeCacheRepository.kt) (`ScrapeCacheRepository` + `FirestoreScrapeCacheRepository`): add `archiveSessionToTrash(sessionId: String): Boolean` (reads `scrape-sessions/{sessionId}`, writes copy + `deletedAt` + `purgeAfter = deletedAt + 30d` to `scrapes/trash/sessions/{sessionId}`, deletes `scrape-sessions/{sessionId}`, updates cache; returns `false` if session not found).
   - Update [`ScrapingRoutes.kt`](../../../backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/ScrapingRoutes.kt): add `DELETE /scrape/sessions/{sessionId}` returning `200 OK` (archived payload metadata) or `404 Not Found`.
   - Extend [`SkillAndScrapeRoutesTest.kt`](../../../backend/service/src/test/kotlin/dev/fnc314/aijobtracker/backend/routes/SkillAndScrapeRoutesTest.kt) with `DELETE /scrape/sessions/{sessionId}` + archive removal coverage.
2. **Firestore Security Rules ([`firestore.rules`](../../../firestore.rules)):**
   - **Mandatory Delegation:** Delegate authoring rules for `match /scrapes/trash/sessions/{sessionId}` (single-user candidate auth, timestamp validation for `deletedAt` / `purgeAfter`) to the `firestore-rules-author` subagent, then run `firebase deploy --only firestore:rules`.
3. **Frontend Live Data Wiring & `AiApplyRoute` Prefill Handoff:**
   - Complete Phase 1 in [`142800_scrape-mobile-ui-and-navigation.md`](../../../frontend/.agents/plans/2026-12-02/142800_scrape-mobile-ui-and-navigation.md): wire Ktor `NetworkScrapeDataSourceImpl` (`/skills`, `/jobs/scrape`, `/scrape/sessions`, `DELETE /scrape/sessions/{sessionId}`) and `NetworkScrapeResultDataSourceImpl` (`/scrape/postings/{id}/*`), upgrade `AiApplyRoute` for prefill from scraped postings, and verify end-to-end against Cloud Run (`dev-fnc314-ai-job-tracker-backend`).
4. **Cloud Run Deployment:**
   - Build & deploy updated `backend/service` container image with `DELETE /scrape/sessions/{sessionId}` to Cloud Run before live mobile smoke verification.

---

## 4. Verification Plan & Testing Checklist

### Automated Verification

- [ ] `./gradlew -p records :proto:jar :parser:test`
- [ ] `./gradlew -p backend :service:test` (including `DELETE /scrape/sessions/{sessionId}` and `scrapes/trash/sessions/{sessionId}` archival tests)
- [ ] `./gradlew -p frontend :core:widgets:jvmTest :core:navigation:jvmTest`
- [ ] `./gradlew -p frontend :features:scrape:domain:jvmTest :features:scrape:data:jvmTest :features:scrape:ui:jvmTest :features:scrape:module:jvmTest`
- [ ] `./gradlew -p frontend :features:scrape-result:domain:jvmTest :features:scrape-result:data:jvmTest :features:scrape-result:ui:jvmTest :features:scrape-result:module:jvmTest`
- [ ] `./gradlew -p frontend :features:ai-apply:ui:jvmTest :apps:android:compileDebugKotlin :apps:desktop:compileKotlin`
- [ ] `mise run dev:detekt`
- [ ] `mise run dev:konsist`
- [ ] `mise run dev:guards`

### Visual & End-to-End Verification

- [ ] **Phase 0.5 Gate:** Render Compose `@Preview` suite (`ScrapeFeedLightPreview`, `ScrapeFeedDarkPreview`, `ScrapeFeedLargeFontPreview` at `1.5f`/`2.0f`, `SwipeActionSurfaceFlowPreview`, `FitBadgeProminencePreview`, `ScrapeHistoryScreenPreview`, `ScrapeHistoryDeleteDialogPreview`, `LaunchScrapeSheetPreview`) + `mise run frontend:navgraph` for visual sign-off before Phase 1.
- [ ] **Phase 1 Gate:** Deploy Firestore rules + Cloud Run service and smoke-test cached session browsing, Date sort toggle, soft-delete CRT animation -> `scrapes/trash/sessions/{id}`, detail loading, AI ranking, and pre-filled `AiApplyRoute` handoff.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-02/142800_scrape-top-level-destination-and-mobile-ui.md` (and frontend plan at `frontend/.agents/plans/2026-12-02/142800_scrape-mobile-ui-and-navigation.md`)
- [x] Registry `README.md` row added / status synchronized (`Draft / Proposed`)
- [x] Phase 0.5 UI implementation completed; targeted JVM tests, Android debug Kotlin compilation, desktop Kotlin compilation, navigation inference, and Detekt passed
- [ ] Android Studio visual review of the Phase 0.5 Compose `@Preview` suite and sign-off (pending user investigation)
- [ ] Run remaining records/proto tests, Konsist, and guards (not yet verified)
- [ ] Phase 1 implementation + Cloud Run / Firestore rules deployment (not started)
- [ ] Synchronize Status to `Completed` across both plans and `README.md` registries
- [ ] Craft a single commit of all changed files with a message derived from the plan filename: `feat(frontend,backend,records): scrape top-level destination and mobile ui`
- [ ] Push `git push origin main`
