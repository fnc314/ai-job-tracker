# Implementation Plan: Dynamic Scoring Weights & Multi-Factor Location Scoring

**Status:** Completed  
**Date:** 2026-12-01  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (High)  
**Session:** 98532f1e-0602-49a5-94d5-fa615d90cc37  
**Schema Authority:** [`tracker.schema.json`](../../../tracker.schema.json)  
**Supersedes:** `.junie/plans/dynamic-scoring-weights.md` (Junie `session-261201-085245-35o2`)  

---

## 1. Executive Summary & Goals

Consolidate and supersede Junie's initial `dynamic-scoring-weights.md` plan with all scoring, location rubric, destination-tier persistence, and CLI fallback decisions established during review:

1. **Firestore-Backed Dynamic Scoring Weights & Explicit Location Breakdowns (`meta/scoring-weights`):** Persist all nine core `ScoringWeights` parameters (`technical`, `experience`, `behavioral`, `career`, `roleLevelMultiplier`, `sectorMultiplier`, `locationMultiplier`, `maxLocationPenalty`, `locationOverride`) **plus** the complete `LocationScoringConfig` — including explicit, user-editable destination tier lists (`tier1Destinations`, `tier2Destinations`, `tier3Destinations`, `progressiveIslands`, `moderateConservativeStates`, `strongConservativeStates`, `customCityAdjustments`) — in Firestore through a backend-owned authenticated API, expose dynamic controls and destination chip editors in `frontend/features/settings`, and load saved values uniformly across deterministic ranking (`POST /jobs/rank`), application evaluation (`ApplyPipelineCoordinator`), AI ranking (`POST /ai/rank`, `POST /ai/client/rank`), and the CLI (`cli tracker rank`).
2. **Multi-Factor Location Scoring (`LocationScorer` replacing `detectLocationBonus`):** Replace the naive city-substring `detectLocationBonus` heuristic with a structured, data-driven `LocationScorer` driven by the persisted `LocationScoringConfig`:
   - **Work-Mode Modulation:** Distinguish `REMOTE_FULL`, `HYBRID`, `ONSITE_FULL_TIME`, and `UNSPECIFIED`.
   - **Pittsburgh Baseline Anchor (Population + Land Area + Cost of Living):** Penalize *full-time in-office* roles in cities that are smaller than or equal to Pittsburgh in **both** population (`303,255`) and land area (`55.4 sq mi`) and have a higher Cost of Living (`CoL index > 100.0`), while attenuating for hybrid roles and exempting fully remote roles.
   - **Progressive / LGBTQ+-Friendly Metro Tiers & Conservative State Gradient:** Rank Fully Remote / Pittsburgh highest (**Tier 1**), followed by major progressive/tech hubs (**Tier 2**: NYC, Chicago, Washington D.C., Atlanta, San Francisco, Los Angeles, Philadelphia, Denver, San Jose, San Diego, and surrounding Silicon Valley / Bay Area & Greater LA corridors), followed by secondary progressive / LGBTQ+-friendly hubs (**Tier 3**: Miami, Seattle, Portland, Boston, Minneapolis, Columbus, Cleveland, Cincinnati, etc.). Apply zero-to-negative adjustments to conservative / red states proportional to conservatism, with progressive/LGBTQ+-friendly city islands taking precedence over state-level penalties. *(Order within any tier carries no implicit preference.)*
   - **Manual Destination Assignment:** Because tier lists and progressive-island overrides live inside `meta/scoring-weights`, any destination can be manually added, removed, or moved between tiers via `@frontend/features/settings` without code changes.
   - **Bounded Impact & Anytime Override:** Cap negative location impact at **`≤15%` (`maxLocationPenalty` in `0..15`, default `15`)** — never a hard veto — and allow overriding location weighting to `0%` (`OVERRIDDEN`) at any time via Firestore settings, UI toggle, or CLI `--ignore-location`.
