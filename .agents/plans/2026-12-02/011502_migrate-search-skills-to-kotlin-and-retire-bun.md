# Migration Plan: Migrate All 12 *-search Skills to Kotlin Modules & Retire Bun Repository-Wide

**Status:** Completed  
**Date:** 2026-12-02  
**Target:** `backend/skills/search/*`, `.agents/skills/*-search`, `.agents/skills/job-scraper`, `mise.toml`, `.config/mise/tasks`, `.github/workflows/ci.yml`  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (High)  
**Session:** 25e5b33c-33f3-405f-9c8b-94f3be407770  
**Depends On:** [`011500_records-skill-contracts-and-on-the-fly-jar-framework.md`](./011500_records-skill-contracts-and-on-the-fly-jar-framework.md), [`011501_backend-skill-offloading-and-cached-scrape-apis.md`](./011501_backend-skill-offloading-and-cached-scrape-apis.md)  

---

## 1. Executive Summary & Goals

This plan executes the full migration of all 12 `.agents/skills/*-search` portal scrapers from TypeScript/`bun` scripts into nested Kotlin/JVM skill modules under `backend/skills/search/<portal>`, switches all skill & `mise` invocations to `.agents/skills/_bin/run-skill.zsh` (`auto` mode default: `@backend` when available, on-the-fly `.jar` fallback locally), and completely removes `bun` from the repository:

1. **12 Nested Kotlin Skill Modules (`backend/skills/search/<portal>`):** Implement full flag, `search`, `detail`, and `health` parity for all 12 portals using `tools.plugins.projects.skill.tool`, `@records` models, and Ktor CIO.
2. **Unique Path-Derived JAR Naming:** Organize sources cleanly at `backend/skills/search/<portal>/` while deriving unique artifact/fat-JAR names (`skills-search-<portal>.jar` in `installDist`, `<portal>-search-skill.jar` for `skillJar`) to prevent distribution collisions and keep parallel JVM processes identifiable.
3. **Zero-Bun Repository:** Update all 12 `*-search/SKILL.md` files, `.agents/skills/job-scraper/SKILL.md`, `.config/mise/tasks/search/scrape.zsh`, `.github/workflows/ci.yml`, `.github/PULL_REQUEST_TEMPLATE.md`, and `mise.toml` to eliminate every `bun` dependency and delete `.agents/skills/*-search/cli/`.

---

## 2. Architecture & Design Principles

### Directory Structure & JAR Naming Rationale

- **Module Directory Layout:** `backend/skills/search/<portal>` mirrors existing nested hierarchies (`frontend/features/<feature>/*` and `internal/apps/terminal/roadmap`), keeping Gradle subproject paths (`:skills:search:ashby` ... `:skills:search:workday`) and Dokka navigation cleanly grouped under `backend/skills/search/`.
- **Why Unique JAR Names (Not the Same `.jar` Filename):**
  1. `backend/service`'s `:backend:service:installDist` (`backend/Dockerfile`) copies every transitive dependency into a single flat `service/build/install/service/lib/` directory — identical JAR filenames across `:skills:search:*` modules overwrite each other or fail distribution tasks.
  2. Gradle's `group:artifact` coordinates (`dev.fnc314.aijobtracker.backend.skills.search:skills-search-<portal>`) and `local.versions.toml` aliases require unique artifact names.
  3. On-the-fly JAR caching, `jps`/process monitoring during parallel `/scrape` runs, and CI logs remain unambiguous when each module emits `<portal>-search-skill.jar`.
- Therefore, `SkillToolConventionPlugin` automatically derives:
  - Thin library JAR `archivesName`: `skills-search-<portal>` (path-derived).
  - Executable fat JAR: `backend/skills/search/<portal>/build/libs/${id.slug}-skill.jar` configured via type-safe `SkillToolId` (`SkillToolId.Search.*` / `SkillToolId.Workflow.*`).

```kotlin
// Example build.gradle.kts in backend/skills/search/ashby/build.gradle.kts
import dev.fnc314.aijobtracker.gradle.plugins.functional.SkillToolId

plugins {
  alias(tools.plugins.projects.skill.tool)
}

skillTool {
  id.set(SkillToolId.Search.ASHBY)
}

application {
  mainClass.set("dev.fnc314.aijobtracker.backend.skills.search.ashby.MainKt")
}

dependencies {
  implementation(projects.skills.search.core)
}
```

---

## 3. Proposed Changes & Implementation Steps

### Step 1: Register 12 Search Skill Modules in Gradle & Catalog

#### [MODIFY] [`backend/settings.gradle.kts`](../../../backend/settings.gradle.kts) & [`gradle/local.versions.toml`](../../../gradle/local.versions.toml)

- Include `:skills:search:ashby`, `:skills:search:freehire`, `:skills:search:greenhouse`, `:skills:search:hn-hiring`, `:skills:search:icims`, `:skills:search:lever`, `:skills:search:linkedin`, `:skills:search:remoteok`, `:skills:search:smartrecruiters`, `:skills:search:taleo`, `:skills:search:workable`, `:skills:search:workday`.
- Add corresponding `backend-skills-search-<portal>` entries to `gradle/local.versions.toml`.

