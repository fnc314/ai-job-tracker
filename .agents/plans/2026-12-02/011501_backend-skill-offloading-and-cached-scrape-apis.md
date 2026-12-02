# Implementation Plan: @backend Skill Offloading, Firestore Scrape Caching & Compose-Ready APIs

**Status:** Completed  
**Date:** 2026-12-02  
**Target:** `backend/job-post-scraping`, `backend/service`, `firestore.rules`, `firestore.indexes.json`  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (High)  
**Session:** 25e5b33c-33f3-405f-9c8b-94f3be407770  
**Schema Authority:** [`tracker.schema.json`](../../../tracker.schema.json)  
**Depends On:** [`011500_records-skill-contracts-and-on-the-fly-jar-framework.md`](./011500_records-skill-contracts-and-on-the-fly-jar-framework.md)  

---

## 1. Executive Summary & Goals

This plan upgrades `@backend` (`backend/job-post-scraping` and `backend/service`) into the unified execution, deterministic enrichment, and Firestore caching layer for all offloaded `.agents/skills` and upcoming `@frontend/apps` Compose scrape workflows:

1. **Registry-Driven Orchestration Engine (No Duplicate Scrapers):** Refactor `backend/job-post-scraping` into a registry-driven orchestrator (`PortalSkillRegistry` + `JobScraperService` + `ScrapeOrchestrator`) coded strictly against `backend/skills/search/core`'s `PortalSkillDescriptor` / `PortalSearchProvider` / `PortalDetailProvider` contracts. Plan 2 does **not** rewrite or add portal scrapers inside `job-post-scraping` (Plan 3 supplies all 12 `backend/skills/search/<portal>` implementations); during Plan 2, thin temporary adapters bridge the existing 8 `*PortalScraper.kt` classes so all routes and caching are immediately testable, then Plan 3 swaps in the 12 migrated skill modules and deletes the legacy scrapers.
2. **Firestore Scrape Session & Posting Cache + Local Metadata Backfill:** Persist deterministic `/scrape` results in `scrape-sessions/{sessionId}` and `scraped-postings/{uuid}`, and port existing local `/scrape` metadata (`job-scraper/seen_jobs.json` — 253 postings across `2026-12-01` & `2026-12-02` — plus opt-in legacy `generated/scrape-results-*.md` backfill) into Firestore via `LocalScrapeCacheImporter` (`--import-local-scrapes [--dry-run]`, `mise run scrape:import-local`) so `@frontend/apps` Compose UI has real historical scrapes from day 1.
3. **Compose-Ready Investigation, `/rank`, `/apply` & Click-Through APIs:** Expose authenticated Ktor endpoints in `backend/service` enabling `@frontend/apps` Compose targets to trigger `/scrape`, browse past sessions, inspect role details, run `/rank` or `/apply` against any cached posting, update status (`REVIEWED`/`REJECTED`/`IGNORED`), and launch clickable apply links.
4. **General `/skills` Offloading Surface:** Expose `GET /skills`, `POST /skills/search/{portal}`, `POST /skills/search/{portal}/detail`, and `GET /skills/search/health` so `run-skill.zsh` (`auto`/`remote` modes) and future deterministic/AI-backed skills (`upskill`, `interview-prep`) delegate seamlessly to `@backend`.

---

## 2. Architecture & Design Principles