3. **CLI Auto-Load with Build-Time JAR Snapshot Fallback:** Make `cli tracker rank` auto-load live weights from Firestore (`meta/scoring-weights`), falling back to a `scoring-weights-snapshot.json` bundled inside the CLI JAR during Gradle build (`processResources`) if Firestore is unavailable at runtime, and only then falling back to hardcoded `ScoringWeights.DEFAULT`.

> **Explicitly Out of Scope:** `frontend/features/scrape` and in-app scrape execution/review UI remain out of scope for this plan and will consume this `meta/scoring-weights` contract in a dedicated follow-up plan.

---

## 2. Architecture & Design Principles

### 2.1 End-to-End Architecture

```mermaid
flowchart LR
    SettingsUI["frontend/features/settings\n(Weights, Location Tiers & Destination Chips, Override)"]
    SettingsAPI["backend/service\nGET/PUT /settings/scoring-weights\n(Authenticated)"]
    Firestore[("Firestore\nmeta/scoring-weights")]
    AnalysisRoutes["backend/service\nPOST /jobs/rank\nApplyPipelineCoordinator\nPOST /ai/rank & /ai/client/rank"]
    BuildSnapshot["Gradle Build Task\nsyncScoringWeightsSnapshot\n(scoring-weights-snapshot.json)"]
    CliLoader["frontend/apps/cli\nScoringWeightsLoader\n1. CLI flags\n2. Live Firestore\n3. JAR snapshot\n4. ScoringWeights.DEFAULT"]
    Scorer["backend/job-post-ranking\nRankScorer + LocationScorer"]

    SettingsUI <-->|"NetworkDataSource\n(Auth header)"| SettingsAPI
    SettingsAPI <-->|"ScoringConfigRepository"| Firestore
    Firestore -->|"Load once per request"| AnalysisRoutes
    AnalysisRoutes --> Scorer
    Firestore -.->|"Auto-load at runtime"| CliLoader
    Firestore -.->|"Optional pull at build time"| BuildSnapshot
    BuildSnapshot -->|"Packaged in JAR classpath"| CliLoader
    CliLoader --> Scorer
```

### 2.2 Persisted `meta/scoring-weights` Firestore Document Shape

```json
{
  "schemaVersion": 15,
  "updatedAt": "2026-12-01T14:20:00Z",
  "weights": {
    "technical": 0.30,
    "experience": 0.25,
    "behavioral": 0.15,
    "career": 0.30,
    "roleLevelMultiplier": 1.0,
    "sectorMultiplier": 1.0,
    "locationMultiplier": 1.0,
    "maxLocationPenalty": 15,
    "locationOverride": false,
    "locationConfig": {
      "tier1Bonus": 8,
      "tier2Bonus": 5,
      "tier3Bonus": 2,
      "smallHighColOnsitePenalty": -6,
      "hybridPenaltyFactor": 0.5,
      "moderateConservativePenalty": -5,
      "strongConservativePenalty": -12,
      "tier1Destinations": ["Remote", "Pittsburgh, PA"],
      "tier2Destinations": [
        "New York, NY", "Chicago, IL", "Washington, DC", "Atlanta, GA",
        "San Francisco, CA", "Los Angeles, CA", "Philadelphia, PA",
        "Denver, CO", "San Jose, CA", "San Diego, CA", "Silicon Valley",
        "Bay Area", "Sunnyvale, CA", "Mountain View, CA", "Santa Clara, CA",
        "Cupertino, CA", "Palo Alto, CA", "Menlo Park, CA", "Redwood City, CA",
        "San Mateo, CA", "Oakland, CA", "Berkeley, CA", "Pasadena, CA",
        "Santa Monica, CA", "Culver City, CA", "Burbank, CA", "Irvine, CA"
      ],
      "tier3Destinations": [
        "Miami, FL", "Seattle, WA", "Portland, OR", "Boston, MA",
        "Minneapolis, MN", "St. Paul, MN", "Columbus, OH", "Cleveland, OH",
        "Cincinnati, OH", "Baltimore, MD", "Madison, WI", "Ann Arbor, MI",
        "Sacramento, CA"
      ],
      "progressiveIslands": [
        "Atlanta, GA", "Miami, FL", "Columbus, OH", "Cleveland, OH", "Cincinnati, OH"
      ],
      "moderateConservativeStates": ["NC", "OH", "GA", "FL", "AZ", "IA"],
      "strongConservativeStates": [
        "TX", "SC", "TN", "IN", "MO", "UT", "ID", "AL", "OK",
        "AR", "LA", "MS", "KY", "WV", "WY", "ND", "SD", "NE", "KS", "MT"
      ],
      "customCityAdjustments": {}
    }
  }
}
```

