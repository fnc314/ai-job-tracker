# Implementation Plan: Canonical @records Skill Contracts & On-the-Fly JAR Offloading Framework

**Status:** Completed  
**Date:** 2026-12-02  
**Target:** `records`, `gradle/tools/plugins-projects`, `backend/skills/runtime`, `backend/skills/search/core`, `.agents/skills/_bin`  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (High)  
**Session:** 25e5b33c-33f3-405f-9c8b-94f3be407770  
**Schema Authority:** [`tracker.schema.json`](../../../tracker.schema.json)  

---

## 1. Executive Summary & Goals

This plan establishes the foundational contract, build, and runtime layers required to replace ad-hoc TypeScript/`bun` skill scripts with deterministic, strongly typed Kotlin/JVM projects backed by `@records` and deployable both as on-the-fly local `.jar` tools and in-process `@backend` endpoints:

1. **Definitive `@records` Contracts (Protobuf + JSON):** Eliminate ad-hoc JSON DTOs (`ScrapedJobPosting`, untyped Bun JSON maps, and raw string-interpolated HTTP responses) by introducing canonical Protobuf schemas (`skill_tool.proto`, `scrape_session.proto`, expanded `scraped_posting.proto` & `enums.proto`) paired 1:1 with `@Serializable` Kotlin models (`SkillToolModels.kt`) and Interface-First Naming converters (`toProto()`, `fromProto()`, `toRemoteMap()`).
2. **Reusable Gradle Convention Plugin (`projects-skill-tool`):** Declare a `projects-skill-tool` convention plugin in `gradle/tools.versions.toml` (reserving `gradle/libs.versions.toml` strictly for 3rd-party dependencies, and `gradle/local.versions.toml` for local module coordinates) so any Kotlin skill project compiles incrementally into an executable fat JAR (`<skill>-skill.jar`) from local source in a 5-line `build.gradle.kts`.
3. **General Skill-Offloading Runtime & 3-Mode Launcher (`[local, auto, remote]`):** Provide `backend/skills/runtime`, `backend/skills/search/core`, and `.agents/skills/_bin/run-skill.zsh` supporting all three execution modes (`auto` default, `local`, `remote`) so AI models operate strictly against deterministic, schema-validated JSON payloads rather than parsing HTML/scripts themselves.
4. **Blueprint for Offloading Remaining `.agents/skills`:** Establish the reusable `SkillExecutor<Req, Res>` SAM + `SkillCommand` + `/skills/...` pattern so downstream skills (`job-scraper`, `upskill`, `job-application-assistant`) can be offloaded cleanly behind `@backend` (deterministic Kotlin computation + `backend/ai/client` calls).

---

## 2. Architecture & Design Principles

```mermaid
flowchart LR
  subgraph Invocation["Skill Invocation (.agents/skills/_bin/run-skill.zsh)"]
    MODE["Execution Mode<br/>auto (default) | local | remote"]
    LOCAL["local<br/>gradlew :skills:...:skillJar<br/>java -jar build/libs/&lt;id&gt;-skill.jar"]
    REMOTE["remote<br/>HTTP + X-Api-Key -> @backend<br/>(fail fast if unreachable)"]
    MODE -->|auto + backend up| REMOTE
    MODE -->|auto + offline/transport err| LOCAL
    MODE -->|local| LOCAL
    MODE -->|remote| REMOTE
  end

  subgraph Records["@records (Definitive Contracts)"]
    PROTO["records:proto<br/>enums.proto, scraped_posting.proto,<br/>scrape_session.proto, skill_tool.proto"]
    PARSER["records:parser<br/>SkillToolModels.kt, SkillToolJson,<br/>ScrapedPostingRecordBuilder"]
    PROTO --> PARSER
  end

  subgraph Runtime["Skill Offloading Framework"]
    PLUGIN["tools.plugins.projects.skill.tool<br/>(gradle/tools.versions.toml)"]
    RT["backend:skills:runtime<br/>SkillExecutor SAM, SkillCommand,<br/>SkillHttpClientFactory, SkillOutputRenderer"]
    SC["backend:skills:search:core<br/>PortalSearchProvider SAM, PortalDetailProvider SAM,<br/>HtmlTextUtils, Interleaver, PortalHealthEvaluator"]
    RT --> SC
  end

  PARSER --> RT
  PLUGIN -. configures .-> RT
  PLUGIN -. configures .-> SC
```

### Mandatory Repository Invariants

