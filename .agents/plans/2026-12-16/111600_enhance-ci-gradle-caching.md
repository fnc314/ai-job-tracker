# Implementation Plan: Enhance GitHub Actions Gradle & Tooling Caching

**Status:** Completed  
**Date:** 2026-12-16  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Hydrogen (Low)  
**Session:** d78d80cd-2732-4e3a-9ed7-9bae14762979  

---

## 1. Executive Summary & Goals

Every Gradle-backed GitHub Actions workflow currently prints:

> `Basic Caching: This build uses the basic open-source caching provider. For faster builds and advanced features, consider switching to the Enhanced Caching provider. See https://github.com/gradle/actions/blob/main/DISTRIBUTION.md for details.`

In addition, several workflows have gaps in cache configuration:

- `gradle/actions/setup-gradle@v6` is pinned to `cache-provider: basic` in `ci.yml`, `deploy-backend.yml`, `mise-docs-all.yml`, and `pages.yml` (and omitted in `audit-vulnerabilities.yml`).
- `mise-docs-all.yml` and `pages.yml` set `jdx/mise-action@v5` with `cache: false`, forcing cold mise tool resolution or skipping mise cache reuse.
- `ci.yml` runs `mise run lint` and `mise run test` without `cache-read-only: false` / explicit cache-key scoping or `actions/cache@v4` for Kotlin/Native (`~/.konan`) where applicable.

**Goal:** Switch `gradle/actions/setup-gradle@v6` to the **Enhanced Caching** provider (which is free for public repositories on GitHub Actions and provides faster, smarter, concurrent-safe Gradle cache restoration/saving), align `jdx/mise-action@v5` caching, and delegate execution to Junie CLI.

---

## 2. Architecture & Design Principles

1. **Enhanced Caching Provider (`gradle/actions/setup-gradle@v6`):**
   - Omitting `cache-provider: basic` (or setting `cache-provider: enhanced`) enables Gradle's Enhanced Caching provider, which:
     - Eliminates `Basic Caching: ...` warnings and `@actions/cache` key-reservation collisions (`Unable to reserve cache with key ... another job may be creating this cache` seen in `mise-docs-all`).
     - Supports incremental, concurrent-safe cache updates and faster compression/transfer on `ubuntu-latest`.
2. **Mise Tooling Cache (`jdx/mise-action@v5`):**
   - Keep `cache: true` on `jdx/mise-action@v5` where mise installs tools (`ci.yml`, `mise-docs-all.yml`, `pages.yml` if tools are installed).
3. **Zero Regression on Existing Build Cache Alignment:**
   - Preserve `BuildCacheSettingsPlugin.kt` CI behavior (`CI=true` uses `~/.gradle/caches/build-cache-1`) and `~/.gradle/caches/dokka` caching in `pages.yml` and `mise-docs-all.yml`.

---

## 3. Proposed Changes & Implementation Steps

### Component 1: GitHub Actions Workflows (`.github/workflows/`)

#### [MODIFY] `.github/workflows/ci.yml`

- Remove `cache-provider: basic` (or set `cache-provider: enhanced`) on all `gradle/actions/setup-gradle@v6` steps (`lint`, `dev-tests`, `skill-checks`).

#### [MODIFY] `.github/workflows/pages.yml`

- Remove `cache-provider: basic` (use default `enhanced` provider) on `gradle/actions/setup-gradle@v6`.

#### [MODIFY] `.github/workflows/mise-docs-all.yml`

- Remove `cache-provider: basic` (use default `enhanced` provider) on `gradle/actions/setup-gradle@v6`.

#### [MODIFY] `.github/workflows/deploy-backend.yml`

- Remove `cache-provider: basic` (use default `enhanced` provider) on `gradle/actions/setup-gradle@v6`.

#### [MODIFY] `.github/workflows/audit-vulnerabilities.yml`

- Verify `gradle/actions/setup-gradle@v6` uses the default `enhanced` provider cleanly.

### Component 2: Delegation to Junie CLI

Upon plan approval:

1. Delegate the workflow updates across `.github/workflows/*.yml` to **Junie CLI** (`junie`) with explicit instructions to switch `setup-gradle@v6` to Enhanced Caching, verify all 5 workflows with `mise run arbitre`, and report any remaining cache warnings.

---

## 4. Verification Plan & Testing Checklist

### Automated Tests

1. Run `mise run arbitre` (`arbitre --profile correctness --color --debug --verbose`) to verify all 5 workflow files have 0 syntax/schema errors.
2. Run `MISE_JOBS=1 mise run lint` to confirm `detekt`, `konsist`, and Arbitre pass.
3. After pushing, inspect `gh run view` on `CI` and `mise docs all` to confirm:
   - `Basic Caching` warning is gone.
   - Enhanced Caching provider is active and saving/restoring cache entries without key-reservation errors.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-16/111600_enhance-ci-gradle-caching.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Push `git push origin main`