### 2.3 Core Design Decisions

1. **Single Source of Truth (`meta/scoring-weights` & `@records` `schemaVersion`):**
   - Firestore holds one singleton configuration document at `meta/scoring-weights` (already covered by `match /meta/{metaId}` in `firestore.rules`, where `isCandidateUser()` allows read/create/update and denies delete).
   - `ScoringConfigRecord.schemaVersion` aligns directly with the repository's canonical `@records` schema authority (`SchemaVersion.CURRENT = 15` in `records/parser`, bumped from `tracker.schema.json` `schemaVersion: 14` → `15` when adding `ScoringConfigRecord` and `LocationScoringConfig`), rather than maintaining an isolated per-document version counter.
   - If field-level schema validation is later added to `isValidMeta` in `firestore.rules`, delegate that edit strictly to the `firestore-rules-author` subagent.
   - The backend owns Firestore reads/writes and input validation for the frontend via authenticated HTTP endpoints (`ApiKeyAuthPlugin` / Firebase ID-token verification); missing documents gracefully resolve to `ScoringWeights.DEFAULT`.
   - Each backend analysis call (`POST /jobs/rank`, `ApplyPipelineCoordinator`, `POST /ai/rank`, `POST /ai/client/rank`) loads the active `ScoringWeights` once per request (unless explicitly overridden in the request payload) and passes it through both deterministic `RankScorer` and `AiRankingRequest`.

2. **CLI 3-Tier Weight Resolution Chain (`cli tracker rank`):**
   - **Priority 1 — Explicit CLI Overrides:** `--weights <json>` and `--ignore-location` (`locationOverride = true`) layer directly on top of the resolved base weights.
   - **Priority 2 — Live Firestore Auto-Load (Default):** On startup, `ScoringWeightsLoader` attempts to read `meta/scoring-weights` via `RemoteDataSourceProvider` (unless `--offline` is passed).
   - **Priority 3 — Build-Time JAR Snapshot Fallback:** If Firestore is unreachable or unconfigured at runtime, `ScoringWeightsLoader` reads `classpath:/scoring-weights-snapshot.json` packaged into the CLI JAR by a Gradle `syncScoringWeightsSnapshot` task during `processResources`. (During Gradle build, if a local synced JSON or Firebase credentials are available, the task refreshes the snapshot; if unavailable offline, the build succeeds without failing by keeping/omitting the baseline snapshot cleanly.)
   - **Priority 4 — Code Default (`ScoringWeights.DEFAULT`):** Only if neither Firestore nor a JAR snapshot is available does the CLI fall back to `ScoringWeights.DEFAULT`. By invariant, `ScoringWeights.DEFAULT` (embedding `LocationScoringConfig.DEFAULT`) is **semantically and structurally identical** to the canonical Section 2.2 configuration (all 9 core weights, all 7 location scalar knobs, and all 6 default destination/state lists), guaranteeing zero drift between code fallback, initial Firestore seeding, and Settings "Reset to Defaults".
   - Log the resolved source (`cli-override`, `firestore`, `jar-snapshot`, or `default`) to `stderr` so `--json` stdout remains cleanly parseable.

