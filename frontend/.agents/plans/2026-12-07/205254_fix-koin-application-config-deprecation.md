# Implementation Plan: Fix Koin Application Config Deprecation

**Status:** Completed  
**Date:** 2026-12-07  
**Target:** frontend  
**Harness:** Junie  
**Model:** <UNRECORDED>  
**Session:** <UNRECORDED>  

---

### Overview & Goals

Implement the root-only repository settings conversion specified by `.agents/plans/2026-12-07/143140_settings-repositories-plugin.md`: centralize default repository policy and the type-safe project accessor feature preview in the reusable `gradle/tools/plugins-settings` settings plugin, then apply it from root `settings.gradle.kts`.

### Scope

- Implement the plan's `RepositorySettingsPlugin` in `gradle/tools/plugins-settings` and register it as `dev.fnc314.aijobtracker.gradletools.settings.repositories`.
- Preserve the plan's Google repository group filters, Maven Central, Gradle Plugin Portal, and `RepositoriesMode.PREFER_SETTINGS` behavior.
- Apply the plugin in the root settings build and remove only the duplicated root configuration covered by the plan.
- Keep this task bounded to the selected root-only plan; do not extend application to workspace settings builds or remove unrelated `subsystem` references.
- Do not commit, push, or perform a release; those bookkeeping actions are outside the requested implementation.

### Functional Requirements

- The settings plugin enables `TYPESAFE_PROJECT_ACCESSORS`, configures plugin-management and dependency-resolution repositories, and sets dependency repositories to `PREFER_SETTINGS`.
- The plugin marker and ABI dump expose the implementation consistently with existing `plugins-settings` conventions.
- Root settings resolves and applies the plugin without retaining duplicate feature-preview or dependency repository setup.

# Technical Design

### Current Implementation

The requested canonical plan is `.agents/plans/2026-12-07/143140_settings-repositories-plugin.md`. It specifies the root-only conversion from `root.init.gradle.kts`, including plugin marker registration, ABI validation, and root settings application. The artifact is marked `Completed`; inspect the current repository state before deciding which listed changes remain necessary, and do not rewrite the canonical artifact.

### Key Decisions

Follow the referenced artifact's explicit repository filters and plugin ID. Preserve bootstrap `pluginManagement.repositories` in root settings only where needed to resolve included builds and the existing settings plugins. Avoid expanding the migration to independent workspace/tooling settings builds.

### Proposed Changes

Compare the current implementation with the canonical plan. Fill only missing pieces in the settings plugin source, Gradle plugin registration, generated API dump, and root `settings.gradle.kts`; preserve unrelated working-tree changes and existing configuration behavior.

# Testing

### Validation Approach

Run the plan's plugin-build checks and root settings evaluation. Review output for configuration failures and run `git diff --check`.

### Key Scenarios

- `./gradlew -p gradle/tools/plugins-settings check` passes, including ABI validation.
- `./gradlew help --quiet` succeeds from the root and evaluates type-safe project accessors.
- Root repository policy matches the plan, with no duplicate inline dependency repository block.

# Delivery Steps

### ✓ Step 1: Inspect the existing root settings integration

Compare the current plugin source, plugin marker/ABI registration, and root settings against the selected canonical plan; identify only the remaining gaps.

- Preserve unrelated existing working-tree changes.
- Keep the requested boundary root-only.

### ✓ Step 2: Complete the settings plugin and registration

Implement any missing reusable repository settings behavior, Gradle plugin registration, and ABI declaration described by the canonical plan.

- Keep the `google` group filters, `mavenCentral()`, `gradlePluginPortal()`, and `PREFER_SETTINGS` policy intact.
- Enable `TYPESAFE_PROJECT_ACCESSORS` from the plugin.

### ✓ Step 3: Wire the plugin into root settings

Apply the settings plugin from root `settings.gradle.kts` and remove only configuration made redundant by the plugin.

- Retain required bootstrap plugin repositories for settings plugin resolution and included builds.
- Do not migrate other settings builds or remove unrelated subsystem plugin references.

### ✓ Step 4: Run the specified Gradle validation

Run the plugin checks and root settings evaluation from the canonical plan, then review the diff for scope and whitespace issues.
