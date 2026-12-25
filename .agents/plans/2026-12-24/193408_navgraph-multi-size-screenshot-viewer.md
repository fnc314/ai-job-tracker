# Implementation Plan: Multi-Size NavGraph Screenshot Generation & Interactive Viewport Viewer

**Status:** Completed  
**Date:** 2026-12-24  
**Target:** repository-wide (`.github/workflows`, `frontend`, `gradle/tools/plugins-docs`)  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 60bde44e-bffb-440e-8c4b-f7c171c8851e  
**Depends On:** [`185438_multi-size-compose-previews.md`](../../../frontend/.agents/plans/2026-12-24/185438_multi-size-compose-previews.md)  

---

## 1. Executive Summary & Goals

Extend `.github/workflows/docs-navgraph.yml`, `:exportNavGraphAssets`, and the docs website's Navigation Graph & Screen Gallery (`BuildDocsSiteTask.kt`) so that:

1. **Multi-Configuration Screenshot Generation:** CI and `:exportNavGraphAssets` render and export screenshots for **every configured viewport and theme** (`Compact Phone 412×915`, `Medium Foldable 700×840`, `Expanded Tablet 1280×800`, and `Desktop / Web 1440×900`, in both Light & Dark mode) alongside `nav-graph.json`.
2. **Interactive Viewport Dropdown & Freeform Resizer on the Website:**
   - Provide a **Viewport dropdown** containing the **3 adaptive sizes** (`Compact`, `Medium`, `Expanded` — plus optional `Desktop / Web`) and a **`Freeform`** option (alongside a Light/Dark theme toggle).
   - **Fixed-size mode:** Selecting a size renders every app screenshot inside a device-proportioned viewport box matching that size (and swaps to the matching rendered screenshot asset for that viewport + theme).
   - **Freeform mode:** Starts at **`Medium`** (`700 × 840 dp` scaled cleanly to fit the page) and enables **horizontal and vertical drag-resizing** via interactive resize handles, **editable `<input type="number">` `W × H` controls** (`inputmode="numeric"`, accessible labels, keyboard/mobile friendly) synchronized bidirectionally with dragging, and automatic breakpoint/screenshot switching as the user resizes across Compact (<600dp), Medium (600–839dp), Expanded (840–1279dp), and Desktop (≥1280dp) thresholds.

---

## 2. Architecture & Design Principles

- **Single Source of Truth for Viewports:** Reuse `PreviewViewport` (`COMPACT_PHONE`, `MEDIUM_FOLDABLE`, `EXPANDED_TABLET`, `DESKTOP_WEB`) and `PreviewThemeMode` (`LIGHT`, `DARK`) from `frontend/core/design-system`.
- **Structured Asset Layout in `build/docs/navgraph/`:**

  ```text
  build/docs/navgraph/
  ├── nav-graph.json
  ├── previews-manifest.json          # Maps screen/route -> { compact, medium, expanded, desktop } x { light, dark }
  └── thumbs/
      ├── compact/
      │   ├── light/<screen>.png
      │   └── dark/<screen>.png
      ├── medium/
      │   ├── light/<screen>.png
      │   └── dark/<screen>.png
      ├── expanded/
      │   ├── light/<screen>.png
      │   └── dark/<screen>.png
      └── desktop/
          ├── light/<screen>.png
          └── dark/<screen>.png
  ```

- **CI Reliability & Arbitre Compliance:** Any edits to `.github/workflows/docs-navgraph.yml` must pass `mise run arbitre` (correctness profile, shellcheck, pinned action versions).
- **Zero External JS Frameworks:** Implement the website viewport dropdown, Light/Dark switcher, and Freeform drag-resizer in clean, modern vanilla HTML/CSS/JS (Pointer Events API + CSS Custom Properties) inside `BuildDocsSiteTask.kt` so the static GitHub Pages site remains fast, self-contained, and accessible.

---

## 3. Proposed Changes & Implementation Steps

### 3.1 Multi-Configuration Screenshot Generation (`frontend/apps/core`, `frontend/apps/android` & `build.gradle.kts`)

#### [MODIFY] `frontend/apps/core` (`commonMain`), `frontend/apps/android/build.gradle.kts` & `build.gradle.kts`

