# Implementation Plan: Company Application Limits & Eligibility Tracking

**Status:** Completed  
**Date:** 2026-12-09  
**Target:** `records`, `backend`, `frontend/core`, and `tracker` (cross-subsystem)  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (Low)  
**Session:** d679f75e-b2ca-43f2-864b-3bc2c5aac037  
**Schema Authority:** [`tracker.schema.json`](../../../tracker.schema.json)  

---

## 1. Executive Summary & Goals

Employers enforce diverse, inconsistent application limits (e.g., Salesforce's "max 3 applications in 12 months", Google's "max 3 in 30 days", Amazon/Meta's "6–12 month cooldown after rejection", or "max 1–2 active applications at a time"). Today, these limits are only noticed ad-hoc in job postings and aren't tracked in Firestore's `companies` collection.

This plan enhances the `companies` database with:

1. **A flexible, composable `applicationPolicy` encoding** on `companies/{companyId}` that handles rolling windows, post-rejection cooldowns, concurrent active caps, calendar-period limits, and free-form/advisory policies without losing nuance.
2. **Strict `SUBMITTED`-Only Counting + Automated Email Cross-Check:** Only count applications that actually reached `SUBMITTED` (or post-submission funnel states with a submission record/timestamp), and automatically cross-check each counted submission against `submissionConfirmation` / `emails` in Firestore within a ±72-hour timestamp window.
3. **Automatically computed `applicationEligibility`** (stored inside `companies/{companyId}.metrics` and recalculated whenever applications or policies change), using native `google.protobuf.Timestamp` / `kotlin.time.Instant` for **`soonestEligibleAt`**, remaining/used slots, validation telemetry, and a human-readable blocking summary.
4. **CLI / `mise` tooling** (`mise run tracker companies policy`) to set, inspect, seed, and recalculate company policies (seeded immediately with Salesforce's 3-in-12-months policy).
5. **KMP Data-Layer Sync** (`frontend/core/data` & `companies-list/data`) so `Company` and `CompanyMetrics` deserialize and preserve `applicationPolicy` and `applicationEligibility`. *(Compose UI treatment is explicitly **deferred** to a follow-up plan.)*
6. **`/apply` workflow integration** so fit evaluation checks `companies/{companyId}` before drafting and surfaces `soonestEligibleAt` if a company is in cooldown or at quota.

---

## 2. Architecture & Design Principles

```mermaid
flowchart LR
  subgraph Firestore
    A["applications/{id}"]
    E["emails/{id}"]
    C["companies/{companyId}<br/>• applicationPolicy (user/CLI/seed authored)<br/>• metrics.applicationEligibility (derived)"]
  end

  CLI["mise run tracker companies policy<br/>(+ future career-page/ATS seeder)"] -->|writes applicationPolicy| C
  A -->|Eventarc / EventTimelineService / recalculate| S["CompanyMetricsService<br/>+ ApplicationEligibilityEvaluator"]
  E -->|±72h cross-check| V["SubmissionEmailValidator"]
  V --> S
  C -->|reads applicationPolicy| S
  S -->|merges metrics.applicationEligibility| C
  C -->|O(1) read| KMP["KMP Data Layer<br/>Company & CompanyMetrics (UI deferred)"]
  C -->|pre-draft check| Apply["/apply workflow"]
```

### Key Design Decisions

1. **Strict `SUBMITTED`-Only Counting + Email Cross-Check Feedback Loop:**
   - Only applications that reached `SUBMITTED` (or post-submission states `INTERVIEWING`, `OFFER`, `REJECTED` with a submission record/timestamp) count toward `usedSlots` and cooldowns; `DRAFTED`, `RANKED`, `LEAD`, and `NOT_APPLIED` are excluded.
   - `SubmissionEmailValidator` cross-checks each counted submission against `submissionConfirmation` / `emailMessageId` and Firestore's `emails` collection for a matching company confirmation email within a configurable window (default **±72 hours** of `submittedAt`).
   - Validation telemetry (`verifiedSubmissionCount`, `unverifiedSubmissionIds`, `timestampMismatchIds`, `SubmissionVerificationStatus`: `VERIFIED_BY_EMAIL`, `UNVERIFIED_NO_EMAIL`, `TIMESTAMP_MISMATCH`) is recorded on `ApplicationEligibility` so uncorroborated submissions trigger an automated warning/feedback loop rather than silently skewing quota counts.
2. **Embedded Rules with Explicit `priority` Precedence:** `applicationPolicy.rules[]` stays embedded on `companies/{companyId}` (preserving O(1) Firestore reads and avoiding N+1 subcollection queries). Each `ApplicationLimitRule` carries an explicit `priority: Int` (evaluated in ascending order; lower number = higher precedence) for deterministic tie-breaking and `blockingRuleSummary` ordering, while still taking the conservative **latest** `soonestEligibleAt` across all active blocking rules.
3. **Native `Timestamp` / `Instant` Arithmetic:** `soonestEligibleAt` is stored as a `google.protobuf.Timestamp` (mapped to `kotlin.time.Instant` in KMP) rather than a raw `YYYY-MM-DD` string. Calendar offsets (`windowMonths`, `windowDays`) are computed via `java.time.ZonedDateTime` (UTC) `.plusMonths(...)` / `.plusDays(...)` -> `.toInstant()`, leaning on system calendars for leap years and month-end clamping naturally.
4. **Scope & Enforcement Matrix:**
   - `HARD` + `COMPANY_WIDE` -> flips `isEligibleNow = false` (`COOLDOWN_ACTIVE` or `BLOCKED_CONCURRENT`).
   - `SOFT` / `ADVISORY` or narrower scopes (`SAME_ROLE_FAMILY`, `SAME_TEAM`, `SAME_REQUISITION`) -> still computes `soonestEligibleAt` and `blockingRuleSummary`, but sets `status = LIMITED` and keeps `isEligibleNow = true` so unrelated roles aren't falsely hard-blocked.
5. **Policy Seeding Strategy:**
   - Initial manual/CLI seeding via `mise run tracker companies policy set` (starting with **Salesforce**: `3` apps per `12` months).
   - Hunter.io does not expose ATS application-limit rules; a follow-up career-page/ATS policy scraper/seeder can populate `applicationPolicy` from published company career/FAQ pages using the same schema.

---

## 3. Proposed Changes & Implementation Steps

### Parallel Execution Tracks (Antigravity + Junie CLI)

To split work cleanly without merge conflicts:

- **Track 1 — Contracts & Data Models (Antigravity, lands first):** `company.proto`, `tracker.schema.json`, `CompanyMetricsParser.kt` + `CompanyMetricsParserTest.kt`, and KMP `Company.kt` / `CompanyMetrics.kt` / `RemoteCompaniesListDataSourceImpl.kt`. Once Track 1 compiles, Tracks 2 and 3 can run in parallel.
- **Track 2 — Eligibility Engine, Email Cross-Check & Backend (Junie CLI):** `ApplicationEligibilityEvaluator.kt`, `SubmissionEmailValidator.kt`, `CompanyMetricsService.kt`, and the comprehensive unit test suite (`ApplicationEligibilityEvaluatorTest.kt`, `SubmissionEmailValidatorTest.kt`).
- **Track 3 — CLI, `mise` Tooling & `/apply` Workflow (Antigravity):** `CompanyPolicyCommand.kt`, `.config/mise/tasks/tracker/companies/policy.zsh`, `.agents/commands/apply.md`, and live Salesforce seeding/verification.

---

### Component 1: Schema & Protobuf Contracts (`records/proto`, `tracker.schema.json`) — *Track 1*

#### [MODIFY] [company.proto](file:///Users/fnc314/Code/ai/ai-job-tracker/records/proto/src/main/proto/tracker/company.proto)

Add policy, eligibility, and email-verification enums and messages:

- `ApplicationLimitKind`: `UNSPECIFIED`, `ROLLING_WINDOW`, `REJECTION_COOLDOWN`, `CONCURRENT_ACTIVE`, `CALENDAR_PERIOD`, `CUSTOM`
- `ApplicationLimitScope`: `UNSPECIFIED`, `COMPANY_WIDE`, `SAME_ROLE_FAMILY`, `SAME_TEAM`, `SAME_REQUISITION`
- `ApplicationLimitTrigger`: `UNSPECIFIED`, `SUBMISSION`, `ANY_REJECTION`, `INTERVIEW_REJECTION`
- `PolicyEnforcement`: `UNSPECIFIED`, `HARD`, `SOFT`, `ADVISORY`, `UNKNOWN`
- `EligibilityStatus`: `UNSPECIFIED`, `ELIGIBLE`, `LIMITED`, `COOLDOWN_ACTIVE`, `BLOCKED_CONCURRENT`, `UNKNOWN`
- `SubmissionVerificationStatus`: `UNSPECIFIED`, `VERIFIED_BY_EMAIL`, `UNVERIFIED_NO_EMAIL`, `TIMESTAMP_MISMATCH`
- `ApplicationLimitRule`: `kind`, `optional int32 max_applications`, `optional int32 window_months`, `optional int32 window_days`, `scope`, `trigger`, `description`, `int32 priority` *(ascending precedence order)*
- `ApplicationPolicy`: `repeated ApplicationLimitRule rules`, `enforcement`, `raw_policy_text`, `source_url`, `google.protobuf.Timestamp verified_at`, `notes`
- `ApplicationEligibility`: `status`, `is_eligible_now`, `google.protobuf.Timestamp soonest_eligible_at`, `optional int32 used_slots`, `optional int32 max_slots`, `optional int32 remaining_slots`, `blocking_rule_summary`, `int32 verified_submission_count`, `repeated string unverified_submission_ids`, `repeated string timestamp_mismatch_ids`, `google.protobuf.Timestamp evaluated_at`
- Attach `ApplicationEligibility application_eligibility = 8;` to `CompanyMetrics` and `ApplicationPolicy application_policy = 17;` to `Company`.

#### [MODIFY] [tracker.schema.json](file:///Users/fnc314/Code/ai/ai-job-tracker/tracker.schema.json)

- Add schema changelog entry documenting `applicationPolicy` on `company` and `applicationEligibility` on `company.metrics`.
- Add `$defs` for `applicationPolicy`, `applicationLimitRule`, and `applicationEligibility`, and wire them into `$defs.company.properties` and `$defs.company.properties.metrics.properties`.

---

### Component 2: Eligibility Engine, Email Cross-Check & Parser (`backend/service`, `records/parser`) — *Track 1 (Parser) & Track 2 (Engine)*

#### [NEW] `ApplicationEligibilityEvaluator.kt` (in `backend/service/.../service/`)

Pure, deterministic evaluator taking `(policy: ApplicationPolicy?, applications: List<Map<String, Any?>>, now: Instant)` and returning `ApplicationEligibility`:

- **Qualifying applications:** Strictly counts only `SUBMITTED` (and post-submission states `INTERVIEWING`, `OFFER`, `REJECTED` with a submission record/timestamp); excludes `DRAFTED`, `RANKED`, `LEAD`, and `NOT_APPLIED`.
- **Rule evaluation (UTC `ZonedDateTime` calendar arithmetic):**
  - `ROLLING_WINDOW`: Filters qualifying submissions with `appInstant > nowZdt.minusMonths(windowMonths).minusDays(windowDays).toInstant()`. If `count >= maxApplications`, sorts descending, takes the `maxApplications`-th newest instant `t`, and computes `eligibleAt = tZdt.plusMonths(windowMonths).plusDays(windowDays).toInstant()`.
  - `REJECTION_COOLDOWN`: Filters rejected applications (or interview-rejected if `trigger == INTERVIEW_REJECTION`) using rejection timestamp (`updatedAt` / terminal event `ts` / `date`). If `latestRejection + window > now`, computes `eligibleAt`.
  - `CONCURRENT_ACTIVE`: Counts open (`isOpen == true`, non-draft) applications. If `active >= maxApplications`, marks `BLOCKED_CONCURRENT` (`soonestEligibleAt = null`).
  - `CALENDAR_PERIOD`: Counts qualifying submissions in current calendar year/period; if `>= maxApplications`, `eligibleAt` = start of next period.
- **Aggregation:** Sorts rules by `priority` ascending before evaluation for deterministic precedence and tie-breaking, takes the **latest** `soonestEligibleAt` across all blocking rules, sets `usedSlots` / `maxSlots` / `remainingSlots` from the tightest quota rule, and formats `blockingRuleSummary`.

#### [NEW] `SubmissionEmailValidator.kt` (in `backend/service/.../service/`)

- Cross-checks each counted `SUBMITTED` application against `submissionConfirmation` / `emailMessageId` and Firestore's `emails` collection for a matching company confirmation email within a configurable window (default ±72 hours of `submittedAt`).
- Classifies each submission as `VERIFIED_BY_EMAIL`, `UNVERIFIED_NO_EMAIL`, or `TIMESTAMP_MISMATCH` and populates `verifiedSubmissionCount`, `unverifiedSubmissionIds`, and `timestampMismatchIds` on `ApplicationEligibility`.

#### [MODIFY] [CompanyMetricsParser.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/records/parser/src/main/kotlin/dev/fnc314/aijobtracker/records/parser/CompanyMetricsParser.kt)

- Serialize/deserialize `applicationEligibility` (including `soonestEligibleAt` as ISO-8601 timestamp and email-verification telemetry) within `CompanyMetrics` maps.

#### [MODIFY] [CompanyMetricsService.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/backend/service/src/main/kotlin/dev/fnc314/aijobtracker/backend/service/CompanyMetricsService.kt)

- In `recalculateCompanyMetrics(targetCompanyId)`: read existing `companies/{companyId}.applicationPolicy` (if present), run `ApplicationEligibilityEvaluator` + `SubmissionEmailValidator`, and include `applicationEligibility` in the merged `metrics` map.

---

### Component 3: CLI & `mise` Tooling (`frontend/apps/cli`, `.config/mise/tasks/tracker/companies/`) — *Track 3*

#### [NEW] `CompanyPolicyCommand.kt` & `.config/mise/tasks/tracker/companies/policy.zsh`

- Add `mise run tracker companies policy get <companyId>` and `mise run tracker companies policy set <companyId> ...` to author `applicationPolicy` on `companies/{companyId}` and immediately trigger `recalculateCompanyMetrics(companyId)`.
- Seed **Salesforce** (`3` apps / `12` months).

---

### Component 4: Frontend KMP Data Models (`frontend/core/data`, `frontend/features/companies-list/data`) — *Track 1*

*(Compose UI treatment is deferred to a follow-up plan.)*

#### [MODIFY] [Company.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/model/Company.kt) & [CompanyMetrics.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/core/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/model/CompanyMetrics.kt)

- Add KMP domain models `ApplicationPolicy`, `ApplicationLimitRule`, `ApplicationEligibility` (with full KDoc per repo standards and `kotlin.time.Instant?` for `soonestEligibleAt`).
- Update `CompanyMetrics.fromMap(...)` and [RemoteCompaniesListDataSourceImpl.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/companies-list/data/src/commonMain/kotlin/dev/fnc314/aijobtracker/frontend/features/companieslist/data/source/impl/RemoteCompaniesListDataSourceImpl.kt) (including `mergeCompanyGroup`) to parse and preserve `applicationPolicy` and `applicationEligibility`.

---

### Component 5: Workflow Integration (`.agents/commands/apply.md`) — *Track 3*

#### [MODIFY] [.agents/commands/apply.md](file:///Users/fnc314/Code/ai/ai-job-tracker/.agents/commands/apply.md)

- In Step 1 (Fit Evaluation), check `companies/{companyId}` eligibility. If `isEligibleNow == false` or `remainingSlots == 0`, surface `soonestEligibleAt` and `blockingRuleSummary` prominently in `outcome.md` and at the Step 1.5 confirmation gate.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

1. **Comprehensive `ApplicationEligibilityEvaluator` unit test suite:**
   - Rolling window: under quota, at quota, expired window; `DRAFTED`/`LEAD` excluded.
   - Calendar edge cases: leap-year `2024-02-29 + 12 months` -> `2025-02-28`, month-end `2026-01-31 + 1 month` -> `2026-02-28`.
   - Post-rejection cooldown: `ANY_REJECTION` vs `INTERVIEW_REJECTION`.
   - Concurrent active cap: `BLOCKED_CONCURRENT` with `soonestEligibleAt == null`.
   - Multi-rule composition: conservatively picks the latest `soonestEligibleAt` and respects deterministic `priority` ascending ordering.
   - Enforcement & scope matrix: `HARD` vs `SOFT` vs `ADVISORY`, `COMPANY_WIDE` vs narrower scopes.
   - Missing/empty policy: `UNKNOWN`, `isEligibleNow == true`.
2. **Automated Email Cross-Check (`SubmissionEmailValidatorTest`):**
   - Matched confirmation email within ±72h window -> `VERIFIED_BY_EMAIL`.
   - Missing confirmation email -> `UNVERIFIED_NO_EMAIL` flagged in `unverifiedSubmissionIds`.
   - Confirmation email outside ±72h window -> `TIMESTAMP_MISMATCH` flagged in `timestampMismatchIds`.
   - Non-submitted (`DRAFTED`) records excluded from validation.
3. **Parser & KMP model tests:** Extend `CompanyMetricsParserTest` and frontend mapper tests for round-trip serialization.
4. **Static analysis & architectural checks:**
   - `./gradlew :records:proto:build :records:parser:test :backend:service:test`
   - `mise run detekt`
   - Konsist tests (`./gradlew :tests:test`) to verify KDoc coverage.

### Manual Verification

1. Seed Salesforce's policy via `mise run tracker companies policy set salesforce --kind rolling_window --max 3 --months 12 --enforcement soft --raw "Apply to at most 3 roles within 12 months"`.
2. Run `mise run tracker companies recalculate --company-id salesforce`.
3. Verify `companies/salesforce` in Firestore shows `usedSlots = 3`, `maxSlots = 3`, `remainingSlots = 0`, `soonestEligibleAt` in July 2027 (`2027-07-30T...Z`), and email cross-check telemetry.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-09/171800_company-application-limits-and-eligibility.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
