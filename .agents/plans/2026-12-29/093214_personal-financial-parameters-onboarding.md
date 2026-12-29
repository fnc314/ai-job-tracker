# Implementation Plan: Personal Financial Parameters in `/setup` and `/apply`

**Status:** Completed  
**Date:** 2026-12-29  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** `9c4b40db-5150-45a3-b80d-e55b0b646a05`  

---

## 1. Executive Summary & Goals

Embed user-specific **Financial Parameters** (lifestyle parity baseline, hard-stops, and financial aspirations) into:

1. **`/setup` onboarding** (`.agents/commands/setup.md`) so every user is asked for their personal financial baseline, non-negotiable obligations/hard-stops, and aspirational goals.
2. **Candidate Profile schema** (`01-candidate-profile.example.md` for the generic template, and gitignored `01-candidate-profile.md` + `04-job-evaluation.md` for the user's actual numbers).
3. **`/apply` holistic evaluation** (`.agents/commands/apply.md` Step 1 & Step 1.5 `outcome.md`) so every opening is evaluated against the candidate's personal 3-tier financial thresholds rather than a generic salary number.

### Privacy & Separation (MANDATORY)

- **Tracked files** (`01-candidate-profile.example.md`, `.agents/commands/setup.md`, `.agents/commands/apply.md`) MUST contain **zero personal data** (no street addresses, no personal salary figures).
- **Gitignored local files** (`01-candidate-profile.md`, `04-job-evaluation.md`) hold the user's actual parameters:
  - **Tier 1 (Lifestyle Parity):** Salary required in the target location/work-mode to maintain the same lifestyle as **$150,000 in Pittsburgh, PA**.
  - **Tier 2 (Lifestyle + Home Retention):** Salary required to meet Tier 1 **and** retain **4361 Lydia Street, 15207** without renters.
  - **Tier 3 (Lifestyle + Home Retention + Expansion):** Salary required to meet Tier 1 + Tier 2 **and** save to purchase **4359 Lydia Street, 15207** when the current occupant is done.

---

## 2. Architecture & Design Principles

- **Three-Tier Financial Evaluation Model**:
  1. **Tier 1 — Lifestyle Parity**: CoL-adjusted equivalent of the candidate's baseline salary & home city.
  2. **Tier 2 — Hard-Stop / Obligation Retention**: Tier 1 + fixed personal obligations (e.g., retaining a primary residence without rental income).
  3. **Tier 3 — Aspirational Target**: Tier 2 + savings/acquisition goals (e.g., saving to purchase an adjacent property).
- **Idempotent Onboarding**: `/setup` asks for these parameters in Path C (Interview mode) and as a mandatory gap-check in Path A/B if `## Financial Parameters` is missing from `01-candidate-profile.md`.

---

## 3. Proposed Changes & Implementation Steps

### 3.1 Profile Template & Local Profile

- **[MODIFY]** `.agents/skills/job-application-assistant/01-candidate-profile.example.md`
  - Add a generic `## Financial Parameters` section with placeholders for Baseline Lifestyle Anchor, Tier 1 (Lifestyle Parity), Tier 2 (Obligations / Hard-Stops), Tier 3 (Financial Aspirations), and Relocation/Remote rules.
- **[MODIFY]** `.agents/skills/job-application-assistant/01-candidate-profile.md` *(gitignored)*
  - Populate `## Financial Parameters` with Franco's 3 tiers (`$150,000` Pittsburgh, PA baseline; `4361 Lydia Street, 15207` retention without renters; `4359 Lydia Street, 15207` acquisition savings).
- **[MODIFY]** `.agents/skills/job-application-assistant/04-job-evaluation.md` *(gitignored)*
  - Align `## Career Goals & Motivation Filters -> Location & Salary` with the 3-tier financial evaluation model.

### 3.2 Onboarding & Evaluation Commands

- **[MODIFY]** `.agents/commands/setup.md`
  - Add **Financial Parameters, Hard-Stops & Aspirations** to Path C and to Path A/B gap-filling.
- **[MODIFY]** `.agents/commands/apply.md`
  - Update Step 1 (`4. Salary benchmark`) and Step 1.5 (`outcome.md` Section 4: `Salary & Location Benchmark`) to evaluate every opening against Tier 1, Tier 2, and Tier 3 (including CoL adjustment for the target city/work-mode).

### 3.3 Agent-Agnostic Cleanup

- **[MODIFY]** `.gitignore`
  - Remove legacy `.claude/skills/job-application-assistant/*` entries so only canonical `.agents/` paths remain.
- **[MODIFY]** `.agents/commands/setup.md` & `.agents/commands/apply.md`
  - Scrub any remaining agent-specific `.claude/` or single-agent references so all instructions are strictly `.agents/`-canonical.

---

## 4. Verification Plan & Testing Checklist

1. **PII Check**: Run `git diff` across all tracked files to verify zero personal addresses or personal salary figures appear in tracked files.
2. **Consistency Check**: Verify `01-candidate-profile.example.md`, `.agents/commands/setup.md`, and `.agents/commands/apply.md` use matching section and tier names.
3. **Evaluation Dry-Run**: Verify `01-candidate-profile.md` and `04-job-evaluation.md` contain all 3 financial tiers cleanly.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-29/093214_personal-financial-parameters-onboarding.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
