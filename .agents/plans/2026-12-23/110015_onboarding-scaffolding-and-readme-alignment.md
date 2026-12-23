# Implementation Plan: Onboarding Scaffolding and README Alignment

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon  
**Session:** dabe55fd-6a23-4a06-ba70-335ea290158b  

---

## 1. Executive Summary & Goals

Bridge the deterministic CLI setup (`mise run setup`) with the agentic onboarding workflow (`/setup`) so any fresh clone of `ai-job-tracker` is immediately runnable without hand-editing profile files or colliding with personal data in Git. Simultaneously, align `README.md` and `SETUP.md` with the Typst document engine and canonical `.agents/` layout.

### Goals

- Auto-scaffold gitignored `01-candidate-profile.md` and `02-behavioral-profile.md` from their tracked `*.example.md` twins during `mise run setup` when missing.
- Ensure `/setup` (`.agents/commands/setup.md`) cleanly detects and populates those gitignored files without modifying tracked example scaffolds.
- Add a concise **2-Step Quick Start** (`mise run setup` → `/setup`) to `README.md` and update remaining LaTeX/legacy `.claude/` references to Typst and `.agents/`.

---

## 2. Architecture & Design Principles

- **Single-User Cockpit Model:** One repository clone equals one individual's personal cockpit. No multi-tenant profile switching or profile-sync complexity.
- **Framework vs. Personal Data Separation:**
  - Tracked in Git: layout templates (`templates/typst/**`), methodology guides (`03`–`08`), and anonymized `*.example.md` / `*.example.typ` scaffolds.
  - Ignored by Git: `01-candidate-profile.md`, `02-behavioral-profile.md`, `*.local.typ`, `*.local.md`, and `job-applications/**`.
- **Safe Scaffolding & Evolutionary Updates:**
  - `mise run setup` (deterministic CLI) never overwrites existing personalized `01-candidate-profile.md` or `02-behavioral-profile.md` files; it only seeds them from `*.example.md` when missing.
  - `/setup` (agentic onboarding) supports **incremental enhancement/updates** on subsequent invocations, maintaining a lightweight **Profile Evolution Timeline** (dated entries of when skills, roles, or behavioral insights were added/updated) so subsequent applications naturally evolve over time.

---

## 3. Proposed Changes & Implementation Steps

### Step 1: Extend `mise run setup` (`.config/mise/tasks/admin/setup.zsh`)

- Before invoking `:frontend:apps:cli:run --args="tracker check"`, check whether `.agents/skills/job-application-assistant/01-candidate-profile.md` and `02-behavioral-profile.md` exist.
- If missing (and `--check` is not set), copy from `01-candidate-profile.example.md` and `02-behavioral-profile.example.md`.
- In `--check` mode, report readiness status (`OK` / `MISSING — run mise run setup`) without writing files.
- Add optional `--onboard` / `--agent <auto|claude|gemini|opencode|codex>` flags to hand off directly into the interactive agentic `/setup` flow:
  - **Env-Var Resolution & Persistence (`mise` + `.env.local`):**
    1. Respect explicit CLI flags first (`--agent <cli>`).
    2. If required/optional env vars (e.g. `AI_AGENT_CLI`, `GOOGLE_CLOUD_PROJECT`, etc.) are already present in the current shell environment (even if absent from `mise.toml`/`.env.local`), **use them as-is** without overwriting or duplicating them.
    3. If a user provides new values interactively during setup that are not in the shell environment, persist them to gitignored `.env.local` (which `mise.toml` already loads via `_ = { file = ".env.local" }`) rather than mutating tracked `mise.toml`.
  - Auto-detects an available agent CLI on `$PATH` if still unset, and launches it with `.agents/commands/setup.md` (e.g. `claude "/setup"`, `gemini "/setup"`).
  - Skips agent handoff in `--check` mode or non-interactive/CI shells, printing a fallback instruction to run `/setup` manually.

### Step 2: Align `/setup` (`.agents/commands/setup.md`)

- Document that `01-candidate-profile.md` and `02-behavioral-profile.md` are gitignored local files seeded from `*.example.md`.
- Ensure Step 3 (file generation) writes strictly to the gitignored local paths and never modifies `*.example.md`.
- Add an **Evolutionary Update / Timeline** convention: when `/setup` is re-run on existing profile files, it merges new findings non-destructively and appends a dated entry to a `## Profile Evolution Timeline` section (e.g. `- **YYYY-MM-DD:** Added <skill/role/insight>`) so future `/apply` and `/rank` runs benefit from the candidate's evolving history.

### Step 3: Update All Affected `*.md` Files (Typst & `.agents/` Alignment)

- Add a concise **Quick Start (2 Steps)** section to `README.md`:
  1. `mise run setup` — validates environment and scaffolds local gitignored profile files.
  2. `/setup` — populates or incrementally updates your profile from your CV, LinkedIn export, or interactive interview.
- Audit **all active `*.md` files** across the repository (e.g. `README.md`, `SETUP.md`, `AGENTS.md`, `CONTRIBUTING.md`, `templates/README.md`, `.agents/commands/*.md`, `.agents/skills/**/SKILL.md` and guides—excluding historical `.agents/plans/` and `CHANGELOG.md`) and update stale LaTeX (`moderncv`, `pdflatex`, `xelatex`, `cover.cls`) references to Typst (`templates/typst/`, `typst`) and legacy `.claude/skills/` paths to `.agents/skills/`.

---

## 4. Verification Plan & Testing Checklist

- [ ] Temporarily move local `01-candidate-profile.md` / `02-behavioral-profile.md` aside in a test directory or backup and run `mise run setup --check` → verifies read-only reporting.
- [ ] Run `mise run setup` → verifies missing files are copied from `*.example.md` and `git status` remains clean (files stay ignored).
- [ ] Re-run `mise run setup` with existing personalized files → verifies zero overwrite.
- [ ] Run `mise run docs:tasks` and `mise run lint` (Arbitre / Detekt / shellcheck) to confirm zero regressions.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/110015_onboarding-scaffolding-and-readme-alignment.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