3. **Multi-Factor Location Scoring Precedence (`LocationScorer`):**
   - **Work-Mode Detection (`WorkMode`):** Parse `REMOTE_FULL` (`"fully remote"`, `"remote-first"`, `"100% remote"`), `HYBRID` (`"hybrid"`, `"3 days"`, `"2-3 days"`, `"in office X days"`), `ONSITE_FULL_TIME` (`"onsite"`, `"on-site"`, `"in-office"`, `"in person"` when not hybrid/remote), or `UNSPECIFIED`.
   - **Pittsburgh Baseline Anchor:** `PITTSBURGH_POPULATION = 303_255`, `PITTSBURGH_LAND_AREA_SQ_MI = 55.4`, `PITTSBURGH_COL_INDEX = 100.0`.
   - **Evaluation Precedence:**
     1. **Override:** If `locationOverride == true` or `locationMultiplier == 0.0` → `0` (`OVERRIDDEN`).
     2. **Custom City Override:** Exact match in `customCityAdjustments` (`-15..+15`).
     3. **Tier 1 (`PASS`, `+tier1Bonus = +8`):** `WorkMode.REMOTE_FULL` or destination matches `tier1Destinations` (e.g., Remote, Pittsburgh in any work mode).
     4. **Tier 2 (`POSITIVE_MAJOR`, `+tier2Bonus = +5`, unordered):** Destination matches `tier2Destinations` (NYC, Chicago, Washington D.C., Atlanta, San Francisco, Los Angeles, Philadelphia, Denver, San Jose, San Diego, Silicon Valley / Bay Area & Greater LA corridors, plus any user-added Tier 2 destination).
     5. **Tier 3 (`POSITIVE_MODERATE`, `+tier3Bonus = +2`, unordered):** Destination matches `tier3Destinations` (Miami, Seattle, Portland, Boston, Minneapolis, Columbus, Cleveland, Cincinnati, etc., plus any user-added Tier 3 destination).
     6. **Standalone City / State Fallback (`FLAG` / `NEUTRAL`):**
        - Apply `smallHighColOnsitePenalty` (`-6` for `ONSITE_FULL_TIME`; `× hybridPenaltyFactor` for `HYBRID`; `0` for `REMOTE_FULL`) when `population <= 303_255 && landAreaSqMi <= 55.4 && colIndexVsPittsburgh > 100.0`.
        - Unless destination matches `progressiveIslands`, apply `moderateConservativePenalty` (`-5`) if state is in `moderateConservativeStates`, or `strongConservativePenalty` (`-12`) if state is in `strongConservativeStates`.
     7. **Scale & Hard Cap:** Multiply by `locationMultiplier` and clamp any negative total to `-maxLocationPenalty` (`0..15`, max `15%` — never a hard veto).

---

## 3. Proposed Changes & Implementation Steps

### Step 1: Shared Protobuf, Schema & KMP Contracts (`records/proto`, `records/parser`, `tracker.schema.json` & `frontend/core/data`)

- #### [MODIFY] `records/proto/src/main/proto/tracker/fit_evaluation.proto`, `SchemaVersion.kt` & `tracker.schema.json`

  - Add `LocationScoringConfig` message with scalar weights (`tier1Bonus`, `tier2Bonus`, `tier3Bonus`, `smallHighColOnsitePenalty`, `hybridPenaltyFactor`, `moderateConservativePenalty`, `strongConservativePenalty`), `repeated string` destination/state breakdowns (`tier1Destinations`, `tier2Destinations`, `tier3Destinations`, `progressiveIslands`, `moderateConservativeStates`, `strongConservativeStates`), and `map<string, int32> customCityAdjustments`.
  - Add additive fields to `ScoringWeights`: `int32 maxLocationPenalty = 8; bool locationOverride = 9; LocationScoringConfig locationConfig = 10;`.
  - Add `ScoringConfigRecord` message (`ScoringWeights weights = 1; int32 schemaVersion = 2; google.protobuf.Timestamp updatedAt = 3;`) representing `meta/scoring-weights`.
  - Define canonical `SchemaVersion.CURRENT = 15` in `records/parser` and bump `tracker.schema.json` `"schemaVersion": 14` → `15`, adding `ScoringConfigRecord` and `LocationScoringConfig` definitions so `meta/scoring-weights` writes and validates against `SchemaVersion.CURRENT`.