```mermaid
flowchart TB
  subgraph Clients["Clients (@frontend/apps Compose + Skill CLIs)"]
    UI["@frontend/apps Compose Targets<br/>(Scrape Runner, Session History, Role Inspector,<br/>Rank/Apply Triggers, Apply Link Launch)"]
    CLI[".agents/skills/_bin/run-skill.zsh<br/>(auto / remote HTTP delegation)"]
  end

  subgraph Service["@backend/service (Ktor / Cloud Run + ApiKeyAuthPlugin)"]
    SKILLS["Skill Discovery & Direct Portal Routes<br/>GET /skills<br/>POST /skills/search/{portal}<br/>POST /skills/search/{portal}/detail<br/>GET /skills/search/health"]
    SCRAPE["Scrape Session & Investigation Routes<br/>POST /jobs/scrape (alias /skills/scrape/run)<br/>GET /scrape/sessions<br/>GET /scrape/sessions/{sessionId}<br/>GET/POST /scrape/postings/{id}/detail|rank|apply|status"]
    RANK["Existing Pipelines<br/>RankScorer, AiRankingService (/ai/rank),<br/>ApplyPipelineCoordinator (/applications/apply)"]
  end

  subgraph Core["@backend/job-post-scraping + @records"]
    AGG["JobScraperService<br/>• 12 PortalSkillDescriptors (async fan-out)<br/>• PostingSimilarity (mass-posting clustering)<br/>• RankScorer quick-fit + Stage 2 location tier<br/>• Step 4.5 LinkedIn recruiter/peer search URLs"]
    REC["@records (records:parser)<br/>ScrapedPostingRecordBuilder,<br/>ScrapeSessionRecordBuilder, SkillToolJson"]
  end

  subgraph Firestore["Firebase / Firestore Cache"]
    SESS["scrape-sessions/{sessionId}"]
    POST["scraped-postings/{uuid}"]
    APPS["applications/{appId}"]
  end

  UI --> SCRAPE
  CLI --> SKILLS
  SKILLS --> AGG
  SCRAPE --> AGG
  SCRAPE --> RANK
  AGG --> REC
  SCRAPE --> SESS
  SCRAPE --> POST
  RANK --> APPS
```

### Design Invariants

- **Zero Ad-Hoc JSON / String Interpolation:** Replace manual `"""{"status":"SUCCESS",...}"""` responses in `ScrapingRoutes.kt` with `@Serializable` `@records` models serialized via `SkillToolJson`.
- **Idempotent Caching & Post-Fetch Enrichment:** Re-scraping an already-seen URL or `dedupKey` merges `sessionId` into `sessionIds`, increments `scrapeCount`, updates `lastScrapedAt`, and preserves existing `fitStatus`, `appliedToId`, and `fitRating` unless explicitly re-ranked.
- **Firestore Rules Delegation:** All modifications to `firestore.rules` MUST be delegated to the `firestore-rules-author` subagent (per project rules).
- **Zero Dockerfile Churn:** `backend/service/build.gradle.kts` already depends on `projects.jobPostScraping`; all 12 portal modules and `records` updates automatically package into `:backend:service:installDist` and `backend/Dockerfile` for Cloud Run.

---

## 3. Proposed Changes & Implementation Steps

### Step 1: Refactor `backend/job-post-scraping` into a Registry-Driven Orchestrator

> **Zero Scraper Duplication Boundary:** Individual portal scrapers live exclusively in `backend/skills/search/<portal>` (migrated in Plan 3). Plan 2 builds the orchestration, enrichment, and caching engine against `PortalSkillDescriptor` so `@backend` executes the exact same skill code as the local `.jar` tools.

#### [MODIFY] [`backend/job-post-scraping/build.gradle.kts`](../../../backend/job-post-scraping/build.gradle.kts)

- Add dependencies on `local.records.proto`, `local.records.parser`, `local.backend.job.post.ranking`, `projects.skills.runtime`, and `projects.skills.search.core`. (Plan 3 adds the 12 `projects.skills.search.*` modules when swapping out the temporary legacy adapters.)

#### [MODIFY] [`backend/job-post-scraping/.../JobScraperService.kt`](../../../backend/job-post-scraping/src/main/kotlin/dev/fnc314/aijobtracker/backend/scraping/JobScraperService.kt) & [`PortalScraper.kt`](../../../backend/job-post-scraping/src/main/kotlin/dev/fnc314/aijobtracker/backend/scraping/PortalScraper.kt)

