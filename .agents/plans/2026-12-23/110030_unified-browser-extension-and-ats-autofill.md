# Implementation Plan: Unified Browser Extension and ATS Form-Fill Companion

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** `frontend` and `backend` (cross-subsystem)  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon  
**Session:** dabe55fd-6a23-4a06-ba70-335ea290158b  

---

## 1. Executive Summary & Goals

Build a single, cross-browser **Manifest V3 (MV3) WebExtension** written in **Kotlin/JS** under `frontend/apps/browser-extensions/` (`frontend/apps/browser-extensions/core` + thin `<target-browser>` packaging targets for `chromium`, `firefox`, and `safari`) that unifies **Job Detection + Full `/apply` Trigger**, **PDF Preview Links**, and **Assistive ATS Form-Fill** inside a persistent browser Side Panel / Popup.

By binding the active tab's canonical URL to the application record in `backend/service`, the extension adapts automatically to the application's lifecycle state—capturing new postings, autofilling ATS forms, attaching the exact tailored Typst-compiled PDFs, and emitting the `SUBMITTED` event once the user clicks Submit.

### Goals

- Cross-browser compatibility across Chrome, Edge, Brave, Arc, Firefox (109+), and Safari (via `safari-web-extension-converter`) from a single Kotlin/JS codebase.
- Shared `records` domain models/DTOs between `frontend/apps/browser-extensions/core` and `backend/service`.
- Reuse the repository's existing Material 3 design language (`frontend/core/design-system` tokens: `FitBadge`, status chips, spacing, and dark/light palette) in the Side Panel UI.
- URL-bound application lookup (`GET /api/applications/by-url`) to seamlessly link any ATS tab to its tracked record and tailored PDFs.
- Two-layer ATS form-fill (semantic selectors for Greenhouse/Lever/Ashby/Workable + accessibility-tree LLM mapper for Workday/iCIMS/custom forms) with strict human-in-the-loop submission.

---

## 2. Architecture & Design Principles

- **Kotlin/JS over Kotlin/Wasm:** MV3 Content Security Policies restrict `wasm-unsafe-eval` in several browser contexts; Kotlin/JS produces smaller, faster-loading bundles for content scripts, background service workers, and popups.
- **Lifecycle-Aware Side Panel / Popup UI (with Design Language Reuse):**
  - *State 1 — Detected Job Page (Untracked):* `content.js` detects job description signals (ATS host, Apply button, or application form inputs) and offers **"Add Job Application"** (triggers full `/apply` flow: Gate 0 dedup → Rank → Draft & Compile Typst PDFs).
  - *State 2 — `/apply` In Progress (`RANKING` → `DRAFTING`):* Live stepper showing dedup, deterministic fit score (`FitBadge`), and Typst compilation progress.
  - *State 3 — `DRAFTED` (Ready to Fill):* Surfaces clickable links to open/verify the newly generated **Tailored CV (PDF)** and **Cover Letter (PDF)**, followed by a natural **"Autofill Form & Attach PDFs"** CTA.
  - *State 4 — Filled & Post-Submit:* Summarizes filled fields + attached PDFs (flagging any custom questions for quick human review) and offers **"Mark Submitted"** once the user clicks the ATS's own Submit button.
  - *Settings Panel (Accessible from Header Gear Icon):*
    - **Appearance Mode:** `System` / `Light` / `Dark` segmented toggle (defaults to `System`, following `prefers-color-scheme`).
    - **Theme Seed Color:** MaterialKolor seed color picker (reusing `projects.core.designSystem` dynamic palette generation) persisted in `browser.storage.sync` (with optional sync to `backend/service` user settings).

### Extension UI Mockups (Cross-Browser + 4 Lifecycle States)

- **Chromium (Chrome, Edge, Brave, Arc — Side Panel + 4-State Strip):**
  ![Chromium Side Panel UI Mockup](./110030_assets/chromium_sidepanel_mockup.jpg)
- **Firefox (Left `sidebar_action` Panel):**
  ![Firefox Sidebar UI Mockup](./110030_assets/firefox_sidebar_mockup.jpg)
- **Safari (macOS Toolbar Popover):**
  ![Safari Popover UI Mockup](./110030_assets/safari_popover_mockup.jpg)
- **Settings Panel (`System` / `Light` / `Dark` + MaterialKolor Theme Seed Color):**
  ![Extension Settings Panel UI Mockup](./110030_assets/extension_settings_mockup.jpg)

- **Two-Layer Form Mapping:**
  1. **Layer 1 (Deterministic Semantic Adapters):** Match `name`, `id`, `data-qa`, `autocomplete`, and `<label for="...">` for Greenhouse, Lever, Ashby, and Workable.
  2. **Layer 2 (Accessibility-Tree + LLM Fallback):** Extract a compact JSON schema of visible form controls (including Shadow DOM) and call `POST /api/autofill/map` on `backend/service` to return `{ fieldId -> value }` grounded in `01-candidate-profile.md` and `08-application-forms.md`.
- **Hard-Blocked Auto-Submit:** The extension must never programmatically click `type="submit"` or final submission buttons.

---

## 3. Proposed Changes & Implementation Steps

### Step 1: Backend API Endpoints (`backend/service`)

- `GET /api/applications/by-url?url=<rawUrl>` — Normalizes URL via `tracker-conventions`, checks `PostingSimilarity`, and returns current `TrackerStatus`, fit score, and available artifact download URLs (`main_*.pdf`, `cover_*.pdf`).
- `POST /api/jobs/quick-ingest` — Accepts `{ url, pageHtml, title }`, runs Gate 0 deduplication, creates `TRACKER_STATUS_UNSPECIFIED` record, and triggers deterministic ranking.
- `POST /api/autofill/map` — Accepts `{ applicationId, fields: List<FormFieldSchema> }`, maps candidate profile + application context to `{ fieldId -> value }` using deterministic rules first and LLM fallback for custom questions.
- Configure CORS in `backend/service` to allow loopback extension origins (`chrome-extension://`, `moz-extension://`).