- **`frontend/apps/core` (`commonMain`):** House shared multiplatform preview screen fixtures and `PreviewViewport` / `AppPreviewSurface` specs so Android, Desktop, Web, and iOS share the same screen definitions.
- **`frontend/apps/android` (Robolectric / Skydoves host):** Keep `apps:android` as the thin Robolectric + Skydoves NavGraph (`:apps:android:generateNavGraph`) rendering host that renders `@NavPreview` / `@AdaptiveDevicePreviews` screens across every `PreviewViewport` × `PreviewThemeMode` combination and emits `previews-manifest.json` + organized `thumbs/<viewport>/<theme>/*.png` files.
- **`build.gradle.kts`:** Update root `exportNavGraphAssets` (`Sync`) to preserve nested `thumbs/<viewport>/<theme>/` directories and `previews-manifest.json` into `build/docs/navgraph`.

### 3.2 GitHub Actions Workflow (`.github/workflows/docs-navgraph.yml`)

#### [MODIFY] `.github/workflows/docs-navgraph.yml`

- Ensure `:exportNavGraphAssets` runs with sufficient memory/timeout for the full multi-size × light/dark matrix and uploads the complete `build/docs/navgraph` tree (including `previews-manifest.json` and all `thumbs/**` subdirectories) in the `docs-navgraph` artifact.
- Validate workflow syntax with `mise run arbitre`.

### 3.3 Interactive Website Viewport Viewer (`gradle/tools/plugins-docs`)

#### [MODIFY] `gradle/tools/plugins-docs/src/main/kotlin/dev/fnc314/aijobtracker/gradletools/docs/site/BuildDocsSiteTask.kt`

- Update `renderNavgraphPage(...)` to recursively copy `thumbs/<viewport>/<theme>/*.png` and `previews-manifest.json` into `navgraph/`.
- Add a sticky **Viewport Controls Bar** above the Screen Gallery:
  - **Viewport `<select>` dropdown:** `Compact (412×915)`, `Medium (700×840)`, `Expanded (1280×800)`, `Desktop / Web (1440×900)`, and **`Freeform (Drag to Resize)`**.
  - **Theme toggle:** `Light` / `Dark` (defaults to site theme).
  - **Editable `W × H` inputs (`<input type="number" inputmode="numeric">`):** Accessible width (`320–1600 dp`) and height (`480–1200 dp`) numeric inputs with `<label>` / `aria-label` so mobile and keyboard/a11y users can type or step dimensions directly without needing pointer drag; editing either input auto-switches to `Freeform` and resizes the box live, while dragging updates both inputs in real time.
- **Fixed-Size Behavior:** Selecting `Compact`, `Medium`, `Expanded`, or `Desktop / Web` sets each screenshot card's viewport frame to the corresponding aspect ratio and scaled box dimensions, syncs the `W × H` inputs, and swaps the `<img>` `src` to the matching `<viewport>/<theme>/<screen>.png`.
- **Freeform Drag-Resize & Direct-Input Behavior:**
  - Selecting `Freeform` initializes the viewport box at **`Medium` (`700 × 840 dp` scaled)**.
  - Exposes horizontal (right-edge), vertical (bottom-edge), and corner (bottom-right) pointer-drag handles (`setPointerCapture` for smooth mouse & touch dragging), plus keyboard/mobile direct entry via the `W × H` `<input type="number">` fields.
  - Clamps dimensions to sensible bounds (`320dp–1600dp` width, `480dp–1200dp` height), keeps the `W × H` inputs in sync, and automatically swaps the displayed screenshot to the matching breakpoint asset (`Compact` < 600dp, `Medium` 600–839dp, `Expanded` 840–1279dp, `Desktop` ≥ 1280dp) as dimensions change.

---

## 4. Verification Plan & Testing Checklist

### Automated Checks

1. Validate workflow changes:

   ```bash
   mise run arbitre
   ```

2. Build docs plugin and export NavGraph assets locally:

   ```bash
   ./gradlew :plugins-docs:check :exportNavGraphAssets
   ```

3. Build static docs site and verify `navgraph/index.html`, `previews-manifest.json`, and `navgraph/thumbs/<viewport>/<theme>/*.png` are present.
4. Trigger and monitor a live GitHub Actions run of `docs-navgraph.yml` (`workflow_dispatch`) after pushing to `origin/main`:

   ```bash
   gh workflow run docs-navgraph.yml && gh run watch
   ```

### Manual / Browser Verification

1. Open the generated `navgraph/index.html` locally in a browser.
2. Switch the dropdown across `Compact`, `Medium`, `Expanded`, and `Desktop / Web` (and toggle Light/Dark) and verify each screenshot renders inside a box matching that viewport size.
3. Select `Freeform`, confirm it starts at `Medium`, and drag horizontally, vertically, and diagonally to verify smooth resizing, live dimension readout, and automatic breakpoint screenshot switching.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-24/193408_navgraph-multi-size-screenshot-viewer.md` (kebab-case title)
- [x] Registry `.agents/plans/README.md` row added / status synchronized (`Completed`)
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
