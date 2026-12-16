# Implementation Plan: Docs Site Dependency Report, Version Badges, Expandable Changelog, Stale Task Cleanup & Unified Branding

**Status:** Completed  
**Date:** 2026-12-16  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Hydrogen (Low)  
**Session:** d78d80cd-2732-4e3a-9ed7-9bae14762979  

---

## 1. Executive Summary & Goals

This plan addresses 6 issues across the generated documentation site (`https://ai-job-tracker.fnc314.dev`), `README.md`, and `docs/mise/`:

1. **Dynamic README Version Badges (`readme/index.html`):** `README.md` currently hardcodes `Kotlin-2.4.21` and `Compose_Multiplatform-1.7.3`. The Gradle `:buildDocsSite` task should read `kotlin` and `compose-multiplatform` from `gradle/libs.versions.toml` and dynamically inject the current versions when rendering `readme/index.html` (and sync `README.md` itself).
2. **Used Dependency Report (`/dependencies/index.html`):** Publish a full dependency report on the site derived from `gradle/libs.versions.toml`, filtered to **only libraries and plugins actually used** across `*.gradle.kts` and `gradle/tools/plugins-projects/**`, showing each alias, group/artifact (or plugin ID), resolved version, and exact consuming modules.
3. **Navgraph Screenshots (`navgraph/index.html`):** `5.12.4` fixed Robolectric JDK 21 rendering + `:exportNavGraphAssets` + `nav-graph.json` ingestion, but `pages.yml` on `5.12.4` failed in `Deploy Backend to Cloud Run` before `deploy` ran. Verify `5.12.4` `build` job output and ensure `navgraph/index.html` deploys cleanly with all 13 rendered Compose PNG thumbnails.
4. **Stale Python Task Docs (`docs/mise/*.py.md`):** `docs/mise/` still contains legacy `*.py.md` files from before the Python-to-Zsh/Kotlin migration because `.config/mise/tasks/docs/tasks.zsh` writes new `.zsh.md` files without removing stale `.py.md` files. Clean up stale `*.py.md` files and update `tasks.zsh` to prune obsolete task docs automatically.
5. **Expandable Anchorable Changelog (`changelog/index.html`):** Render each release in `:buildDocsSite` as `<details id="version-5-12-4"><summary>...</summary>...</details>` (newest release `open` by default), with URL-anchorable `id`s and `:target` / fragment-auto-open JS.
6. **Unified Branding (`AI Job Tracker` / `ai-job-tracker`):** Replace all occurrences of `AI Job Search & Application OS` / `AI Job Search & Personal Application OS` in `README.md`, `docs/site/templates/landing.html`, `RootDocsConventionPlugin.kt`, and `:buildDocsSite` with `AI Job Tracker` / `ai-job-tracker`.

---

## 2. Architecture & Design Principles

- **Single Source of Truth (`gradle/libs.versions.toml`):** All version badges and the `/dependencies/index.html` report parse `gradle/libs.versions.toml` directly using Python's stdlib `tomllib`.
- **Clean Task Docs (`docs/mise/`):** `.config/mise/tasks/docs/tasks.zsh` should own `docs/mise/*.md` exclusively, pruning any `.md` file whose corresponding task no longer exists in `mise tasks`.
- **Accessible, Linkable Changelog:** Native `<details>`/`<summary>` elements with `id` attributes (e.g. `id="version-5-12-4"`) plus a small inline script that opens `<details>` when `window.location.hash` matches its `id`.
- **Consistent Branding:** `AI Job Tracker` for display titles/headers and `ai-job-tracker` for repository/package identifiers.

---

## 3. Proposed Changes & Implementation Steps

### Component 1: Gradle-Native Documentation Site & Task Docs (`gradle/tools/plugins-docs/` & `build.gradle.kts`)

- **[NEW] Gradle Task(s) in `gradle/tools/plugins-docs/` (or `RootDocsConventionPlugin`):**
  - Migrate `scripts/build_docs_site.py` into pure Kotlin/Gradle task(s) (e.g. `:buildDocsSite` / `:assemblePublicSite`), retiring Python from the documentation site pipeline.
  - Read `kotlin` and `compose-multiplatform` from `gradle/libs.versions.toml` and dynamically inject the current versions into `readme/index.html` badges.
  - Parse `gradle/libs.versions.toml` and scan Gradle configurations / build scripts for **actually used** libraries and plugins, rendering `/dependencies/index.html` (linked in top nav & landing page).
  - Render `changelog/index.html` using `<details id="version-X-Y-Z">` + `<summary>` expandable blocks (newest `open`), plus fragment auto-open JS.
  - Prune stale `docs/mise/*.py.md` files and regenerate/sync task docs via Gradle/mise integration.
  - Unify all `AI Job Search & Application OS` strings to `AI Job Tracker` / `ai-job-tracker`.
- **[MODIFY] `.github/workflows/pages.yml` & `.config/mise/tasks/docs/`:**
  - Invoke `./gradlew :buildDocsSite` (instead of `python3 scripts/build_docs_site.py`).
- **[DELETE] `scripts/build_docs_site.py` & `docs/mise/*.py.md`:**
  - Retire the Python site builder and legacy Python task docs.
- **[MODIFY] `docs/site/templates/landing.html`:**
  - Replace `AI Job Search & Application OS` with `AI Job Tracker` and add a card/link for `Dependencies` (`/dependencies/`).

### Component 3: Branding Alignment (`README.md`, `RootDocsConventionPlugin.kt`)

- **[MODIFY] `README.md`:**
  - Update title/alt text to `AI Job Tracker` and update hardcoded Kotlin/Compose badges to match `gradle/libs.versions.toml`.
- **[MODIFY] `gradle/tools/plugins-docs/.../RootDocsConventionPlugin.kt`:**
  - Change `publication.moduleName.set("AI Job Search & Application OS Documentation")` to `"AI Job Tracker Documentation"`.

---

## 4. Verification Plan & Testing Checklist

1. Run `mise run docs:tasks` and verify zero `*.py.md` files remain in `docs/mise/`.
2. Run `./gradlew :buildDocsSite` and verify:
   - `build/gh-pages/readme/index.html` reflects `kotlin` and `compose-multiplatform` from `gradle/libs.versions.toml`.
   - `build/gh-pages/dependencies/index.html` lists only used dependencies and their consuming modules.
   - `build/gh-pages/changelog/index.html` uses `<details id="...">` / `<summary>`.
   - `build/gh-pages/navgraph/index.html` includes all 13 rendered `thumbs/*.png` images.
   - Zero occurrences of `AI Job Search & Application OS` remain in `build/gh-pages/`.
3. Run `MISE_JOBS=1 mise run lint` (`detekt`, `konsist`, `actionlint`).

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-16/125000_docs-site-dependencies-changelog-and-branding.md`
- [x] Registry `README.md` row added / status synchronized
- [ ] Craft a single commit of all changed files
- [ ] Push `git push origin main`