### Step 2: Kotlin/JS MV3 Extension Modules (`frontend/apps/browser-extensions/<target-browser>`)

- Structure under `frontend/apps/browser-extensions/` (plural) mirroring `frontend/apps/` platform separation:
  - `frontend/apps/browser-extensions/core/` *(extension-specific shared module, distinct from `frontend/apps/core`)* — Shared Kotlin/JS (`js(IR)`) module split cleanly into:
    - **UI Panel (`sidepanel.js` / `popup.js`):** Mounts a Compose for Web (`ComposeViewport`) entry point depending directly on `projects.core.designSystem` and `projects.core.widgets` for 100% direct reuse of `MaterialTheme` tokens, MaterialKolor dynamic theming, `FitBadge`, status chips, shared cards, and an in-panel **Settings** view (`System` / `Light` / `Dark` mode + theme seed color picker persisted in `browser.storage.sync`).
    - **Runtime Scripts (`background.js`, `content.js`):** Pure, lightweight Kotlin/JS (no Compose runtime) for fast tab injection — job-page detector, DOM/Shadow DOM form schema extractor, semantic autofiller, `DataTransfer` PDF attacher, shared `records` DTOs, and `webextension-polyfill` communicating with the UI panel via `browser.runtime.sendMessage`.
  - `frontend/apps/browser-extensions/chromium/` — Thin packaging target for **Chrome, Edge, Brave, and Arc** (MV3 `manifest.json` using `background.service_worker` + `side_panel`).
  - `frontend/apps/browser-extensions/firefox/` — Thin packaging target for **Firefox 109+** (MV3 `manifest.json` using `background.scripts` + `sidebar_action` + `browser_specific_settings.gecko`).
  - `frontend/apps/browser-extensions/safari/` — Thin packaging target for **Safari** (wraps the `core` JS bundle via `xcrun safari-web-extension-converter`).
- Register modules in `frontend/settings.gradle.kts` with `activeTab`, `sidePanel`, `storage`, and `http://localhost:8080/*` host permissions.

### Step 3: Gradle Packaging, `.zsh` Mise Tasks & Installation / Storefront Placeholders

- **Build & Package via Gradle (`.zsh` Mise wrappers):**
  - `mise run frontend:extension:build [chromium|firefox|safari|all]` (`.config/mise/tasks/frontend/extension/build.zsh`) invokes `./gradlew :frontend:apps:browser-extensions:<target>:packageExtension`, outputting both an unpacked `build/dist/` folder and a storefront-ready `build/distributions/<target>-extension.zip` (`.xpi` for Firefox).
- **A) Installing from Source:**
  - **Chromium (Chrome / Edge / Brave / Arc):** `chrome://extensions` → enable **Developer mode** → **Load unpacked** → `frontend/apps/browser-extensions/chromium/build/dist/`.
  - **Firefox:** `about:debugging#/runtime/this-firefox` → **Load Temporary Add-on…** → `frontend/apps/browser-extensions/firefox/build/dist/manifest.json`.
  - **Safari:** `mise run frontend:extension:build safari` runs `xcrun safari-web-extension-converter` on the built `core` bundle → build/run via Xcode → enable under **Safari → Settings → Extensions**.
- **B) Dedicated Storefront Publication Placeholders (Slotted, Not Yet Configured):**
  - `mise run frontend:extension:publish <chromium|firefox|safari>` (`.config/mise/tasks/frontend/extension/publish.zsh`) invokes `./gradlew :frontend:apps:browser-extensions:<target>:publishExtension` (placeholder task that validates the packaged archive and prints the required storefront credentials until configured):
    - **Chrome Web Store (`chromium`):** `CHROME_EXTENSION_ID`, `CHROME_CLIENT_ID`, `CHROME_CLIENT_SECRET`, `CHROME_REFRESH_TOKEN`.
    - **Mozilla Add-ons / AMO (`firefox`):** `AMO_JWT_ISSUER`, `AMO_JWT_SECRET` (for `web-ext sign` / AMO API).
    - **Mac App Store / Safari (`safari`):** `APPLE_TEAM_ID`, `ASC_API_KEY_ID` (for `xcrun notarytool` / App Store Connect).

---

## 4. Verification Plan & Testing Checklist

- [ ] **Offline HTML Fixture Tests (CI-Safe):** Save sanitized HTML snapshots of Greenhouse, Lever, Ashby, and Workday forms under `tests/ats-fixtures/` (never a root `src/` directory) and run Playwright/Jsoup tests verifying field extraction, mapping, and value injection with zero network calls.
- [ ] **Pure Kotlin Mapper Unit Tests:** Assert deterministic mapping of `List<FormFieldSchema>` against a mock candidate profile in `backend/service` tests.
- [ ] **Backend Route Tests:** Ktor `testApplication` coverage for `/api/applications/by-url`, `/api/jobs/quick-ingest`, and `/api/autofill/map`.
- [ ] **Live `--dry-run` Manual Smoke Test:** Load unpacked extension in Chrome and Firefox against a live ATS posting; verify field population, PDF attachment, and that submit buttons are never triggered automatically.
- [ ] Run `mise run check` (Detekt, Konsist, unit tests) across `backend` and `frontend`.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/110030_unified-browser-extension-and-ats-autofill.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