- #### [MODIFY] `frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/model/TrackerFit.kt`

  - Add `@Serializable` / `@Immutable` `LocationScoringConfig` (including all 6 destination/state lists and `customCityAdjustments`) and embed `locationConfig: LocationScoringConfig = LocationScoringConfig()` inside `ScoringWeights` (keeping `maxLocationPenalty` and `locationOverride` in sync, with full KDoc on every public declaration per `AGENTS.md`).

---

### Step 2: Multi-Factor Location Scorer (`backend/job-post-ranking`)

- #### [NEW] `backend/job-post-ranking/src/main/kotlin/dev/fnc314/aijobtracker/backend/ranking/LocationScoring.kt`

  - Define `WorkMode`, `LocationTier`, `CityMetadata`, `LocationScoringConfig`, `LocationEvaluationResult`, and `LocationScorer`.
  - Provide default destination lists matching Tier 1/2/3, `progressiveIslands`, `moderateConservativeStates`, `strongConservativeStates`, and Pittsburgh-anchored `CityMetadata` lookup (`population`, `landAreaSqMi`, `colIndexVsPittsburgh`).
  - Implement `LocationScorer.detectWorkMode(location, description)` and `LocationScorer.evaluate(location, role, description, config, multiplier)` following the exact 7-step precedence order above.

- #### [MODIFY] `backend/job-post-ranking/src/main/kotlin/dev/fnc314/aijobtracker/backend/ranking/ScoringWeights.kt`

  - Integrate `locationConfig: LocationScoringConfig = LocationScoringConfig()` alongside the 9 parameters (`technical`, `experience`, `behavioral`, `career`, `roleLevelMultiplier`, `sectorMultiplier`, `locationMultiplier`, `maxLocationPenalty`, `locationOverride`).
  - Validate dimension weights (`sum in 0.99..1.01`, non-negative), multipliers (`>= 0`), `maxLocationPenalty in 0..15`, `hybridPenaltyFactor in 0.0..1.0`, and `customCityAdjustments` bounds (`-15..15`).

- #### [MODIFY] `backend/job-post-ranking/src/main/kotlin/dev/fnc314/aijobtracker/backend/ranking/RankScorer.kt`

  - Delegate Step 5 of `evaluate(text, weights)` to `LocationScorer.evaluate(jobInfo.location, jobInfo.role, text, weights.locationConfig.copy(maxLocationPenalty = weights.maxLocationPenalty, locationOverride = weights.locationOverride), weights.locationMultiplier)`.
  - Keep `detectLocationBonus(location: String, role: String)` as a thin backwards-compatible facade delegating to `LocationScorer.evaluate(...)`.
  - Append positive tier alignment notes to `strengths` and negative location miss notes (with override hint) to `gaps`.

- #### [NEW] `LocationScorerTest.kt` & [MODIFY] `RankScorerTest.kt`, `ScoringWeightsTest.kt`

  - Verify Tier 1 > Tier 2 > Tier 3 ordering, intra-tier parity across cities listed in the same tier, custom destination additions/removals via `LocationScoringConfig`, small+high-CoL full-time onsite penalty vs hybrid/remote, conservative state gradient vs progressive city islands (`Atlanta`, `Miami`, `Columbus`, `Cleveland`, `Cincinnati`), `-15` hard cap, and `locationOverride` returning `0` / `"OVERRIDDEN"`.
  - Add `testDefaultMatchesCanonicalConfig` in `ScoringWeightsTest.kt` verifying `ScoringWeights.DEFAULT` (including `LocationScoringConfig.DEFAULT`) matches the canonical Section 2.2 values and destination/state lists and round-trips cleanly to JSON.

