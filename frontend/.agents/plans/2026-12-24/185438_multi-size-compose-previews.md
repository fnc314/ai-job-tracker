# Implementation Plan: Multi-Size & Dark-Mode Compose MultiPreview Annotations and Headless Screenshot Pipeline

**Status:** Completed  
**Date:** 2026-12-24  
**Target:** `frontend`  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 60bde44e-bffb-440e-8c4b-f7c171c8851e  

---

## 1. Executive Summary & Goals

Create a reusable set of Compose MultiPreview helper annotations (preconfigured for Light/Dark mode and Compact Phone, Medium Foldable, Expanded Tablet, and Desktop/Web viewports) backed by canonical `enum` viewport specs and a window-size-aware preview wrapper (`AppPreviewSurface`). This enables **any `@Composable`** in the app to generate screenshots across device sizes—including multi-step flows that start on a narrow phone and end on a wide tablet/desktop—using `android preview render` without physical hardware or an emulator.

---

## 2. Architecture & Design Principles

- **Canonical `enum` Viewport Specs + Compile-Time `const val` Bridge:**
  - Define `enum class PreviewViewport` (`displayName`, `group`, `widthDp`, `heightDp`) and `enum class PreviewThemeMode` (`displayName`, `uiMode`) in `frontend/core/design-system/src/commonMain` so KMP previews, `PreviewParameterProvider` flows, and Desktop/Web screenshot tooling share a single source of truth.
  - Because Kotlin `@Preview(...)` annotation parameters require compile-time constants (`const val`), mirror each `PreviewViewport` entry's `name`, `group`, `widthDp`, and `heightDp` via `object PreviewViewportConstants` (`const val`) in `androidMain`, with `showBackground = true` enforced on every `@Preview` annotation.
- **Desktop & Web Coverage Layer:**
  - Add a `DESKTOP` viewport tier (`1440 × 900 dp`, group `"Desktop / Web"`) alongside Compact Phone (`412 × 915 dp`), Medium Foldable (`700 × 840 dp`), and Expanded Tablet (`1280 × 800 dp`) so Desktop (`:frontend:apps:desktop`) and Web (`:frontend:apps:web`) layouts are covered in the same adaptive preview sweep.
- **Automatic `LocalWindowSizeClass` Derivation:**
  - Feature screens (such as `JobApplicationDetailsScreen`) switch between 1-column (Compact) and 2-column (Medium/Expanded/Desktop) layouts via `LocalWindowSizeClass.current`. `AppPreviewSurface` computes `WindowSizeClass` from `BoxWithConstraints` so wide previews genuinely render the multi-column layout.
- **Standards Compliance:**
  - All declarations carry explicit visibility (`public`/`internal`/`private`) and KDoc per `AGENTS.md`, with zero hardcoded `dp` literals in production layout modifiers.

---

## 3. Proposed Changes & Implementation Steps

### 3.1 Design System Viewport Enums, MultiPreview Annotations & Wrapper (`frontend/core/design-system`)

#### [NEW] `frontend/core/design-system/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/designsystem/preview/PreviewViewport.kt`

```kotlin
package dev.fnc314.aijobtracker.frontend.core.designsystem.preview

/**
 * Canonical device viewport specifications for Compose MultiPreview and headless screenshot rendering.
 *
 * @property displayName Human-readable viewport label.
 * @property group Preview group name corresponding to adaptive layout tier.
 * @property widthDp Viewport width in density-independent pixels.
 * @property heightDp Viewport height in density-independent pixels.
 */
public enum class PreviewViewport(
  public val displayName: String,
  public val group: String,
  public val widthDp: Int,
  public val heightDp: Int,
) {
  COMPACT_PHONE(
    displayName = "Phone",
    group = "Compact",
    widthDp = 412,
    heightDp = 915,
  ),
  MEDIUM_FOLDABLE(
    displayName = "Foldable",
    group = "Medium",
    widthDp = 700,
    heightDp = 840,
  ),
  EXPANDED_TABLET(
    displayName = "Tablet",
    group = "Expanded",
    widthDp = 1280,
    heightDp = 800,
  ),
  DESKTOP_WEB(
    displayName = "Desktop / Web",
    group = "Desktop",
    widthDp = 1440,
    heightDp = 900,
  ),
}
```