- **Strict Catalog Separation:**
  - `gradle/libs.versions.toml`: 3rd-party libraries & external plugins only.
  - `gradle/tools.versions.toml`: Repository Gradle convention plugins (`projects-skill-tool`).
  - `gradle/local.versions.toml`: Local monorepo module coordinates (`backend-skills-runtime`, `backend-skills-search-core`, etc.).
- **Explicit API & KDoc:** Every `public` class, interface, object, function, and property in `records` and `backend` declares explicit visibility, explicit return types, and complete KDoc (`BackendArchitectureTest`, `VisibilityAndKDocRulesTest`).
- **SAM Convention:** Single-abstract-method interfaces (`SkillExecutor`, `PortalSearchProvider`, `PortalDetailProvider`) are `public fun interface` with `public operator fun invoke(...)` (`SingleAbstractMethodArchitectureTest`).
- **Interface-First Naming (`records/AGENTS.md` Rule 4):** All new `public` APIs in `records:parser` use role-based names (`toRemoteMap()`, `toProto()`, `fromProto()`), never vendor/tool names (`toFirestoreMap`).
- **Package & Directory Alignment:** Packages under `backend/skills/...` start with `dev.fnc314.aijobtracker.backend.skills.*` matching directory paths (`PackageAndDirectoryArchitectureTest`).
- **Nested Sub-Objects Over Flat Prefix Sprawl:** Any 2 or more properties sharing a domain prefix (`thingA`, `thingB`) MUST be folded into a nested Protobuf sub-message / `@Serializable` sub-object (`thing.{a, b}`), matching `application.proto` (`compensation`, `locationDetail`, `fitEvaluation`, `counters`).
- **Type-Safe `SkillId` Over Raw Strings:** Skill identifiers are modeled as a `sealed interface SkillId` with nested domain enums (`SkillId.Search`, `SkillId.Workflow`) — never passed around as unvalidated `String` configuration keys.

---

## 3. Proposed Changes & Implementation Steps

### Step 1: Extend `@records` Protobuf & JSON Contracts

#### [MODIFY] [`records/proto/src/main/proto/tracker/enums.proto`](../../../records/proto/src/main/proto/tracker/enums.proto)

- Add `FREEHIRE = 19;` to `ApplicationChannel`.
- Add `PortalHealthStatus` enum:

  ```protobuf
  enum PortalHealthStatus {
    PORTAL_HEALTH_STATUS_UNSPECIFIED = 0;
    HEALTHY = 1;
    DEGRADED = 2;
    BROKEN = 3;
    INCONCLUSIVE = 4;
  }
  ```

- Add `ScrapeSessionStatus` enum (`SCRAPE_SESSION_STATUS_UNSPECIFIED = 0`, `SCRAPE_RUNNING = 1`, `SCRAPE_COMPLETED = 2`, `SCRAPE_PARTIAL_FAILURE = 3`, `SCRAPE_FAILED = 4`).

#### [MODIFY] [`records/proto/src/main/proto/tracker/scraped_posting.proto`](../../../records/proto/src/main/proto/tracker/scraped_posting.proto)

- Preserve existing field tags `1..25` for wire compatibility and fold all new extensions (tags `26+`) into structured nested sub-messages (reusing `RoleLocation` and matching `application.proto` sub-message style):
  - `repeated string sessionIds = 26;`
  - `PostingLinks links = 27;` (`canonicalApply`, `recruiterSearch`, `peerSearch`)
  - `MassPostingCluster massPosting = 28;` (`groupId`, `repeated string locations`)
  - `PostingEvaluation evaluation = 29;` (`quickFitBand`, `verdict`)
  - `PostingLocationSummary locationDetails = 30;` (`tier`, `RoleLocation workMode`)
  - `PostingCompensation compensation = 31;` (`rawText`)

#### [NEW] `records/proto/src/main/proto/tracker/scrape_session.proto`

