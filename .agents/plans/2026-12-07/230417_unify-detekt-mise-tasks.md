# Implementation Plan: Unify Detekt Mise Tasks Under dev:detekt

**Status:** Completed  
**Date:** 2026-12-07  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (Low)  
**Session:** dd24c906-e6ef-4870-96d0-40d67645c1eb  

---

## 1. Executive Summary & Goals

Currently, Detekt execution in `.config/mise/tasks/` is split across three tasks:

- `dev:detekt` (`.config/mise/tasks/dev/detekt.zsh`, alias `detekt`)
- `frontend:detekt` (`.config/mise/tasks/frontend/detekt.zsh`)
- `records:detekt` (`.config/mise/tasks/records/detekt.zsh`)

`frontend:detekt` exists as a shell workaround that scans `frontend/{apps,core,features}` because `frontend/build.gradle.kts` lacks an aggregate `detekt` task (unlike `backend`, `records`, and `internal`, which each register an ad-hoc `tasks.register("detekt")` block). `records:detekt` is a one-off wrapper around `:records:detekt`, while `backend`, `internal`, and `tests` have no dedicated mise tasks.

**Goals:**

1. Introduce a dedicated `DetektAggregateConventionPlugin` (`dev.fnc314.aijobtracker.detekt.aggregate`, `libs.plugins.local.detekt.aggregate`) for subsystem root projects, keeping `DetektConventionPlugin` (`dev.fnc314.aijobtracker.detekt`, `libs.plugins.local.detekt`) focused solely on leaf modules.
2. Adopt `alias(libs.plugins.local.detekt.aggregate)` across all 5 subsystem root `build.gradle.kts` files (`backend`, `records`, `internal`, `frontend`, `tests`) and remove ad-hoc `tasks.register("detekt")` blocks.
3. Unify all Detekt execution under `dev:detekt` (`mise run detekt [target] [--fix]`) in a single `./gradlew` invocation.
4. Retire `.config/mise/tasks/frontend/detekt.zsh`, `.config/mise/tasks/records/detekt.zsh`, and their stale `docs/mise/` entries.

---

## 2. Architecture & Design Principles

- **Separated leaf vs. aggregate plugins:**
  - `DetektConventionPlugin` (`libs.plugins.local.detekt`) remains dedicated to leaf modules: applies `dev.detekt`, configures `DetektExtension`, and attaches `detektPlugins`.
  - `DetektAggregateConventionPlugin` (`libs.plugins.local.detekt.aggregate`) is dedicated to subsystem root projects: registers `tasks.register("detekt")` in `group = "detekt"` and lazily wires `dependsOn(sub.tasks.named("detekt"))` only for subprojects that apply `DetektConventionPlugin` (`sub.plugins.withType(DetektConventionPlugin::class.java)`).
  - This isolates aggregate task creation and plugin-type querying from leaf configuration, and eliminates ad-hoc `tasks.register("detekt")` blocks in subsystem `build.gradle.kts` files.
- **Single canonical mise entrypoint:** `dev:detekt` (alias `detekt`) serves as the sole CLI entrypoint, accepting an optional `[target]` argument (`all` by default, or `records`, `backend`, `internal`, `tests`, `frontend`) and `-f` / `--fix` for auto-correction.
- **Single Gradle invocation:** Running `mise run detekt` (or `mise run detekt --fix`) invokes `./gradlew` once instead of spawning a separate `mise run frontend:detekt` subprocess.

---

## 3. Proposed Changes & Implementation Steps

1. **Create `DetektAggregateConventionPlugin` and register it**
   - Add `DetektAggregateConventionPlugin.kt` in `gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/config/`:
     - Register `tasks.register("detekt")` with `group = "detekt"` and `description = "Runs Detekt across ${project.name} modules"`.
     - For each `subproject`, use `sub.plugins.withType(DetektConventionPlugin::class.java) { detektTask.configure { dependsOn(sub.tasks.named("detekt")) } }`.
   - Register `local-detekt-aggregate = { id = "dev.fnc314.aijobtracker.detekt.aggregate" }` in `gradle/libs.versions.toml`, `CatalogTypes.kt`, and `gradle/tools/plugins-projects/build.gradle.kts`.
   - Apply `alias(libs.plugins.local.detekt.aggregate)` to `backend/build.gradle.kts`, `records/build.gradle.kts`, `internal/build.gradle.kts`, `frontend/build.gradle.kts`, and `tests/build.gradle.kts`, and remove the ad-hoc `tasks.register("detekt")` blocks from `backend`, `records`, and `internal`.

2. **Update `.config/mise/tasks/dev/detekt.zsh`**
   - Add `#USAGE arg "[target]" help="Subsystem to check (all, records, backend, internal, tests, frontend)" default="all"` alongside `#USAGE flag "-f --fix" help="Auto-correct supported formatting and style violations" default="false"`.
   - Map `usage_target` (default `all`) to Gradle task(s):
     - `all`: `:records:detekt :backend:detekt :internal:detekt :tests:detekt :frontend:detekt`
     - `records` | `backend` | `internal` | `tests` | `frontend`: `:${target}:detekt`
     - Any other value: exit non-zero with a clear error message.
   - Forward `-Pdetekt.autoCorrect=true` when `usage_fix` is `true`, plus any remaining passthrough Gradle arguments, in a single `exec "${MISE_PROJECT_ROOT}/gradlew" ...`.

3. **Retire redundant mise tasks and docs**
   - Delete `.config/mise/tasks/frontend/detekt.zsh`
   - Delete `.config/mise/tasks/records/detekt.zsh`
   - Remove `docs/mise/frontend-detekt.zsh.md` and `docs/mise/records-detekt.zsh.md` if present.

---

## 4. Verification Plan & Testing Checklist

- [x] `mise tasks ls | grep detekt` lists only `dev:detekt` (alias `detekt`).
- [x] `mise run detekt --help` displays `[target]` and `-f, --fix` usage documentation.
- [x] `mise run detekt records`, `mise run detekt backend`, `mise run detekt internal`, `mise run detekt tests`, `mise run detekt frontend`, and `mise run detekt` each resolve to a single `./gradlew` invocation.
- [x] `mise run detekt records --fix` passes `-Pdetekt.autoCorrect=true` without forwarding `--fix` to Gradle.

---

## 5. Bookkeeping (MANDATORY)

*All steps below are mandatory.*

- [x] Plan persisted at `.agents/plans/2026-12-07/230417_unify-detekt-mise-tasks.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
