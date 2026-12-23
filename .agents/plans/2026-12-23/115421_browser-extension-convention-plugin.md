# Implementation Plan: Browser Extension Convention Plugin

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** `gradle/tools` and `frontend` (cross-subsystem)  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon  
**Session:** dabe55fd-6a23-4a06-ba70-335ea290158b  
**Depends On:** [`110030_unified-browser-extension-and-ats-autofill.md`](./110030_unified-browser-extension-and-ats-autofill.md)  

---

## 1. Executive Summary & Goals

Extract duplicated MV3 manifest generation, packaging, archiving, and storefront publication placeholder logic from `frontend/apps/browser-extensions/{chromium,firefox,safari}` into a reusable Gradle convention plugin (`BrowserExtensionConventionPlugin`) registered in `gradle/tools.versions.toml` as `projects-browser-extension`.

### Goals

- Eliminate per-browser `manifest.json` duplication by generating manifests from `frontend/apps/browser-extensions/core/manifest.template.json` stamped with `local.versions.version`.
- Standardize all task names under the `*BrowserExtension` convention in Gradle task group `browser-extensions`:
  - `generateBrowserExtensionManifest`
  - `packageBrowserExtension`
  - `zipBrowserExtension`
  - `publishBrowserExtension`
- Keep `mise run release` free of JSON mutation logic (version propagation happens automatically via `local.versions.version`).

---

## 2. Architecture & Design Principles

- **Catalog Registration:** `projects-browser-extension = { id = "dev.fnc314.aijobtracker.gradletools.projects.browser-extension" }` in `gradle/tools.versions.toml`.
- **Declarative Target Modules:** Each target (`chromium`, `firefox`, `safari`) applies `alias(tools.plugins.projects.browser.extension)` and configures a compact `browserExtension { ... }` DSL block.
- **Configuration Cache Safe:** All task inputs/outputs and `doLast` closures capture only Gradle `Property`/`Provider` values (no `Project` or script object references).

---

## 3. Proposed Changes & Implementation Steps

- [x] Register `projects-browser-extension` in `gradle/tools.versions.toml` and `gradle/tools/plugins-projects/build.gradle.kts`.
- [x] Implement `BrowserExtensionConventionPlugin` and `BrowserExtensionDsl` in `gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/functional/BrowserExtensionConventionPlugin.kt` with full `explicitApi()` and KDoc.
- [x] Add shared `frontend/apps/browser-extensions/core/manifest.template.json` and remove duplicated static `manifest.json` files.
- [x] Migrate `chromium`, `firefox`, and `safari` `build.gradle.kts` files to `browserExtension { ... }` DSL.
- [x] Update `.config/mise/tasks/frontend/extension/{build,publish}.zsh` to invoke `packageBrowserExtension` and `publishBrowserExtension`.

---

## 4. Verification Plan & Testing Checklist

- [x] `./gradlew -p frontend :apps:browser-extensions:chromium:packageBrowserExtension :apps:browser-extensions:firefox:packageBrowserExtension :apps:browser-extensions:safari:packageBrowserExtension` succeeds with Configuration Cache stored.
- [x] Generated `build/dist/manifest.json` files stamp `local.versions.version` (`5.18.0`).
- [x] `zsh -n` passes on `.config/mise/tasks/frontend/extension/{build,publish}.zsh`.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/115421_browser-extension-convention-plugin.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