- Define `ScrapeSession` message for historical `/scrape` caching in Firestore (`scrape-sessions/{sessionId}`), folding all shared-prefix fields (`query.*`, `portals.*`, `counts.*`) into nested sub-messages:

  ```protobuf
  message ScrapeQuery {
    repeated string terms = 1;
    string location = 2;
  }

  message ScrapePortals {
    repeated string requested = 1;
    repeated string succeeded = 2;
    map<string, string> failed = 3;
  }

  message ScrapeSessionCounts {
    int32 discovered = 1;
    int32 newPostings = 2;
    int32 duplicates = 3;
    int32 massPostingGroups = 4;
  }

  message ScrapeSession {
    string sessionId = 1;                  // UUIDv7
    EventActor triggeredBy = 2;
    ScrapeSessionStatus status = 3;
    ScrapeQuery query = 4;                 // query.terms, query.location
    ScrapePortals portals = 5;             // portals.requested, portals.succeeded, portals.failed
    ScrapeSessionCounts counts = 6;        // counts.discovered, counts.newPostings, counts.duplicates, counts.massPostingGroups
    repeated string postingUuids = 7;
    google.protobuf.Timestamp createdAt = 8;
    google.protobuf.Timestamp completedAt = 9;
  }
  ```

#### [NEW] `records/proto/src/main/proto/tracker/skill_tool.proto`

- Define standard CLI/API envelope contracts with nested sub-objects where prefixes repeat:
  - `SkillToolError` (`error`, `code`, `portal`, `retryable`)
  - `PaginationMeta` (`page`, `count`, `total`)
  - `PortalSearchMeta` (`query`, `location`, `portal`, `targetsSearched`, `PaginationMeta pagination`)
  - `PortalSearchResponse` (`PortalSearchMeta meta`, `repeated ScrapedPosting results`)
  - `PortalDetailResponse` (`ScrapedPosting posting`, `PostingEmploymentMetadata employment`)
  - `PortalHealthReport` (`portal`, `channel`, `PortalHealthStatus status`, `reason`, `probeQuery`, `sampleCount`)
  - `SkillDescriptor` (`id`, `domain`, `description`, `endpoints`, `modes`)

#### [MODIFY] [`records/parser/src/main/kotlin/dev/fnc314/aijobtracker/records/parser/ProtoWireContracts.kt`](../../../records/parser/src/main/kotlin/dev/fnc314/aijobtracker/records/parser/ProtoWireContracts.kt)

- Add `wireKey` properties for `PortalHealthStatus`, `ScrapeSessionStatus`, and `ScrapedPostingStatus`.
- Add `ApplicationChannel.fromPortalSlug(slug: String): ApplicationChannel` mapping CLI slugs (`ashby-search`/`ashby` → `ASHBY`, `hn-hiring-search` → `HACKER_NEWS`, `freehire-search` → `FREEHIRE`, etc.).

#### [NEW] `records/parser/src/main/kotlin/dev/fnc314/aijobtracker/records/parser/SkillId.kt`

- Define a type-safe, exhaustive `sealed interface SkillId` hierarchy with nested enums per domain (serializing cleanly to canonical `slug` strings on JSON wire via `SkillIdSerializer`):

  ```kotlin
  @Serializable(with = SkillIdSerializer::class)
  public sealed interface SkillId {
    public val slug: String
    public val domain: String
    public val gradleModuleName: String

    public enum class Search(
      public override val slug: String,
      public val channel: ApplicationChannel,
      public override val gradleModuleName: String = slug.removeSuffix("-search"),
    ) : SkillId {
      ASHBY("ashby-search", ApplicationChannel.ASHBY),
      FREEHIRE("freehire-search", ApplicationChannel.FREEHIRE),
      GREENHOUSE("greenhouse-search", ApplicationChannel.GREENHOUSE),
      HN_HIRING("hn-hiring-search", ApplicationChannel.HACKER_NEWS),
      ICIMS("icims-search", ApplicationChannel.ICIMS),
      LEVER("lever-search", ApplicationChannel.LEVER),
      LINKEDIN("linkedin-search", ApplicationChannel.LINKEDIN),
      REMOTEOK("remoteok-search", ApplicationChannel.REMOTEOK),
      SMARTRECRUITERS("smartrecruiters-search", ApplicationChannel.SMARTRECRUITERS),
      TALEO("taleo-search", ApplicationChannel.TALEO),
      WORKABLE("workable-search", ApplicationChannel.WORKABLE),
      WORKDAY("workday-search", ApplicationChannel.WORKDAY);

      public override val domain: String get() = "search"
    }

    public enum class Workflow(
      public override val slug: String,
      public override val gradleModuleName: String = slug,
    ) : SkillId {
      JOB_SCRAPER("job-scraper"),
      UPSKILL("upskill"),
      APPLICATION_ASSISTANT("job-application-assistant"),
      INTERVIEW_PREP("interview-prep");

      public override val domain: String get() = "workflow"
    }

    public companion object {
      public val entries: List<SkillId> = Search.entries + Workflow.entries
      public fun fromSlugOrNull(raw: String): SkillId? =
        entries.firstOrNull { it.slug.equals(raw, ignoreCase = true) || it.gradleModuleName.equals(raw, ignoreCase = true) }
    }
  }
  ```

