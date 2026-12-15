# Implementation Plan: Align tracker:list Help With the Kotlin CLI

**Status:** Completed  
**Date:** 2026-12-10  
**Target:** `tracker`  
**Harness:** Junie  
**Model:** gpt-6-luna  
**Session:** junie-session-261210-213637-1ukv  

---

## 1. Executive Summary & Goals

`mise run tracker:list --help` currently advertises `--status`, `--channel`, `--company`, and `--json`. The invoked Kotlin `ListApplicationsCommand` instead implements `--status`, `--open`, `--limit`, and `--json`. Mise rejects `mise run tracker:list --open --help` with `unexpected word: --open` before starting the wrapper, while direct Kotlin CLI help confirms that `--open` is implemented.

The cause is a split CLI contract: Mise reads and validates the task's embedded `#USAGE` declarations and generates its help from them; it does not inspect the delegated Clikt command. The wrapper metadata was not kept aligned with the Kotlin command, so both Mise help and generated Mise task documentation reflect the wrong options. The Job Tracker skill also lists `--tag`, which the current Kotlin command does not implement.

Align the task metadata and dependent documentation to the active Kotlin CLI contract, keeping `--open` available through the namespaced Mise task and removing flags that are not implemented.

## 2. Architecture & Design Principles

- Treat `ListApplicationsCommand` as the executable source of truth for `tracker list` options.
- Keep the Mise task as a thin wrapper, but mirror the Clikt flags in its `#USAGE` metadata because Mise uses that metadata for validation and help generation.
- Regenerate `docs/mise/` from task metadata rather than editing generated task documentation by hand.
- Do not add `--channel`, `--company`, or `--tag` to the CLI unless a separate product requirement calls for implementing those filters.

## 3. Proposed Changes & Implementation Steps

1. Update `.config/mise/tasks/tracker/list.zsh` `#USAGE` declarations to exactly match the Kotlin command: `--status <status>`, `--open`, `--limit <limit>`, and `--json`. Remove the unsupported `--channel` and `--company` declarations.
2. Update the Inspect entry in `.agents/skills/job-tracker/SKILL.md` to document only supported list filters (`--open`, `--status`, `--limit`, and `--json`), removing `--tag`.
3. Run `mise run docs:tasks` to regenerate `docs/mise/tracker-list.zsh.md`. Check whether the obsolete `docs/mise/tracker-list.py.md` is removed; if the generator leaves it behind, remove that stale generated page.
4. Verify the Mise task help, task argument validation, and direct Kotlin CLI help agree. Do not query or print tracker records during verification.

## 4. Verification Plan & Testing Checklist

- [x] `mise run tracker:list --help` advertises `--status`, `--open`, `--limit`, and `--json`, and no longer advertises `--channel` or `--company`.
- [x] `mise run tracker:list --open --help` exits successfully, confirming Mise accepts the flag.
- [x] `./gradlew -q :frontend:apps:cli:run --args='tracker list --help'` continues to show the same supported option set.
- [x] `mise run docs:tasks` completes and the generated active task documentation agrees with the CLI; no stale `tracker-list.py.md` page remains.
- [x] The Job Tracker skill documents no unsupported list flags.

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-10/213829_align-tracker-list-mise-help.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
