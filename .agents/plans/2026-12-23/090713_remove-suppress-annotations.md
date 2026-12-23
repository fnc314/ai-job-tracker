# Implementation Plan: Remove `@Suppress` Annotations & Fix Integration Points

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini  
**Session:** 11dbcf41-3359-48f6-b298-6342024423a5  

---

## 1. Executive Summary & Goals

Audit and eliminate all **36** `@Suppress` / `@file:Suppress` annotations across the repository by fixing their underlying code, API, and integration points rather than silencing compiler or linter diagnostics:

| Category | Count | Scope | Resolution |
| :--- | :---: | :--- | :--- |
| `@file:Suppress("NoUnitReturn")` | 29 | 28 files in `backend/`, 1 in `records/parser/` | Remove `@file:Suppress("NoUnitReturn")`; remove redundant `: Unit` on block-body functions or convert `: Unit = ...` expression bodies to `{ ... }` blocks |
| `@Suppress("UNUSED_PARAMETER")` | 1 | `frontend/apps/cli/.../ScrapeReviewService.kt` | Remove dead legacy parameters (`jsonFile`, `htmlFile`, `rewriteFiles`) from `updatePostings(...)` and update its 3 callers |
| `@Suppress("DEPRECATION")` | 1 | `backend/service/.../NotificationDispatchService.kt` | Migrate `Message.builder().setToken(token)` + `send(message)` to `MulticastMessage.builder().addToken(token)...build()` + `sendEachForMulticast(message)` |
| `@file:Suppress("UnstableApiUsage")` | 5 | `settings.gradle.kts` & `gradle/tools/` | Remove where no longer needed; retain/document only if Gradle still emits an incubating-API warning |

---

## 2. Architecture & Design Principles

- **Fix the root cause, not the symptom:** Every `@Suppress` either hides a style/API mismatch (`NoUnitReturn`, `UNUSED_PARAMETER`), a deprecated SDK call (`setToken`), or an incubating Gradle API (`UnstableApiUsage`).
- **Explicit API & Detekt compliance:** Removing `: Unit` on block-body functions and converting `: Unit = ...` expression bodies to block bodies satisfies both Kotlin `explicitApi()` and Detekt/ktlint `NoUnitReturn`.
- **Clean caller contracts:** Removing unused legacy parameters from `ScrapeReviewService.updatePostings` simplifies the public API and removes dead arguments from callers.

---

## 3. Proposed Changes & Implementation Steps

### Category 1: Remove `@file:Suppress("NoUnitReturn")` (29 files)

Remove `@file:Suppress("NoUnitReturn")` from all 29 files and fix any `: Unit` return types flagged by `mise run dev:detekt`:

- `records/parser/src/main/kotlin/dev/fnc314/aijobtracker/records/parser/SkillId.kt`
- `backend/job-post/ranking/src/main/kotlin/dev/fnc314/aijobtracker/backend/ranking/LocationScoring.kt`
- `backend/job-post/ranking/src/main/kotlin/dev/fnc314/aijobtracker/backend/ranking/ScoringWeights.kt`
- `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/BackendService.kt`
- `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/Main.kt`
- `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/*.kt` (11 route files)
- `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/ScrapeCacheRepository.kt`
- `backend/skills/search/core/src/main/kotlin/dev/fnc314/aijobtracker/backend/skills/search/core/PortalSearchCliApp.kt`
- `backend/skills/search/*/src/main/kotlin/**/Main.kt` (12 search skill entrypoints)

---

### Category 2: Remove `@Suppress("UNUSED_PARAMETER")` (1 file + 3 callers)

#### [MODIFY] [ScrapeReviewService.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/apps/cli/src/main/kotlin/dev/fnc314/aijobtracker/frontend/cli/scrape/ScrapeReviewService.kt)

- Remove `@Suppress("UNUSED_PARAMETER")` and the 3 unused legacy parameters (`jsonFile`, `htmlFile`, `rewriteFiles`) from `updatePostings(...)` and its KDoc:

  ```kotlin
  public fun updatePostings(
    items: List<ScrapeReviewUpdateItem>,
  ): ScrapeReviewUpdateResponse
  ```

- Update callers:
  - [ScrapeCommand.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/apps/cli/src/main/kotlin/dev/fnc314/aijobtracker/frontend/cli/commands/ScrapeCommand.kt#L224)
  - [ScrapeReviewServer.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/apps/cli/src/main/kotlin/dev/fnc314/aijobtracker/frontend/cli/scrape/ScrapeReviewServer.kt#L120)
  - [ScrapeReviewServiceTest.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/apps/cli/src/test/kotlin/dev/fnc314/aijobtracker/frontend/cli/scrape/ScrapeReviewServiceTest.kt#L254)

---

### Category 3: Remove `@Suppress("DEPRECATION")` (1 file)

#### [MODIFY] [NotificationDispatchService.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/NotificationDispatchService.kt)

- Replace `Message.builder().setToken(token)` + `firebaseMessaging.send(message)` with `MulticastMessage.builder().addToken(token)...build()` + `firebaseMessaging.sendEachForMulticast(message)` (checking `response.successCount > 0`), and remove `@Suppress("DEPRECATION")`.

---

### Category 4: Audit `@file:Suppress("UnstableApiUsage")` (5 Gradle files)

- `settings.gradle.kts`
- `gradle/tools/plugins-docs/settings.gradle.kts`
- `gradle/tools/plugins-projects/settings.gradle.kts`
- `gradle/tools/plugins-settings/settings.gradle.kts`
- `gradle/tools/plugins-settings/src/main/kotlin/dev/fnc314/aijobtracker/gradletools/settings/RepositorySettingsPlugin.kt`

Remove `@file:Suppress("UnstableApiUsage")` from each file that compiles without incubating-API warnings, and document any remaining Gradle-mandated `@Incubating` usage.

---

## 4. Verification Plan & Testing Checklist

### Automated Checks

- `git grep -n -E '@(file:)?Suppress\(' -- '*.kt' '*.kts'` — confirm all removable suppressions are eliminated.
- `mise run dev:build --rerun-tasks --console=plain` and `mise run frontend:build --rerun-tasks --console=plain` — confirm 0 compiler warnings.
- `mise run dev:detekt` — confirm 0 Detekt/ktlint issues.
- `mise run dev:test` — confirm all unit and architectural tests pass.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/090713_remove-suppress-annotations.md`
- [x] Registry `.agents/plans/README.md` row added / status synchronized
- [x] All removable `@Suppress` annotations eliminated and integration points fixed
- [x] Full build, Detekt, and test suites pass with 0 warnings
- [x] Commit all changes with a clean commit message and push to `origin/main`