#### [NEW] `records/parser/src/main/kotlin/dev/fnc314/aijobtracker/records/parser/SkillToolModels.kt`

- Author definitive `@Serializable` JSON models matching the nested `.proto` contracts (zero flat prefix sprawl, and strongly typed with `SkillId`):
  - `ScrapeSessionRecord`: `{ sessionId, triggeredBy, status, query: ScrapeQueryRecord(terms, location), portals: ScrapePortalsRecord(requested, succeeded, failed), counts: ScrapeSessionCountsRecord(discovered, newPostings, duplicates, massPostingGroups), postingUuids, createdAt, completedAt }`
  - `ScrapedPostingRecord`: `{ id, uuid, dedupKey, source: PostingSourceRecord(portal, channel, board, externalPath), company: PostingCompanyRecord(name, slug), role: PostingRoleRecord(title, slug), location: PostingLocationRecord(raw, tier, workMode), links: PostingLinksRecord(source, normalized, canonicalApply, recruiterSearch, peerSearch), dates: PostingDatesRecord(posted, deadline), description, keyRequirements, skills, compensation: PostingCompensationRecord?(rawText), massPosting: MassPostingClusterRecord?(groupId, locations), evaluation: PostingEvaluationRecord?(quickFitBand, fitRating, verdict) }`
  - `PortalSearchMeta` (`skillId: SkillId.Search`, `query`, `location`, `targetsSearched`, `pagination: PaginationMeta(page, count, total)`), `PortalSearchResponse`, `PortalDetailResponse` (`posting`, `employment: PostingEmploymentMetadata(type, seniority, department)`), `PortalHealthReport` (`skillId: SkillId.Search`, `status`, `reason`, `probeQuery`, `sampleCount`), `SkillToolError` (`error`, `code`, `skillId: SkillId?`, `retryable`), `SkillDescriptorRecord` (`id: SkillId`, `description`, `endpoints`, `modes`).
- Export canonical `SkillToolJson: Json = Json { encodeDefaults = true; ignoreUnknownKeys = true }`.

#### [MODIFY] [`records/parser/src/main/kotlin/dev/fnc314/aijobtracker/records/parser/ScrapedPostingRecordBuilder.kt`](../../../records/parser/src/main/kotlin/dev/fnc314/aijobtracker/records/parser/ScrapedPostingRecordBuilder.kt)

- Add `toProto(record: ScrapedPostingRecord): ScrapedPosting`, `fromProto(proto: ScrapedPosting): ScrapedPostingRecord`, and role-named `toRemoteMap(posting: ScrapedPosting): Map<String, Any?>` (plus `ScrapeSessionRecordBuilder` for `ScrapeSession` ↔ `ScrapeSessionRecord` ↔ `toRemoteMap()`).

---

### Step 2: Create `projects-skill-tool` Gradle Convention Plugin

#### [MODIFY] [`gradle/tools.versions.toml`](../../../gradle/tools.versions.toml)

- Register the convention plugin under `[plugins]`:

  ```toml
  projects-skill-tool = { id = "dev.fnc314.aijobtracker.gradletools.projects.skill-tool" }
  ```

#### [NEW] `gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/functional/SkillToolConventionPlugin.kt`

