---
sessionId: session-261201-085245-35o2
---

# Requirements

### Goal

Continue the existing repository-wide Detekt 2.0.0-alpha.7 and Temurin 21 migration from its recorded Phase 4 checkpoint; do not repeat the already-committed version, configuration, and convention-plugin phases.

### Scope

- Resolve remaining Detekt 2 findings across `records`, `backend`, `frontend`, `internal`, and `tests`, fixing source issues rather than broadly disabling migrated rules.
- Complete Android Lint `NewApi` review across the Android app and Android KMP modules, using API guards/fallbacks appropriate to each finding.
- Complete public API KDoc, Konsist, and Dokka verification; reconcile the plan registry’s catalog-builder version reference with the actual catalog.
- Run the migration’s final regression gates and, only after all gates pass and the existing working tree is reconciled, complete the planned `5.2.0` release.
- Preserve all current user changes; do not reset, overwrite, or indiscriminately stage the extensive local modifications.

### Completion Criteria

- `mise run detekt`, Android assemble/lint, Konsist, Dokka generation, and the planned build/test gates pass with no unresolved migration findings.
- The plan and registry agree on completion status and report `version-catalogs-builder` `3.1.3`.
- Release `5.2.0` and its CI workflows succeed, if release execution is authorized after the working tree is reconciled.

# Technical Design

### Current State

- Git history records Phase 1 in `f4a99b3f`, Phase 2 in `c0ea9828`, and Phase 3 in `e7c42efe`; current `main` is ahead of `origin/main`, and the working tree contains extensive tracked and untracked changes. Treat these edits as user-owned/in-progress and preserve them.
- No separate Antigravity session transcript for `4fcd9b85-a89a-4441-87df-aa16037261e4` was found in the repository; the attached plan and repository history are the available continuation context.
- The shared version catalog already declares Detekt `2.0.0-alpha.7`, Compose rules `0.6.10`, JVM toolchain `21`, and version-catalogs-builder `3.1.3` at `gradle/libs.versions.toml:29,31,42,69`. The registry description at `.agents/plans/README.md:30` still says `3.1.2`.
- `DetektConventionPlugin` applies strict shared configuration and source-set globbing at `gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/config/DetektConventionPlugin.kt:24-38`. The root Detekt task dispatches to records/backend/internal and then frontend in `.config/mise/tasks/dev/detekt.zsh:6-8`; the frontend task contains local, uncommitted project-path corrections at `.config/mise/tasks/frontend/detekt.zsh:7-44`.
- `mise run dev:konsist` invokes `:tests:architecture:test` and `:tests:standards:test` (`.config/mise/tasks/dev/konsist.zsh:6-7`); `mise run docs:generate` invokes root `:dokkaGenerateHtml` (`.config/mise/tasks/docs/generate.zsh:6`).

### Key Decisions

- Complete the established Detekt 2 and Android lint migration; do not change the selected JDK, Detekt version, or convention-plugin architecture.
- Diagnose findings individually. Use `@RequiresApi` for API-specific contracts and runtime alternatives/guards where supported Android versions must retain the functionality; do not silence `NewApi` globally.
- Run release steps only after reviewing and reconciling existing local modifications and confirming all quality gates; the current branch/worktree is not a clean release state.

### Proposed Changes

First ensure the Detekt runner visits the intended included-build project paths and that strict config validation succeeds. Use the resulting reports to remediate remaining Detekt findings across source sets. Then address Android lint findings, complete KDoc and Dokka/Konsist work, correct the README registry’s `3.1.2` reference to the catalog’s `3.1.3`, and synchronize the existing migration plan’s final status only after verification and release completion.

# Testing

### Validation Gates

- Run `mise run detekt` and verify strict Detekt configuration validation plus coverage of all intended modules/source sets.
- Run `./gradlew :frontend:apps:android:assembleDebug :frontend:apps:android:lintDebug`; inspect all `NewApi` findings, including Android KMP module reports, and verify supported-API fallback behavior.
- Run `mise run dev:konsist` and `mise run docs:generate`; resolve public KDoc, visibility, and Dokka link issues.
- Run `./gradlew buildAll`, `./gradlew :backend:service:installDist`, and `mise run test`; run `actionlint .github/workflows/*.yml` for the workflow gate.
- After local edits are reconciled and release prerequisites are met, run the established `mise run release 5.2.0` flow and verify CI/documentation/backend release workflows.

# Delivery Steps

### ✓ Step 1: Complete Detekt task coverage and configuration validation

The Detekt runner reliably reaches the intended projects and accepts the strict Detekt 2 configuration.

- Review and finish the in-progress project-path corrections in `.config/mise/tasks/frontend/detekt.zsh` without overwriting existing local edits.
- Verify root dispatch in `.config/mise/tasks/dev/detekt.zsh` covers records, backend, internal, and frontend, and that project task selectors resolve in the composite build.
- Run `mise run detekt` to identify config errors and establish the remaining findings across the included builds.

### ✓ Step 2: Remediate repository-wide Detekt 2 findings

Detekt 2 findings are resolved across all included Kotlin modules without weakening the shared ruleset.

- Fix actionable findings in `records`, `backend`, `frontend`, `internal`, and `tests`, including test and multiplatform source sets.
- Adjust shared YAML only when a rule’s project-wide policy genuinely requires it; do not disable rules merely to suppress migration findings.
- Re-run `mise run detekt` and confirm no unresolved Detekt configuration errors or violations remain.

### ✓ Step 3: Resolve Android Lint NewApi findings

The Android app and Android KMP modules build and lint without unhandled `NewApi` findings.

- Run Android assemble and lint tasks and inspect each reported API-level use in the Android app and KMP Android source sets.
- Add `@RequiresApi` to declarations whose contract is API-specific and runtime guards or compatible fallbacks where lower supported API levels must continue working.
- Re-run Android assemble/lint and confirm no `NewApi` errors remain.

### ✓ Step 4: Complete KDoc, Konsist, and Dokka integration

Public API documentation and architecture checks pass, and the migration registry reflects the actual dependency version.

- Add or repair complete KDoc for changed public declarations and resolve stale Detekt references or Dokka links found in the migration scope.
- Run `mise run dev:konsist` and `mise run docs:generate`; fix violations and unresolved documentation links exposed by those gates.
- Update `.agents/plans/README.md` from version-catalogs-builder `3.1.2` to the actual catalog value `3.1.3`.

### * Step 5: Run release gates and close migration bookkeeping

The verified migration is recorded as complete and the planned `5.2.0` release succeeds, once the working tree is safe to release.

- Reconcile and preserve all pre-existing tracked and untracked user changes before any release operation; do not treat the currently dirty tree as release-ready.
- Run `./gradlew buildAll`, `./gradlew :backend:service:installDist`, `mise run test`, and `actionlint .github/workflows/*.yml`.
- When release prerequisites are satisfied, run `mise run release 5.2.0` and verify the resulting documentation/backend CI workflows.
- Mark the existing migration plan and registry `Completed` only after the release gates succeed.