#### [NEW] `frontend/core/design-system/src/androidMain/kotlin/dev/fnc314/aijobtracker/frontend/core/designsystem/preview/AppPreviews.kt`

- Declare `const val` constants matching `PreviewViewport` (`showBackground = true` always) and define:
  - `@ThemePreviews` (Light + Dark)
  - `@CompactPhonePreviews` (`412 × 915 dp`, Light + Dark)
  - `@MediumFoldablePreviews` (`700 × 840 dp`, Light + Dark)
  - `@ExpandedTabletPreviews` (`1280 × 800 dp`, Light + Dark)
  - `@DesktopWebPreviews` (`1440 × 900 dp`, Light + Dark)
  - `@AdaptiveDevicePreviews` (composite combining Compact Phone, Medium Foldable, Expanded Tablet, and Desktop/Web in Light + Dark).

#### [NEW] `frontend/core/design-system/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/designsystem/preview/AppPreviewSurface.kt`

- KMP wrapper applying `AppTheme` (honoring `isSystemInDarkTheme()`), providing `LocalWindowSizeClass` from `BoxWithConstraints`, and wrapping content in `Surface(color = MaterialTheme.colorScheme.background)`.

### 3.2 Phase 1 Previews: Application Details & PDF Viewer

#### [NEW] `frontend/features/job-application-details/ui/src/androidMain/kotlin/dev/fnc314/aijobtracker/frontend/features/jobapplicationdetails/ui/JobApplicationDetailsPreviews.kt`

- `@AdaptiveDevicePreviews` for `JobApplicationDetailsContentPreview` (Zebra Technologies `INTERVIEWING` fixture with `Applied on 2026-12-16`, fit score `86`, artifacts, company profile), `JobApplicationDetailsSummaryMenuPreview`, and `ArtifactsListPreview`.

#### [NEW] `frontend/core/widgets/src/androidMain/kotlin/dev/fnc314/aijobtracker/frontend/core/widgets/PdfViewerPreviews.kt`

- `@ThemePreviews` for `PdfViewer` verifying the framed white paper sheet `Surface` in Light and Dark mode.

### 3.3 Phase 2 Rollout: App-Wide Screens & Narrow-to-Wide Flow Previews

#### [NEW] `frontend/apps/android/src/main/kotlin/dev/fnc314/aijobtracker/frontend/app/android/previews/AdaptiveFlowPreviews.kt`

- Multi-step flow previews transitioning from Compact Phone → Medium Foldable → Expanded Tablet → Desktop/Web (e.g., Applications List → Application Details → PDF Viewer).
- Roll out `@AdaptiveDevicePreviews` to remaining feature UI modules (`job-applications-list:ui`, `companies-list:ui`, `company-details:ui`, `documents-viewer:ui`, `scrape:ui`, `settings:ui`, `ai-apply:ui`).

### 3.4 Headless Screenshot CLI Task

#### [NEW] `.config/mise/tasks/previews/render.zsh`

- Wrapper invoking `android preview list --reference gradle://.?:frontend:apps:android@debug --all --format=json` and `android preview render` to batch-export PNGs into `generated/previews/`.

---

## 4. Verification Plan & Testing Checklist

### Automated Checks

1. Compile all modified targets:

   ```bash
   ./gradlew :frontend:core:design-system:compileAndroidMain :frontend:core:widgets:compileAndroidMain :frontend:features:job-application-details:ui:compileAndroidMain :frontend:apps:android:compileDebugKotlin
   ```

2. Run static analysis and architectural tests:

   ```bash
   mise run detekt && mise run konsist
   ```

### Visual / Headless Preview Verification

1. Verify MultiPreview discovery: `android preview list --reference gradle://.?:frontend:apps:android@debug --all --format=json`.
2. Render screenshots via the `compose-preview` sidecar across Phone, Foldable, Tablet, and Desktop/Web (Light & Dark) and visually inspect the rendered PNGs.

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-24/185438_multi-size-compose-previews.md` (kebab-case title)
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized (`Completed`)
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