- Implement `SkillToolConventionPlugin : Plugin<Project>, BaseConventionPlugin`:
  1. Applies `KotlinJvmConventionPlugin` (Kotlin 2.4.21, JVM 21, `explicitApi()`, Testing, Detekt, Dokka leaf), `kotlinSerialization`, and `application`.
  2. Sets unique library archive name derived from Gradle path (e.g., `:skills:search:ashby` → `skills-search-ashby`) via `base.archivesName.set(...)` so `installDist` `lib/` never collides across nested modules.
  3. Adds common skill dependencies from catalogs: `local.records.proto`, `local.records.parser`, `libs.clikt`, `libs.kotlinx.coroutines.core`, `libs.kotlinx.serialization.json`.
  4. Registers `SkillToolExtension` with type-safe `id: Property<SkillToolId>` (mirroring `SkillId.Search` / `SkillId.Workflow` as a `sealed interface SkillToolId` inside `plugins-projects`, avoiding any circular included-build dependency on `records:parser`, and defaulting from the Gradle project path if omitted).
  5. Registers cacheable `skillJar` (`Jar`) task outputting `layout.buildDirectory.file("libs/${id.slug}-skill.jar")`:
     - `manifest.attributes["Main-Class"] = application.mainClass`
     - Packages `sourceSets.main.output` + `configurations.runtimeClasspath` entries (`DuplicatesStrategy.EXCLUDE`, stripping `META-INF/*.SF`, `META-INF/*.DSA`, `META-INF/*.RSA` and using `ServiceFile` / append for `META-INF/services/*` so Ktor/Protobuf service loaders work inside the fat JAR).
     - Kept outside `runtimeElements` so library consumers (`backend:job-post-scraping`, `backend:service`) only pull thin library JARs, never fat uber-JARs.

#### [MODIFY] [`gradle/tools/plugins-projects/build.gradle.kts`](../../../gradle/tools/plugins-projects/build.gradle.kts) & ABI Dump

- Register `"skill-tool"` plugin in `gradlePlugin { plugins { ... } }` with ID `tools.plugins.projects.skill.tool`.
- Update `gradle/tools/plugins-projects/api/` reference dump cleanly.

---

### Step 3: Build Shared Offloading Runtime (`backend/skills/runtime` & `backend/skills/search/core`)

#### [MODIFY] [`gradle/local.versions.toml`](../../../gradle/local.versions.toml) & [`backend/settings.gradle.kts`](../../../backend/settings.gradle.kts)

- Register `:skills:runtime` (`backend-skills-runtime`) and `:skills:search:core` (`backend-skills-search-core`).

#### [NEW] `backend/skills/runtime`

- `SkillExecutionMode.kt`: Enum `LOCAL`, `AUTO`, `REMOTE` (`fromArg(raw: String): SkillExecutionMode`, defaulting to `AUTO`).
- `SkillExecutor.kt`: `public fun interface SkillExecutor<in Req, out Res> { public suspend operator fun invoke(request: Req): Res }`.
- `SkillHttpClientFactory.kt`: Ktor CIO `HttpClient` factory with browser `User-Agent`, 15s request timeout, and bounded exponential backoff on HTTP 429/5xx.
- `SkillOutputFormat.kt` & `SkillOutputRenderer.kt`: Canonical `json` (`SkillToolJson`), `table` (aligned ASCII/Mordant), `plain`, and standardized `SkillToolError` JSON writer to `stderr` + exit code `1`.
- `SkillCommand.kt`: Reusable Clikt base command providing `--format json|table|plain`, `--mode auto|local|remote`, `--remote-url`, `--api-key`, and `--pretty`, plus a `runWithMode(...)` helper that handles `AUTO` (probe/call remote `@backend`, fall back to local `SkillExecutor` only on transport/unconfigured failures, never on HTTP 4xx validation errors), `LOCAL`, and `REMOTE`.

#### [NEW] `backend/skills/search/core`

- `PortalSearchQuery.kt`: Unified typed query DTO (`query`, `location`, `targets`, `limit`, `page`, `jobAgeDays`, `workMode`, `seniority`, `category`, `skills`, `regions`, `countries`, `cities`, `extraFacets`).
- `PortalSearchProvider.kt` (`public fun interface`, `suspend operator fun invoke(query: PortalSearchQuery): PortalSearchResponse`).
- `PortalDetailProvider.kt` (`public fun interface`, `suspend operator fun invoke(target: String, id: String?): PortalDetailResponse`).
- `PortalSkillDescriptor.kt`: Immutable registry metadata per portal (`id: SkillId.Search`, `defaultTargets`, `sentinelQuery`, `retryWord`, `supportsDetail`, `searchProvider`, `detailProvider`), deriving `slug` and `channel` directly from `id` without duplicating strings.
- `HtmlTextUtils.kt`: Shared HTML entity decoder (`&amp;`, `&#39;`, numeric/hex entities, HTML tag stripping), URL normalizer, and round-robin `interleaveResults()`.
- `PortalHealthEvaluator.kt`: Deterministic Step 4.75 health probe runner (degraded field scan + 1 sentinel probe + 1 common-word retry; HTTP 429/block → `INCONCLUSIVE`).
- `PortalSearchCliApp.kt`: Shared Clikt command tree (`search`, `detail`, `health`) so any `-search` module's `Main.kt` is ~12 lines.

