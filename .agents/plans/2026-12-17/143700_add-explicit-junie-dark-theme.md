# Implementation Plan: Add Explicit Junie Dark Theme

**Status:** In Progress
**Date:** 2026-12-17
**Target:** repository-wide
**Harness:** Junie
**Model:** gpt-6-luna
**Session:** session-261217-103148-olot

---

## 1. Executive Summary & Goals

Provide an optional repository-maintained Junie CLI theme JSON that fully and explicitly reproduces the built-in Dark theme without changing the existing appearance or activating it automatically. Store the implementation plan canonically under `.agents/plans/`, register it, and keep the former `.junie/plans/` path as a short pointer until the user removes it manually.

The feature adds a strict-JSON template under `.junie/` and documents how users copy it into their Junie CLI theme directory and select it. Leave `.junie/config.json`, the built-in theme, and the user's current theme selection unchanged.

## 2. Architecture & Design Principles

`.junie/config.template.jsonc` is an annotated CLI configuration reference, while `.junie/config.json` currently contains guidelines and MCP/skill discovery settings. Neither provides a project-level theme setting. Junie themes use a separate JSON format with `defs` and `theme` sections.

Junie's [theme documentation](https://junie.jetbrains.com/docs/junie-cli-themes.html) specifies that custom themes load at CLI startup from `~/.junie/themes` or `$JUNIE_HOME/themes`; the filename becomes the selectable theme name. `auto`, `dark`, and `light` are reserved names, and selection is available through `/themes` or `/settings`.

The custom theme must be complete and independent: define every documented palette value and theme token with the exact current built-in Dark values, and omit `extends`. Verify those values against an authoritative current Junie source rather than guessing.

## 3. Proposed Changes & Implementation Steps

### ✓ Step 1: Canonicalize and register the theme plan

The full plan now lives in the canonical dated plan directory and is registered with its current status. The previous `.junie/plans/` file contains only a pointer to this plan; the user will remove it manually later.

- Relocate the plan to `.agents/plans/YYYY-MM-DD/HHMMSS_add-explicit-junie-dark-theme.md` using `.agents/plans/TEMPLATE.md` and its required metadata.
- Add the matching repository-wide plan row to `.agents/plans/README.md` with status and scope synchronized.
- Replace the old `.junie/plans/add-explicit-junie-dark-theme.md` contents with a link to the canonical plan; do not retain a duplicate plan there.

### ✓ Step 2: Add the complete dark-equivalent theme JSON

The repository contains a standalone Junie theme template with every documented dark color and token explicitly defined.

- Add `.junie/theme.template.json` using Junie's documented `defs` and `theme` schema.
- Define the complete palette and interface, diff, and Markdown token inventory with verified built-in Dark values; omit `extends`.
- Parse the file as strict JSON and verify complete key coverage and exact value equivalence.

### * Step 3: Document installation and verify Junie theme loading

Installation and selection instructions are documented; Junie startup with an isolated theme directory succeeds, but the interactive theme list could not be reached because the fresh CLI profile stops at account onboarding.

- Update root `JUNIE.md` with copy, restart, and selection instructions for `dark-explicit`, including the `$JUNIE_HOME/themes` alternative.
- Leave `.junie/config.json` and the selected built-in theme untouched.
- Load a temporary copy through Junie CLI and verify the theme is listed without validation errors.

## 4. Verification Plan & Testing Checklist

- [x] Parse `.junie/theme.template.json` as strict JSON and verify it has the complete documented `defs` and `theme` key inventory, with no `extends` dependency.
- [x] Compare every defined value against the authoritative current built-in Dark theme values.
- [ ] Copy the template into a temporary Junie theme directory, restart/load Junie CLI, and confirm the custom `dark-explicit` entry appears without schema or missing-token errors.
- [x] Verify `.junie/config.json` and the default built-in theme selection are not changed by the feature; CLI validation used a separate `JUNIE_HOME`.

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-17/143700_add-explicit-junie-dark-theme.md` and registered in `.agents/plans/README.md`.
- [ ] Craft a single commit of all changed files.
- [ ] Stage changed files and craft a commit message based on the name of this file.
- [ ] Push `git push origin main`.
