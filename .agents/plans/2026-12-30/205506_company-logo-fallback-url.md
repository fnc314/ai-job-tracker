# Implementation Plan: Tracker-Wide Company Logo Fallback URL (`google.com/s2/favicons`)

**Status:** Completed  
**Date:** 2026-12-30  
**Target:** `records`, `backend`, and `frontend` (cross-subsystem)  
**Harness:** Antigravity  
**Model:** Gemini  
**Session:** `a46e7d80-d346-401b-8f5c-4743d695793a`  

---

## 1. Executive Summary & Goals

`logos.hunter.io/<domain>` serves `image/avif` for many companies (e.g., `https://logos.hunter.io/dropbox.com`). Because Skiko/Skia on JVM Desktop (`org.jetbrains.skia.Image.makeFromEncoded`) does not bundle an AVIF codec, Coil's `SkiaImageDecoder` throws `IllegalArgumentException: Failed to Image::makeFromEncoded` and falls back to an error border/monogram.

This plan introduces a first-class, tracker-wide **`logoFallbackUrl`** field (`https://www.google.com/s2/favicons?domain=<domain>&sz=128`, always `image/png`) across the entire stack so that whenever the primary `logoUrl` fails to load or decode (AVIF, HTTP error, or undersized image), `CompanyLogoImage` automatically falls back to `logoFallbackUrl` before falling back to the company monogram.

---

## 2. Architecture & Design Principles

```mermaid
flowchart LR
  A["Primary logoUrl\n(e.g. logos.hunter.io)"] -->|"Load / Decode OK"| B["Render Primary Logo"]
  A -->|"Error / AVIF Decode Fail / Too Small"| C{"fallbackLogoUrl\navailable?"}
  C -->|"Yes"| D["Retry with logoFallbackUrl\n(google.com/s2/favicons?domain=...&sz=128)"]
  D -->|"Load OK"| E["Render Fallback PNG Logo"]
  D -->|"Error / Too Small"| F["Render Monogram + Error Border"]
  C -->|"No"| F
```

- **Schema-first (`records/proto`):** Add `string logo_fallback_url = 19;` to `Company` in `tracker/company.proto` (matching `string logo_url = 9;`).
- **Deterministic derivation:** Derive `https://www.google.com/s2/favicons?domain=<cleanDomain>&sz=128` from (in order): company `website`/`domain`, or the host path of `https://logos.hunter.io/<domain>`.
- **Zero-regression backwards compatibility:** `logoFallbackUrl` is optional (`String? = null`) across Firestore documents, Ktor JSON payloads, KMP data models, and `CompanyLogoImage`.
- **Coding standards:** Explicit visibility modifiers, full KDoc on all non-`private` declarations, `modifier: Modifier = Modifier` first optional parameter on Composables, 2-space indentation, and design-system tokens only (no hardcoded `.dp`).

---

## 3. Proposed Changes & Implementation Steps

### 3.1 `records/proto`
- **`records/proto/src/main/proto/tracker/company.proto`**:
  - Add `string logo_fallback_url = 19;` to `message Company`.

### 3.2 `backend` (Enrichment, Persistence & Backfill)
- **`backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/CompanyLogoFallback.kt` [NEW]**:
  - Pure helper `internal object CompanyLogoFallback` with `internal fun resolveFallbackUrl(website: String?, logoUrl: String?): String?` that extracts a clean domain (stripping scheme, `www.`, and path) and returns `"https://www.google.com/s2/favicons?domain=$domain&sz=128"`.
- **`backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/CompanyEnrichmentService.kt`**:
  - Add `logoFallbackUrl: String? = null` to enrichment request/merge logic.
  - Populate `logoFallbackUrl` in Firestore whenever `website` or `logoUrl` is present and `logoFallbackUrl` is blank.
- **`backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/CompanyMetricsService.kt`**:
  - Extend `migrateCompanyLogos(dryRun: Boolean)` (or add a backfill pass) to populate `logoFallbackUrl` on all existing Firestore `companies` documents that have `website` or `logoUrl` but no `logoFallbackUrl`.
- **`backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/BackendService.kt` & `routes/TrackerRoutes.kt`**:
  - Thread `logoFallbackUrl` through company create/update/read endpoints and Firestore serialization.

### 3.3 `frontend/core/data` & `frontend/core/widgets`
- **`frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/model/Company.kt`**:
  - Add `public val logoFallbackUrl: String? = null` with KDoc.
- **`frontend/core/data/...` (Repository / DTO / Factory)**:
  - Deserialize `logoFallbackUrl` from Firestore / backend JSON (and derive client-side fallback from `website` / `logoUrl` if a cached document hasn't been backfilled yet).
- **`frontend/core/widgets/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/widgets/CompanyLogoImage.kt`**:
  - Add optional `fallbackLogoUrl: String? = null` parameter.
  - Maintain `var usingFallback by remember(logoUrl, fallbackLogoUrl) { mutableStateOf(false) }`.
  - Resolve `val effectiveUrl = if (!usingFallback && !logoUrl.isNullOrBlank()) logoUrl else fallbackLogoUrl`.
  - On `AsyncImagePainter.State.Error` (or undersized `Success`), if `!usingFallback && !fallbackLogoUrl.isNullOrBlank()`, flip `usingFallback = true` so Coil automatically loads `fallbackLogoUrl` instead of immediately showing an error state.

### 3.4 `frontend/features/*/ui` & `domain`
- Thread `logoFallbackUrl` from `Company` / `JobApplication` into UI models and `CompanyLogoImage(logoUrl = ..., fallbackLogoUrl = ...)` across:
  - `features/companies-list` (`CompanyCard`, `CompaniesListScreen`)
  - `features/company-details` (`CompanyDetailsScreen`)
  - `features/job-applications-list` (`JobApplicationsListScreen`, `JobApplicationItemUiModel`)
  - `features/job-application-details` (`JobApplicationDetailsScreen`)

### 3.5 Firestore Backfill
- Run the company logo migration/backfill against Firestore (`dryRun = true` first, then `dryRun = false`) so every existing company document gets `logoFallbackUrl` populated.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests
1. **Unit tests:**
   - `CompanyLogoFallbackTest` (domain extraction from `website`, `https://logos.hunter.io/<domain>`, edge cases).
   - `./gradlew -p backend :service:test`
   - `./gradlew -p frontend :core:data:jvmTest :core:widgets:jvmTest`
2. **Static analysis & standards:**
   - `mise run dev:detekt`
   - `mise run dev:konsist`
3. **Compilation:**
   - `./gradlew -p frontend :apps:desktop:compileKotlinJvm`

### Manual Verification
1. Launch the Desktop app (`mise run frontend:desktop:run`) and scroll to Dropbox (and other `logos.hunter.io` AVIF companies).
2. Confirm the Dropbox logo renders via `google.com/s2/favicons?domain=dropbox.com&sz=128` without an error border.

---

## 5. Bookkeeping

- [ ] Plan persisted at `.agents/plans/2026-12-30/205506_company-logo-fallback-url.md` (kebab-case title)
- [ ] Registry `README.md` row added / status synchronized
- [ ] Craft a single commit of all changed files
- [ ] Stage changed files and craft a commit message based on the name of this file
- [ ] Push `git push origin main`
- [ ] Cut a new minor release via `mise run admin:release --minor` (including all pending changes up to this point)