---

### Step 4: Universal On-the-Fly JAR Launcher & `mise` Task

#### [NEW] `.agents/skills/_bin/run-skill.zsh`

- Universal Zsh launcher for any Kotlin skill tool (`<skill-id> [args...]`):
  - Resolves mode from `--mode <local|auto|remote>` (if passed) or `SKILL_EXEC_MODE` env var, **defaulting to `auto`**.
  - **Mode enumeration & exact behavior:**
    1. **`auto` (default):** If `JOB_TRACKER_BACKEND_URL` is non-empty, executes against `@backend` HTTP endpoint (or checks `/health` with short 2s connect timeout); if unreachable or unset, transparently falls back to **`local`** on-the-fly `.jar` execution.
    2. **`local`:** Always executes locally via on-the-fly `.jar` (`backend/skills/<path>/build/libs/<skill-id>-skill.jar`). Checks source mtime (`src/`, `build.gradle.kts`, `backend/skills/runtime`, `backend/skills/search/core`, `records/`); if missing, stale, or `--rebuild`/`SKILL_FORCE_REBUILD=1` is set, acquires a `mkdir` lock in `build/.skill-jar-locks/<skill-id>.lock` and invokes `"$REPO_ROOT/gradlew" -q <gradle-project>:skillJar`, then runs `exec java -jar "$JAR" "$@"`.
    3. **`remote`:** Always delegates via HTTP to `JOB_TRACKER_BACKEND_URL` with `X-Api-Key: $JOB_TRACKER_API_KEY`; fails fast with `SkillToolError` JSON on `stderr` and exit code `1` if `JOB_TRACKER_BACKEND_URL` is unset or unreachable.

#### [NEW] `.config/mise/tasks/skill/run.zsh` & `.config/mise/tasks/skill/build-all.zsh`

- `mise run skill:run <skill-id> [args...]` wrapper around `.agents/skills/_bin/run-skill.zsh`.
- `mise run skill:build-all` running `./gradlew :backend:assembleAllSkillJars`.

---

### Step 5: Reusable Blueprint for Non-Search Offloadable `.agents/skills`

Any future deterministic or `@backend`-AI-backed skill (e.g., `job-scraper`, `upskill`, `job-application-assistant`) follows the exact same 3-step template:

1. Create `backend/skills/<domain>/<skill>` applying `alias(tools.plugins.projects.skill.tool)` (~5-line `build.gradle.kts`).
2. Implement `SkillExecutor<Req, Res>` using `@records` models (`records:parser`) for deterministic work and `backend:ai:client` when AI synthesis is needed.
3. Register the skill in `backend:service` under `/skills/...` and point `.agents/skills/<skill>/SKILL.md` to `.agents/skills/_bin/run-skill.zsh <skill-id>`.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

- `./gradlew :records:test` — Protobuf compilation, `SkillId.fromSlugOrNull` & `SkillIdSerializer` round-trips, exhaustive `SkillId` coverage, `ApplicationChannel.fromPortalSlug`, `SkillToolJson` serialization round-trips, `ScrapedPostingRecordBuilder` & `ScrapeSessionRecordBuilder` unit tests.
- `./gradlew :backend:skills:runtime:test :backend:skills:search:core:test` — `SkillHttpClientFactory` 429 retry/backoff, `HtmlTextUtils` entity decoding, `interleaveResults()`, `PortalHealthEvaluator` (`HEALTHY`, `DEGRADED`, `BROKEN`, `INCONCLUSIVE`), and `SkillCommand` `[local, auto, remote]` routing.
- `mise run dev:detekt` — Zero Detekt violations across `records`, `gradle/tools/plugins-projects`, and `backend/skills/*`.
- `mise run dev:konsist` — All `explicitApi()`, KDoc, SAM `fun interface`, and package/directory alignment checks pass.
- `mise run dev:guards` — Supply-chain and interface-naming baseline checks pass with zero new violations.

### Manual Verification

- Confirm `gradle/libs.versions.toml` contains zero local plugins/modules and `projects-skill-tool` resolves from `gradle/tools.versions.toml`.
- Verify `run-skill.zsh` cold build → warm cache skip (< 0.5s) across `local`, `auto` (offline fallback + online remote), and `remote` (fail-fast when unset).

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-02/011500_records-skill-contracts-and-on-the-fly-jar-framework.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