---

### Step 2: Implement All 12 Kotlin Portal Modules (`backend/skills/search/<portal>`)

Each module provides:

- `<Portal>SearchSkill.kt`: Implements `PortalSkillDescriptor`, `PortalSearchProvider`, and `PortalDetailProvider` (where supported), strictly parsing into `@records` `ScrapedPostingRecord` / `PortalSearchResponse` / `PortalDetailResponse`.
- `Main.kt`: ~12-line entrypoint delegating to `PortalSearchCliApp(<Portal>SearchSkill.descriptor)`.
- `<Portal>SearchSkillTest.kt`: Offline Ktor `MockEngine` unit tests covering `search`, `detail`, HTML entity decoding, empty/429/error handling, and JSON schema conformance.

| # | Module Path (`backend/skills/search/...`) | `SkillId` | Migrated Endpoints & Required Behavioral Parity |
| --- | --- | --- | --- |
| 1 | `ashby` | `SkillId.Search.ASHBY` | `GET api.ashbyhq.com/posting-api/job-board/{board}` (`-b`, `-l`, `--limit`, `isRemote`, `publishedAt`, `detail <board> <jobId>`) |
| 2 | `freehire` | `SkillId.Search.FREEHIRE` | `GET ${FREEHIRE_API_URL:-https://freehire.me}/api/v1/jobs` & `/api/v1/jobs/{slug}` (all facets: `--region`, `--country`, `--city`, `--seniority`, `--category`, `--skill`, `--company`, `--remote`, `--jobage`, `--facet`, `--page`; fixes broken `/api/jobs` path) |
| 3 | `greenhouse` | `SkillId.Search.GREENHOUSE` | `GET boards-api.greenhouse.io/v1/boards/{board}/jobs` & `/jobs/{id}` (`-b`, `-l`, `--jobage`, `--limit`, `detail`, full 10-board default list) |
| 4 | `hn-hiring` | `SkillId.Search.HN_HIRING` | Algolia HN API (`hn.algolia.com/api/v1/`) latest `"Ask HN: Who is hiring?"` thread + comment parsing (`company`, `role`, `snippet`, HTML entity decoding) |
| 5 | `icims` | `SkillId.Search.ICIMS` | `GET https://{portal}/jobs/search?ss=1&searchKeyword=...&in_iframe=1` (live portals: `careers-compsych.icims.com`, `careers-shure.icims.com`, `careers-stonex.icims.com`, `careers-benjaminmoore.icims.com`; `<div class="row">` parsing, absolute/relative `/jobs/{id}/{slug}/job`, Remote detection, interleaved portals, `detail` JSON-LD `JobPosting`) |
| 6 | `lever` | `SkillId.Search.LEVER` | `GET api.lever.co/v0/postings/{site}` (`-b`, `-l`, `--jobage`, `--limit`, `detail <site> <id>`) |
| 7 | `linkedin` | `SkillId.Search.LINKEDIN` | Public `jobs-guest/jobs/api/seeMoreJobPostings/search` & `/jobPosting/{id}` (`--location`, `--remote`, `--jobage`, `--page`, `--limit`, `detail`, 429/5xx exponential backoff) |
| 8 | `remoteok` | `SkillId.Search.REMOTEOK` | `GET remoteok.com/api` (keyword/tag/location filtering, transparent salary band parsing, HTML decoding) |
| 9 | `smartrecruiters` | `SkillId.Search.SMARTRECRUITERS` | `GET api.smartrecruiters.com/v1/companies/{id}/postings` & `/{jobId}` (`-c`, `-l`, `--limit`, `detail`) |
| 10 | `taleo` | `SkillId.Search.TALEO` | `GET https://{sub}.taleo.net/careersection/{sec}/jobsearch.ftl?lang=en` (`portal` ID + cookies) → `POST /careersection/rest/jobboard/searchjobs` (live tenants: `cfopitt:pitt_staff_external`, `hyatt:1`, `schneider:1`, plus `subdomain:section` syntax, interleaved results) + `detail` parsing `descRequisition` with deduplicated rich text blocks |
| 11 | `workable` | `SkillId.Search.WORKABLE` | `GET apply.workable.com/api/v1/widget/accounts/{account}?details=true` (`-a`, `--limit`, clean HTTP 200 empty-array handling) |
| 12 | `workday` | `SkillId.Search.WORKDAY` | `POST https://{host}/wday/cxs/{tenant}/{site}/jobs` & `GET ...{externalPath}` (`-t`, `-l`, `--limit`, `detail <tenant> <externalPath>`, round-robin interleaving across tenants so `nvidia` does not starve `target`/`paypal`/`autodesk`) |

---

### Step 2.5: Wire All 12 Skill Descriptors into `PortalSkillRegistry` & Delete Legacy Scrapers

#### [MODIFY] [`backend/job-post-scraping/build.gradle.kts`](../../../backend/job-post-scraping/build.gradle.kts) & `PortalSkillRegistry`

