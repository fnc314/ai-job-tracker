# Implementation Plan: Company Policy Discovery & Seeding (Email Sweep + Web Research)

**Status:** Completed  
**Date:** 2026-12-09  
**Target:** `tracker`, `backend`, and `companies` data  
**Harness:** Antigravity (orchestrator) + Junie CLI (primary execution runner)  
**Model:** Gemini 4 Neon (Low)  
**Session:** d679f75e-b2ca-43f2-864b-3bc2c5aac037  
**Depends On:** [`171800_company-application-limits-and-eligibility.md`](./171800_company-application-limits-and-eligibility.md)  

---

## 1. Executive Summary & Goals

With `applicationPolicy` and `metrics.applicationEligibility` now live for `salesforce`, the next step is to discover and seed application frequency and cooldown rules across **all** remaining tracked companies in Firestore (excluding `salesforce`) with **equal priority**, executed primarily via **Junie CLI** (monitoring running state).

Specific leads to verify during the sweep:

- **Capital One** (`capital-one`) — likely has a recruiter email in Gmail/Firestore stating their rate limits.
- **Anthropic** (`anthropic`) and **Duolingo** (`duolingo`) — suspected frequency/cooldown limits.

Evidence will be gathered from three complementary sources:

1. **Gmail & Firestore `emails` sweep** for explicit rejection cooldowns, application caps, or "wait X months" clues.
2. **Hunter.io / `companies/{id}.website` anchoring** (enriching missing domains via `mise run tracker:companies:enrich` if needed) to locate official career/FAQ pages.
3. **Web research (`search_web`)** on official career sites, ATS FAQs, and published applicant guidelines.

---

## 2. Architecture & Design Principles

### Evidence Hierarchy (Zero Fabrication)

1. **Direct Employer / ATS Email (Highest Signal):** E.g., *"please wait 6 months before reapplying"* or *"you have reached the maximum of X applications"*.
2. **Official Career Site / ATS FAQ:** Published policy with `sourceUrl` recorded.
3. **Unknown / Unverified:** Do **not** guess or fabricate limits; leave `applicationPolicy` unset (or `POLICY_ENFORCEMENT_UNKNOWN` if partially observed).

### Role of Hunter.io

Hunter.io provides company domain/website enrichment (`CompanyEnrichmentService`) to anchor career-page discovery; it does not expose ATS application-limit policies directly.

### Two-Stage Seeding (Review Gate -> Live Apply)

All discovered policies are staged in a reviewable summary table (`companyId`, `kind`, `max`/`months`/`days`, `enforcement`, `rawPolicyText`, `sourceUrl` / email evidence) for your confirmation before writing to Firestore via `mise run tracker:companies:policy set`.

---

## 3. Proposed Changes & Implementation Steps

### Step 1 — Inventory Tracked Companies

- Query Firestore `companies` (excluding `salesforce`); treat all companies with equal priority.

### Step 2 — Email Sweep for Policy Clues (Junie CLI)

- Refresh/read `generated/gmail-inbox.json` (and Firestore `emails` collection) and scan for cooldown/limit patterns (including Capital One recruiter emails):
  - `reapply`, `wait \d+ (months|days)`, `within \d+ months`, `maximum of`, `limit of`, `cool.?down`, `6 months`, `12 months`, `90 days`, `30 days`, `3 roles`, `2 roles`.
- Group all matching snippets by company and record the source email ID/timestamp.

### Step 3 — Hunter.io Domain Anchor & Web Research (Junie CLI + Web Search)

- Across all tracked companies (excluding `salesforce`), verify `companies/{id}.website` (running `mise run tracker:companies:enrich` if missing) in manageable batches.
- Run targeted `search_web` queries against official career/FAQ/ATS pages to extract verbatim `rawPolicyText` and `sourceUrl`.

### Step 4 — Reviewable Seed Proposal

- Present a concise table of every discovered policy with exact verbatim `rawPolicyText`, proposed `ApplicationLimitRule` fields (`kind`, `maxApplications`, `windowMonths`/`windowDays`, `scope`, `trigger`, `enforcement`, `priority`), and source evidence for user approval.

### Step 5 — Seed & Recalculate

- Apply approved policies via `mise run tracker:companies:policy set <companyId> ...`.
- Run `mise run tracker:companies:recalculate` to populate `metrics.applicationEligibility` (including `soonestEligibleAt` and email cross-check telemetry).

---

## 4. Verification Plan & Testing Checklist

- [ ] Confirm `companies/salesforce` is untouched.
- [ ] Verify each seeded company via `mise run tracker:companies:policy get <companyId> --json` (checking `applicationPolicy`, `usedSlots`, `remainingSlots`, `soonestEligibleAt`, and `verifiedSubmissionCount`).
- [ ] Confirm zero fabricated rules (every seeded policy has either an email clue or official `sourceUrl`).

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-09/181200_company-policy-discovery-and-seeding.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files (if any repo files are modified)
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
