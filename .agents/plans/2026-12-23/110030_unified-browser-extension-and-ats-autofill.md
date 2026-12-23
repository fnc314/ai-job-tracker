# Implementation Plan: Unified Browser Extension and ATS Form-Fill Companion

**Status:** Draft / Proposed  
**Date:** 2026-12-23  
**Target:** `frontend` and `backend` (cross-subsystem)  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon  
**Session:** dabe55fd-6a23-4a06-ba70-335ea290158b  

---

## 1. Executive Summary & Goals

Build a single, cross-browser **Manifest V3 (MV3) WebExtension** written in **Kotlin/JS** (`frontend/apps/extension`) that unifies **1-Click Job Capture** and **Assistive ATS Form-Fill** directly inside the user's active browser tab.

By binding the active tab's canonical URL to the application record in `backend/service`, the extension adapts automatically to the application's lifecycle state—capturing new postings, autofilling ATS forms, attaching the exact tailored Typst-compiled PDFs, and emitting the `SUBMITTED` event once the user clicks Submit.

### Goals

- Cross-browser compatibility across Chrome, Edge, Brave, Arc, Firefox (109+), and Safari (via `safari-web-extension-converter`) from a single Kotlin/JS codebase.
- Shared `records` domain models/DTOs between `frontend/apps/extension` and `backend/service`.
- URL-bound application lookup (`GET /api/applications/by-url`) to seamlessly link any ATS tab to its tracked record and tailored PDFs.
- Two-layer ATS form-fill (semantic selectors for Greenhouse/Lever/Ashby/Workable + accessibility-tree LLM mapper for Workday/iCIMS/custom forms) with strict human-in-the-loop submission.

---

## 2. Architecture & Design Principles

- **Kotlin/JS over Kotlin/Wasm:** MV3 Content Security Policies restrict `wasm-unsafe-eval` in several browser contexts; Kotlin/JS produces smaller, faster-loading bundles for content scripts, background service workers, and popups.
- **Lifecycle-Aware Extension UI:**
  - *Untracked URL* → **Capture & Rank** (`POST /api/jobs/quick-ingest`).
  - *`RANKED` / `DRAFTING`* → Live fit score, rationale, and drafting status badge.
  - *`DRAFTED`* → **Autofill Form** + **Attach Tailored CV & Cover Letter** (fetched from `backend/service` for that application ID).
  - *Post-Submit* → **1-Click "Mark Submitted"** (`POST /api/applications/{id}/submit`).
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

### Step 2: Kotlin/JS MV3 Extension Module (`frontend/apps/extension`)

- Add `frontend/apps/extension` to `frontend/settings.gradle.kts` targeting `js(IR)` with `browser {}` binaries.
- Depend on shared `records` DTOs and `webextension-polyfill` for cross-browser `browser.*` compatibility.
- Implement three entry points:
  - `background.js` — Service worker communicating with `http://localhost:8080`.
  - `content.js` — DOM/Shadow DOM form schema extractor, semantic autofiller, and `DataTransfer` file-input PDF attacher.
  - `popup.js` — Lifecycle-aware action panel (Capture / Status / Autofill / Mark Submitted).
- Bundle `manifest.json` (MV3) with `activeTab`, `storage`, and `http://localhost:8080/*` host permissions.

### Step 3: Mise Tasks & Packaging

- Add `mise run frontend:extension:build` to compile and package `frontend/apps/extension/build/dist/` ready for "Load Unpacked" in Chrome/Firefox/Edge.

---

## 4. Verification Plan & Testing Checklist

- [ ] **Offline HTML Fixture Tests (CI-Safe):** Save sanitized HTML snapshots of Greenhouse, Lever, Ashby, and Workday forms under `src/test/resources/ats-fixtures/` and run Playwright/Jsoup tests verifying field extraction, mapping, and value injection with zero network calls.
- [ ] **Pure Kotlin Mapper Unit Tests:** Assert deterministic mapping of `List<FormFieldSchema>` against a mock candidate profile in `backend/service` tests.
- [ ] **Backend Route Tests:** Ktor `testApplication` coverage for `/api/applications/by-url`, `/api/jobs/quick-ingest`, and `/api/autofill/map`.
- [ ] **Live `--dry-run` Manual Smoke Test:** Load unpacked extension in Chrome and Firefox against a live ATS posting; verify field population, PDF attachment, and that submit buttons are never triggered automatically.
- [ ] Run `mise run check` (Detekt, Konsist, unit tests) across `backend` and `frontend`.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/110030_unified-browser-extension-and-ats-autofill.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [ ] Craft a single commit of all changed files
- [ ] Stage changed files and craft a commit message based on the name of this file
- [ ] Push `git push origin main`