- Add dependencies on all 12 `projects.skills.search.*` modules in `backend/job-post-scraping/build.gradle.kts`.
- Register all 12 `PortalSkillDescriptor`s (`ashby` through `workday`) directly into `PortalSkillRegistry` so `@backend` executes the exact same skill code as the local `.jar` tools.

#### [DELETE] Legacy `*PortalScraper.kt` Files & Temporary Adapters

- Remove the 8 superseded scrapers and their Plan 2 temporary adapters from `backend/job-post-scraping/src/main/kotlin/.../scraping/`:
  - `AshbyPortalScraper.kt`, `FreeHirePortalScraper.kt`, `GreenhousePortalScraper.kt`, `HackerNewsPortalScraper.kt`, `LeverPortalScraper.kt`, `RemoteOkPortalScraper.kt`, `SmartRecruitersPortalScraper.kt`, `WorkdayPortalScraper.kt`.

---

### Step 3: Update Skill Docs & `mise` Scrape Task

#### [MODIFY] All 12 `.agents/skills/*-search/SKILL.md` Files

- Replace `bun run .agents/skills/<portal>-search/cli/src/cli.ts ...` invocations and `allowed-tools` directives with `.agents/skills/_bin/run-skill.zsh <portal>-search ...`.
- Document `--mode auto|local|remote` (defaulting to `auto`).
- Preserve `enabled: true` toggle semantics.

#### [MODIFY] [`.agents/skills/job-scraper/SKILL.md`](../../../.agents/skills/job-scraper/SKILL.md)

- Replace Step 1a (`bun --version` check) with `java -version` / `run-skill.zsh` check.
- Update Step 1b/Step 2 to invoke `.agents/skills/_bin/run-skill.zsh <portal> ...` (or batch `mise run search:scrape --json` when `@backend` offloading is preferred).

#### [MODIFY] [`.config/mise/tasks/search/scrape.zsh`](../../../.config/mise/tasks/search/scrape.zsh)

- Fix the broken `:backend:job-post-scraping:run` invocation by executing the offloaded scrape workflow (supporting `--mode auto|local|remote` and forwarding `--query`, `--limit`, `--priority`, `--focus`, `--no-save-seen`, `--json`, `--summary`, `--health`).

---

### Step 4: Complete `bun` Retirement

#### [DELETE] Legacy TypeScript/Bun CLI Directories

Remove all 12 `.agents/skills/*-search/cli/` directories (`package.json`, `tsconfig.json`, `src/*.ts`, `bun.lock*`) once Kotlin `MockEngine` tests and live parity checks pass.

#### [MODIFY] [`mise.toml`](../../../mise.toml)

- Remove `bun = "1.4.5"` from `[tools]`.

#### [MODIFY] [`.github/workflows/ci.yml`](../../../.github/workflows/ci.yml) & [`.github/PULL_REQUEST_TEMPLATE.md`](../../../.github/PULL_REQUEST_TEMPLATE.md)

- Remove the `bun` CI job (`oven-sh/setup-bun`, `bun install`, `bun run typecheck`, `bun test`) in `.github/workflows/ci.yml` and ensure the Kotlin backend/records CI job exercises `./gradlew :backend:test :backend:assembleAllSkillJars`.
- Remove `bun test / bun run typecheck` from `.github/PULL_REQUEST_TEMPLATE.md`.
- Audit `README.md`, `SETUP.md`, `CONTRIBUTING.md`, and `docs/` for stale `bun` mentions and update them.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

- `./gradlew :backend:test` — Offline Ktor `MockEngine` unit tests for all 12 portals (`search`, `detail`, `health`, 429 retry, entity decoding, empty payloads), `PortalSkillRegistry` exhaustive check (`registry.keys == SkillId.Search.entries.toSet()`), `JobScraperService`, and `backend:service` Ktor route tests.
- `./gradlew :backend:assembleAllSkillJars` — Builds all 12 uniquely named `<portal>-search-skill.jar` artifacts cleanly.
- `./gradlew :backend:service:installDist` — Verifies Cloud Run distribution packages all 12 portals without JAR filename conflicts.
- `mise run dev:detekt` & `mise run dev:konsist` & `mise run dev:guards`.

### Live Smoke & `bun`-Removal Verification

- Verify `grep -rn "\bbun\b" mise.toml .github/ .agents/skills/ .config/mise/` returns zero matches.
- Verify all 12 portals via `.agents/skills/_bin/run-skill.zsh <portal>-search search ... --mode local` and `--mode auto`:
  - Spot-check `ashby-search`, `greenhouse-search`, `lever-search`, `smartrecruiters-search`, `workday-search` (multi-tenant interleaving), `freehire-search` (`/api/v1/jobs`), `icims-search` (`Mobile`), `taleo-search` (`engineer`), `linkedin-search` (`detail`), `remoteok-search`, `hn-hiring-search`, and `workable-search`.
- Run `/scrape` end-to-end with no `bun` binary on `PATH`.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-02/011502_migrate-search-skills-to-kotlin-and-retire-bun.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