---

### Step 3: Backend Settings API & Analysis Pipeline Integration (`backend/service` & `backend/ai/client`)

- #### [NEW] `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/ScoringConfigRepository.kt`

  - Read/write Firestore `meta/scoring-weights` cleanly (serializing/deserializing `ScoringWeights` + nested `locationConfig` destination lists), validating on writes and falling back to `ScoringWeights.DEFAULT` when absent.

- #### [NEW] `backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/routes/SettingsRoutes.kt` & [MODIFY] `Main.kt`

  - Expose authenticated `GET /settings/scoring-weights` and `PUT /settings/scoring-weights` routes protected by `ApiKeyAuthPlugin` (and Firebase auth where configured).

- #### [MODIFY] `RankingRoutes.kt`, `ApplyPipelineCoordinator.kt`, `AiClientModels.kt`, `AiRankingService.kt`

  - Load active `ScoringWeights` once per request in `POST /jobs/rank`, `ApplyPipelineCoordinator`, `POST /ai/rank`, and `POST /ai/client/rank` (respecting explicit per-request overrides if supplied).
  - Pass resolved weights into `RankScorer.evaluate(...)` and include active weights/location policy context inside `AiRankingRequest`.

---

### Step 4: CLI Auto-Load & Build-Time JAR Snapshot Fallback (`frontend/apps/cli`)

- #### [MODIFY] `frontend/apps/cli/build.gradle.kts`

  - Register a Gradle task `syncScoringWeightsSnapshot` wired into `processResources`:
    - Checks for a local snapshot or Firestore credentials at build time; if available, exports `meta/scoring-weights` to `build/generated/resources/scoring-weights/scoring-weights-snapshot.json` and packages it onto the JAR classpath.
    - If unavailable during offline/CI builds, skips gracefully with a log message without failing the build.

- #### [NEW] `ScoringWeightsLoader.kt` & [MODIFY] `RankCommand.kt`

  - Implement the 4-step resolution chain (`CLI flags` > `live Firestore meta/scoring-weights` > `classpath:/scoring-weights-snapshot.json` > `ScoringWeights.DEFAULT`).
  - Add `--offline` flag alongside existing `--weights` and `--ignore-location`; emit resolved weights provenance to `stderr` so `--json` output stays pure JSON.

- #### [MODIFY] `.config/mise/tasks/search/rank.zsh`

  - Document `--weights <json>`, `--ignore-location`, and `--offline` in `#USAGE` headers.

---

### Step 5: Frontend Settings UI (`frontend/features/settings`)

- #### [NEW] Domain & Data Layer (`frontend/features/settings/{domain,data}`)

  - `ScoringWeightsRepository` interface + `ScoringWeightsRepositoryImpl` calling backend `GET/PUT /settings/scoring-weights` via `NetworkDataSource` with auth token/API key header and reactive `StateFlow` state.
  - `ObserveScoringWeightsUseCase`, `UpdateScoringWeightsUseCase`, `ResetScoringWeightsUseCase` (using `fun interface` with `operator fun invoke` per repo standard).

- #### [MODIFY] Presentation & Compose UI (`frontend/features/settings/ui`)

  - Extend `SettingsUiState`, `SettingsUiModel`, `SettingsUiIntent`, `SettingsViewModel`, `SettingsScreen.kt`, and `strings.xml` (2-space indent, KDoc on all public declarations, `modifier: Modifier = Modifier`, `MaterialTheme.spacing.*` / `MaterialTheme.typography.*` / `MaterialTheme.colorScheme.*` tokens—zero hardcoded `dp` literals):
    - **Dimension Weights:** 4 sliders (`Technical`, `Experience`, `Behavioral`, `Career`) with live sum check (`= 100%`) and "Auto-balance" helper.
    - **Bonus Multipliers:** `Role Level`, `Sector`, `Location`.
    - **Location Policy & Override:** **Ignore Location (0% Override)** switch, **Max Location Penalty (0–15%)** slider, Tier 1/2/3 bonus sliders, small/high-CoL onsite & conservative-state penalty controls.
    - **Location Tiers & Destinations Chip Editor:** Expandable sections for `Tier 1`, `Tier 2`, `Tier 3`, `Progressive Islands`, `Moderate Conservative States`, `Strong Conservative States`, and `Custom City Adjustments` with `AddDestinationToTier`, `RemoveDestinationFromTier`, `MoveDestinationTier`, `SaveScoringWeights`, and `ResetScoringWeights` intents persisting directly to Firestore `meta/scoring-weights`.

