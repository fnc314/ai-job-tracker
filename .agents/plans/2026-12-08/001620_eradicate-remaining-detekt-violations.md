# Implementation Plan: Eradicate Remaining Detekt Violations

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (Low)  
**Session:** dd24c906-e6ef-4870-96d0-40d67645c1eb  

---

## 1. Executive Summary & Goals

Following the unification of `mise run detekt` and enabling `detekt-ktlint.yml` + `IfElseBracing` / `singleLine: "never"`, **109 Detekt violations** remain across `frontend` (75), `backend` (25), `internal` (7), and `records` (2) (`tests` is at 0).

**Goal:** Eradicate all 109 violations in **6 category-intact commits**, where every rule category with >10 violations gets its own dedicated commit, and smaller categories (<10) are collapsed together into commits of 14 violations each without ever splitting a rule category across commits.

---

## 2. Architecture & Design Principles

- **Category integrity first:** Every rule category is resolved completely within a single commit.
- **Minimum batch size (10+):**
  - Categories > 10 (`DataClassShouldBeImmutable` [32], `MaximumLineLength` [18], `BracesOnWhenStatements` [17], `MagicNumber` [14]) each get 1 dedicated commit.
  - Remaining categories (< 10) are grouped into 2 cohesive commits of 14 violations each.
- **No behavioral regressions:** Prefer immutability (`val` + `.copy()`), named constants, and helper extraction without altering public API contracts or KDoc/Konsist invariants.

---

## 3. Proposed Changes & Implementation Steps

### Commit 1 — `DataClassShouldBeImmutable` (32 violations)

Convert mutable `var` properties in `data class`es to `val` (using `.copy()` where mutated) or convert mutable state/stats holders to regular `class`es:

- `frontend/apps/terminal/.../EmailsApp.kt` (4)
- `frontend/apps/terminal/.../TerminalApp.kt` (7)
- `frontend/apps/terminal/.../TrackerModels.kt` (1)
- `frontend/apps/terminal/.../TrackerPipelineView.kt` (6)
- `internal/apps/terminal/roadmap/.../RoadmapApp.kt` (4)
- `internal/apps/terminal/roadmap/.../RoadmapEditors.kt` (2)
- `frontend/apps/cli/.../ArtifactsCommand.kt` (2)
- `frontend/apps/cli/.../BackfillEmailsCommand.kt` (4)
- `frontend/apps/cli/.../ReclassifyCommand.kt` (2)

### Commit 2 — `MaximumLineLength` (18 violations)

Wrap lines exceeding 120 characters across `frontend`, `backend`, and `records`:

- `frontend/apps/core/.../AppScaffold.kt` (1)
- `backend/email-classification/.../EmailClassifier.kt` (2)
- `backend/event-chain/.../EventChainVerifier.kt` (1)
- `records/parser/.../EventChainVerifier.kt` (1)
- `backend/job-post-ranking/.../LocationScorerTest.kt` (1), `ScoringWeightsTest.kt` (2)
- `frontend/core/widgets/.../NotesWidget.kt` (2)
- Remaining 8 occurrences across `frontend` and `backend`

### Commit 3 — `BracesOnWhenStatements` (17 violations)

Ensure consistent bracing across all `when` branches in `frontend`, `backend`, and `records`.

### Commit 4 — `MagicNumber` (14 violations)

Extract numeric literals to named `private const val` constants across `records/parser`, `backend/job-post-ranking`, `frontend/apps/cli`, `frontend/core/widgets`, and remaining modules.

### Commit 5 — Formatting & Naming Categories (14 violations)

- `TrailingWhitespace` (1): `PlatformSignInHandler.android.kt`
- `MatchingDeclarationName` (1): `ScaffoldManager.kt` (align file/class name)
- `PropertyName` (1) & `VariableNaming` (1): `ArtifactsCommand.kt`
- `Filename` (2): `main.kt`, `ScaffoldManager.kt`
- `BackingPropertyNaming` (4): `CompaniesListViewModel.kt`, `CompanyDetailsViewModel.kt`, `SignInViewModel.kt`
- `NoWildcardImports` (4): `NotesWidget.kt`

### Commit 6 — Style, Complexity, Compose, Exceptions & Empty-Blocks Categories (14 violations)

- `EmptyFunctionBlock` (1): `KmpInspector.jvm.kt`
- `LongMethod` (1): `RoadmapViews.kt`
- `BracesOnIfStatements` (2): `CompanyDetailsViewModelTest.kt`, `DocumentIdGenerator.kt`
- `ComposeParamOrder` (2): `AppScaffold.kt`, `ScrapeHistoryScreen.kt`
- `CyclomaticComplexMethod` (2): `ArtifactsRepositoryImpl.kt`, `RemoteJobApplicationDetailsDataSourceImpl.kt`
- `TooGenericExceptionCaught` (2): `DocumentsViewerRepositoryImpl.kt`, `DocumentViewerScreen.kt`
- `UseLet` (4): `ArtifactsRepositoryImpl.kt`, `RemoteJobApplicationDetailsDataSourceImpl.kt` (2), `ScrapeScreen.kt`

---

## 4. Verification Plan & Testing Checklist

- [x] After each commit, run `mise run detekt <affected-subsystem>` to confirm 0 remaining violations for that category.
- [x] After Commit 6, run `mise run detekt` across all subsystems (0 violations).
- [x] Run `mise run dev:lint` (Detekt + Konsist) to verify architectural & KDoc invariants remain green.

---

## 5. Bookkeeping (MANDATORY)

*All steps below are mandatory.*

- [x] Plan persisted at `.agents/plans/2026-12-08/001620_eradicate-remaining-detekt-violations.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft 6 category-intact commits in order
- [x] Push `git push origin main`
- [x] Cut patch release `mise run release 5.4.1`