- Introduce `PortalSkillRegistry` keyed by `SkillId.Search` (`Map<SkillId.Search, PortalSkillDescriptor>`), mapping each `SkillId.Search` (`ASHBY` through `WORKDAY`) cleanly without string keys. Incoming HTTP path/CLI arguments are parsed at the boundary via `SkillId.Search.fromSlugOrNull(...)` (returning HTTP 400 `SkillToolError` on unknown values).
- During Plan 2 (prior to Plan 3's migration), wrap the existing 8 legacy `*PortalScraper.kt` classes in thin internal adapter descriptors so all `/skills/search/*` and `/scrape/*` endpoints are runnable and testable immediately; Plan 3 replaces those adapters with the 12 migrated `backend/skills/search/<portal>` descriptors and deletes the legacy `*PortalScraper.kt` files.
- Execute selected descriptors concurrently via `coroutineScope` + `async` with per-portal error isolation and structured `PortalExecutionSummary` (succeeded, failed, error message).
- Provide `detail(id: SkillId.Search, target: String, postingId: String?): PortalDetailResponse` and `checkHealth(ids: Set<SkillId.Search>?): List<PortalHealthReport>` via `PortalHealthEvaluator`.
- Provide deterministic `ScrapeOrchestrator` service computing:
  1. Normalized URL (`UrlSanitizer.cleanUrl`) and `dedupKey` (`companySlug--titleSlug`).
  2. Deduplication against cached `scraped-postings` and tracked `applications`.
  3. Mass-posting consolidation using `PostingSimilarity` (`records:parser`) to populate nested `massPosting` (`groupId`, `locations`).
  4. Quick-fit scoring (`RankScorer.evaluate(..., activeWeights)`) and Stage 2 location tiering into nested `evaluation` (`quickFitBand`, `fitRating`, `verdict`) and `locationDetails` (`tier`, `workMode`).
  5. Referral search link generation into nested `links` (`canonicalApply`, `recruiterSearch`, `peerSearch`, preferring direct ATS URL over aggregator redirect when available).
- Remove legacy duplicate `backend/job-post-scraping/.../model/ScrapedJobPosting.kt` once migrated to `ScrapedPostingRecord`.

---

### Step 2: Firestore Cache Schema, Security Rules & Indexes

#### Firestore Collections

1. **`scrape-sessions/{sessionId}`** (UUIDv7 doc ID):
   - Persists `ScrapeSessionRecordBuilder.toRemoteMap(session)` with nested sub-objects (zero flat prefix sprawl): `sessionId`, `triggeredBy` (`ACTOR_USER`, `ACTOR_AGENT`, `ACTOR_SCHEDULER`), `status`, `query` (`terms`, `location`), `portals` (`requested`, `succeeded`, `failed`), `counts` (`discovered`, `newPostings`, `duplicates`, `massPostingGroups`), `postingUuids`, `createdAt`, `completedAt`.
2. **`scraped-postings/{uuid}`** (UUIDv7 or deterministic normalized hash ID):
   - Upserted via `ScrapedPostingRecordBuilder.toRemoteMap(posting)` with `SetOptions.merge()` so `sessionIds` uses `FieldValue.arrayUnion(sessionId)`, `scrapeCount` increments via `FieldValue.increment(1)`, and nested `links`, `massPosting`, `evaluation`, `locationDetails`, `compensation`, cached `description`, and `appliedToId`/`fitStatus` remain intact across sessions.

#### [MODIFY] [`firestore.rules`](../../../firestore.rules) (via `firestore-rules-author` subagent)

- Delegate to `firestore-rules-author` to add authenticated read/write validation rules for `scrape-sessions/{sessionId}` (validating nested `query`, `portals`, `counts` maps) and update `scraped-postings/{postingId}` rules for the nested proto sub-objects (`sessionIds`, `links`, `massPosting`, `evaluation`, `locationDetails`, `compensation`).

#### [MODIFY] [`firestore.indexes.json`](../../../firestore.indexes.json)

- Add composite indexes supporting `@frontend/apps` Compose queries:
  - `scrape-sessions`: `createdAt DESC` (single/collection list) and `status ASC, createdAt DESC`.
  - `scraped-postings`: `sessionIds CONTAINS, fitRating DESC` and `fitStatus ASC, lastScrapedAt DESC`.

---

### Step 3: Port Local `/scrape` Metadata into Firestore Cache (`LocalScrapeCacheImporter`)

To ensure `@frontend/apps` Compose targets can immediately browse real historical scrapes before new live runs occur, add a deterministic, idempotent importer that backfills local `/scrape` state into `scrape-sessions` and `scraped-postings`:

#### [NEW] `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/LocalScrapeCacheImporter.kt`

- **Primary Source (`job-scraper/seen_jobs.json`):**
  - Parses all entries (currently 253 postings across `2026-12-01` [248] and `2026-12-02` [5] spanning 8 portals with `first_seen`, `fit`, `status`, `portal`, `rank_score`, `rank_verdict`, `rank_date`).
  - Groups postings by `first_seen` date into synthetic historical `ScrapeSession` documents (`scrape-sessions/import-<YYYY-MM-DD>`, `triggeredBy = ACTOR_IMPORT`, `status = SCRAPE_COMPLETED`, populated nested `portals`, `counts`, `postingUuids`, `createdAt`).
  - Upserts each posting into `scraped-postings/{docId}` via `ScrapedPostingRecordBuilder.toRemoteMap()`, mapping:
    - `status`: `new` → `SCRAPED_POSTING_STATUS_NEW`, `ranked` / `evaluated` → `SCRAPED_POSTING_STATUS_REVIEWED`, `skipped` → `SCRAPED_POSTING_STATUS_IGNORED`, `expired` → `SCRAPED_POSTING_STATUS_REJECTED`.
    - `fit` → `evaluation.quickFitBand`; `rank_score` → `evaluation.fitRating` / `fitRating`; `rank_verdict` → `evaluation.verdict`.
    - `portal` → `source.channel` via `ApplicationChannel.fromPortalSlug(portal)` (and fallback domain matching for entries predating the `portal` field).
    - Pre-computes Step 4.5 `links.recruiterSearch` and `links.peerSearch` URLs for high/medium postings.
- **Opt-In Legacy Markdown Backfill (`--include-legacy-reports`):**
  - Optionally parses `generated/scrape-results-*.md` / `generated/scrape-ranked-unique-*.md` (e.g. `2026-11-19`) into dated `import-<YYYY-MM-DD>` sessions when explicitly requested, keeping default import focused on structured `seen_jobs.json` to avoid malformed legacy markdown noise.
- **Idempotency & Safety:** Uses `SetOptions.merge()` + `FieldValue.arrayUnion(sessionId)` so re-running never duplicates postings or overwrites newer `appliedToId` / `fitStatus` updates.

#### [MODIFY] [`backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/Main.kt`](../../../backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/Main.kt) & **[NEW]** `.config/mise/tasks/scrape/import-local.zsh`

- Wire `--import-local-scrapes [--dry-run] [--include-legacy-reports]` in `Main.kt` CLI handling (`BackendService.importLocalScrapes(...)`).
- Add `mise run scrape:import-local` task wrapper with `--dry-run` and `--include-legacy-reports` flags.

---

### Step 4: Expose Skill-Offloading & Compose-Ready Routes in `backend/service`

#### [NEW] `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/SkillRoutes.kt`

Mounted behind `ApiKeyAuthPlugin` in [`Main.kt`](../../../backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/Main.kt):

- `GET /skills` — returns `List<SkillDescriptorRecord>` for all registered backend skills & endpoints (self-discoverable catalog for local launchers and future skills).
- `POST /skills/search/{portal}` — accepts `PortalSearchQuery` JSON, runs single-portal search, returns `PortalSearchResponse`.
- `POST /skills/search/{portal}/detail` — accepts `{ "target": "...", "id": "..." }`, fetches full posting details, returns `PortalDetailResponse`.
- `GET /skills/search/health` & `GET /skills/search/{portal}/health` — executes bounded Step 4.75 health probes and returns `List<PortalHealthReport>`.

#### [MODIFY] [`backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/ScrapingRoutes.kt`](../../../backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/ScrapingRoutes.kt)

Upgrade `ScrapingRoutes` to expose full deterministic + AI-connected workflows for both CLI (`POST /jobs/scrape`, alias `POST /skills/scrape/run`) and `@frontend/apps` Compose UI:

| Method & Path | Purpose | `@records` / Pipeline Integration |
| --- | --- | --- |
| `POST /jobs/scrape` (`POST /skills/scrape/run`) | Run multi-portal scrape, deduplicate, score quick-fit, cluster mass postings, cache `ScrapeSession` + `ScrapedPosting`s in Firestore (unless `saveSeen=false`) | `ScrapeOrchestrator`, `ScrapeSessionRecord`, `ScrapedPostingRecord` |
| `GET /scrape/sessions` | List historical scrape sessions (`?limit=20&cursor=...`) for Compose session picker | `List<ScrapeSessionRecord>` |
| `GET /scrape/sessions/{sessionId}` | Hydrate cached session & postings (`?status=&portal=&fitBand=&onlyNew=`) without re-scraping | `{ session: ScrapeSessionRecord, postings: List<ScrapedPostingRecord> }` |
| `GET /scrape/postings/{postingId}` | Fetch single cached posting for role investigation pane | `ScrapedPostingRecord` |
| `POST /scrape/postings/{postingId}/detail` | Fetch full description via source portal `detail` provider if uncached, persist to Firestore `scraped-postings/{postingId}`, return `PortalDetailResponse` | `PortalDetailResponse` + Firestore cache update |
| `POST /scrape/postings/{postingId}/rank` | Run deterministic `RankScorer` + optional AI refinement (`AiRankingService` / `ApplyPipelineCoordinator`), update `fitRating` & nested `evaluation.verdict` in Firestore | `AiRankingResponse` + cached `ScrapedPostingRecord` |
| `POST /scrape/postings/{postingId}/apply` | Trigger `ApplyPipelineCoordinator.evaluateDeterministic(...)` (and optional drafting/AI flow) from cached posting, set `appliedToId` & `SCRAPED_POSTING_STATUS_APPLIED`, return `applicationId` + clickable `links.canonicalApply` | `ScrapedPostingStatus.SCRAPED_POSTING_STATUS_APPLIED` |
| `PATCH /scrape/postings/{postingId}/status` | Mark posting `REVIEWED`, `REJECTED`, `IGNORED`, or `APPLIED` from Compose UI swipe/button actions | `ScrapedPostingStatus` |

#### [MODIFY] [`backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/Main.kt`](../../../backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/Main.kt) & [`backend/build.gradle.kts`](../../../backend/build.gradle.kts)

- Register `skillRoutes()` alongside `scrapingRoutes()` under `ApiKeyAuthPlugin`.
- Add `assembleAllSkillJars` aggregate Gradle task in `backend/build.gradle.kts`.
- Register `backend-skills-*` artifacts in `gradle/local.versions.toml` and `backend/settings.gradle.kts`.

#### Future Non-Search Skill Registration Hook

Document and wire `SkillRegistry` keyed by `sealed interface SkillId` (`Map<SkillId, SkillExecutor<*, *>>`) in `backend/service` so both `SkillId.Search` and Phase 4 `SkillId.Workflow` skills (`SkillId.Workflow.UPSKILL` → `POST /skills/upskill/analyze` combining deterministic tracker diff + `AiUpskillService`; `SkillId.Workflow.INTERVIEW_PREP` → `POST /skills/interview/prep` combining `outcome.md`/tracker context + `AiInterviewService`) plug into `GET /skills` and `ApiKeyAuthPlugin` with zero raw string keys or routing boilerplate.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

- `./gradlew :backend:job-post-scraping:test` — Unit tests for `JobScraperService` concurrent fan-out, per-portal failure isolation, `PostingSimilarity` mass-posting clustering, quick-fit scoring, and dedup against existing URLs/applications.
- `./gradlew :backend:service:test` — Ktor `testApplication` integration tests with mocked Firestore & `JobScraperService` verifying:
  - `ApiKeyAuthPlugin` enforcement across `/skills/*` and `/scrape/*`.
  - `GET /skills`, `POST /skills/search/{portal}`, `POST /skills/search/{portal}/detail`, `GET /skills/search/health`.
  - `POST /jobs/scrape` persistence into `scrape-sessions` + `scraped-postings`.
  - `GET /scrape/sessions`, `GET /scrape/sessions/{sessionId}`, `POST /scrape/postings/{id}/detail|rank|apply`, and `PATCH /scrape/postings/{id}/status`.
  - `LocalScrapeCacheImporter` unit tests verifying `job-scraper/seen_jobs.json` grouping by `first_seen`, status/fit/rank mappings, and idempotent re-import behavior.
- `./gradlew :backend:service:installDist` — Confirm clean distribution packaging with zero duplicate JAR filename collisions in `service/build/install/service/lib/`.
- `mise run dev:detekt` & `mise run dev:konsist` & `mise run dev:guards`.

### Manual Verification

- Run `mise run scrape:import-local --dry-run` and verify grouped session counts (`2026-12-01`: 248, `2026-12-02`: 5), then run live import and verify `GET /scrape/sessions` returns the imported historical sessions for `@frontend/apps`.
- Start local backend (`mise run remote:local:run`), trigger `POST /jobs/scrape`, inspect cached `scrape-sessions` and `scraped-postings` documents, then call `GET /scrape/sessions/{sessionId}`, `POST /scrape/postings/{id}/detail`, and `POST /scrape/postings/{id}/rank` to verify full round-trip caching.
- Verify `backend/Dockerfile` builds cleanly (`mise run remote:deploy:service --local` or `docker build` dry check).

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-02/011501_backend-skill-offloading-and-cached-scrape-apis.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