---

### Step 6: Rubric Documentation Alignment

- #### [MODIFY] `.agents/skills/job-application-assistant/04-job-evaluation.md`, `.agents/commands/rank.md`, `.agents/skills/job-scraper/search-queries.md`

  - Synchronize documented location tiers (Tier 1 Remote/Pittsburgh, Tier 2 Philly/Denver/San Jose/San Diego/Silicon Valley/LA/NYC/Chicago/DC/Atlanta/SF, Tier 3 Boston/Minneapolis/Columbus/Cleveland/Cincinnati/Miami/Seattle/Portland, Tier 4 conservative red-state gradient), custom destination tier management via `meta/scoring-weights`, work-mode modulation, small/high-CoL onsite rule anchored to Pittsburgh, `≤15%` cap, anytime override, and CLI auto-load + JAR fallback order.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

```bash
./gradlew :records:proto:build \
  :backend:job-post-ranking:test \
  :backend:service:test \
  :frontend:core:data:compileKotlinJvm \
  :frontend:features:settings:data:jvmTest \
  :frontend:features:settings:ui:compileKotlinJvm \
  :frontend:apps:cli:installDist
mise run dev:konsist
```

Plus `ktlint` checks on all modified/created Kotlin files.

### Functional Checklist

- [x] **Location tiers & parity:** Tier 1 (Fully Remote / Pittsburgh) > Tier 2 (Philly, Denver, San Jose, San Diego, Silicon Valley, LA, NYC, Chicago, DC, Atlanta, SF) > Tier 3 (Boston, Minneapolis, Columbus, Cleveland, Cincinnati, Miami, Seattle, Portland) > Tier 4 (conservative red states), with zero intra-tier preference distortion.
- [x] **Manual tier customization:** Adding/removing/moving a destination (e.g., adding `"Austin, TX"` to `progressiveIslands` or `tier2Destinations`) in `@frontend/features/settings` persists to `meta/scoring-weights` and immediately changes scores in `POST /jobs/rank` and `cli tracker rank`.
- [x] **Work-mode & Pittsburgh size/CoL anchor:** Full-time in-office in standalone cities with `population <= 303,255` AND `landAreaSqMi <= 55.4` AND `CoL > 100.0` incurs the penalty; hybrid attenuates it; fully remote exempts it.
- [x] **Progressive city islands & cap:** Atlanta, Miami, Columbus, Cleveland, and Cincinnati do not receive state conservative penalties; combined negative location impact never exceeds `-15` (`maxLocationPenalty`), and `locationOverride = true` / `--ignore-location` zeroes location impact (`OVERRIDDEN`).
- [x] **CLI 3-tier fallback & default parity:** `cli tracker rank` auto-loads live Firestore weights when online, falls back to the JAR-bundled `scoring-weights-snapshot.json` when Firestore is unavailable at runtime, uses `ScoringWeights.DEFAULT` aligned 1:1 with the canonical config (`testDefaultMatchesCanonicalConfig`), and honors `--weights` / `--ignore-location` overrides.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-01/091600_dynamic-scoring-weights.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
- [x] Publish release `5.1.0` via `mise run release 5.1.0` (updates `CHANGELOG.md`, bumps `gradle/local.versions.toml` and `gradle.properties` from `5.0.0` to `5.1.0`, creates annotated tag `version/5.1.0`, and pushes branch + tag to `origin`)
