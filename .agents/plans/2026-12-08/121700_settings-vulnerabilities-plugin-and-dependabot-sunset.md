# Implementation Plan: Independent `.vulnerabilities` Settings Plugin & Dependabot Sunset Automation

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** gemini-4-neon  
**Session:** dd24c906-e6ef-4870-96d0-40d67645c1eb  

---

## 1. Executive Summary & Goals

Resolve the remaining **15 open Dependabot alerts** on `settings.gradle.kts` (`httpclient`, `commons-lang3`, `bcprov-jdk18on`, `bcpkix-jdk18on`, `jackson-core`, `jackson-databind`, `opentelemetry-api`, `guava`) by introducing an independent `Settings` plugin (`dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities`), while pairing it with `.github/dependabot.yml` grouping and an automated sunset audit so constraints in `gradle/vulnerabilities.versions.toml` can be cleanly removed as upstream plugins catch up.

## 2. Architecture & Design Principles

- **Single Source of Truth:** `VulnerabilityConstraintsSettingsPlugin` parses `gradle/vulnerabilities.versions.toml` directly at settings evaluation time (resolving `[versions]` and `[libraries]`), requiring zero hardcoded coordinates in Kotlin.
- **Never Downgrade:** Uses `resolutionStrategy.eachDependency` to override a transitive dependency **only** when the requested version is empty or strictly older than the patched version in `gradle/vulnerabilities.versions.toml`. When an upstream plugin (e.g. AGP, Dokka, KGP) upgrades past the patched version, the override becomes a no-op.
- **Clean Removability:** Isolated in its own `settings-vulnerabilities` plugin. Once all entries in `gradle/vulnerabilities.versions.toml` are retired, removing the plugin ID from `settings.gradle.kts` files uninstalls the layer cleanly.

## 3. Proposed Changes & Implementation Steps

1. **[NEW] `gradle/tools/plugins-settings/src/main/kotlin/dev/fnc314/aijobtracker/gradletools/settings/VulnerabilityConstraintsSettingsPlugin.kt`**
   - Implements `Plugin<Settings>`.
   - Parses `gradle/vulnerabilities.versions.toml` from `target.rootDir` (walking up if in a subsystem `settings.gradle.kts`).
   - Applies `resolutionStrategy.eachDependency` to `target.buildscript.configurations` (covering `settings.gradle.kts` plugins) and `target.gradle.beforeProject { proj -> proj.buildscript.configurations ... }` (covering every subproject's `plugins {}` / `buildscript` classpath).
2. **[MODIFY] `gradle/tools/plugins-settings/build.gradle.kts`**
   - Register `settings-vulnerabilities` with ID `dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities`.
3. **[MODIFY] `gradle/tools.versions.toml`**
   - Add `settings-vulnerabilities` plugin alias.
4. **[MODIFY] `settings.gradle.kts` + subsystem `settings.gradle.kts` (`backend`, `frontend`, `internal`, `records`, `tests`)**
   - Apply `id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")`.
5. **[MODIFY] `.github/dependabot.yml`**
   - Add a `gradle-plugins` group (for AGP, Kotlin, Dokka, Develocity, Foojay) so upstream plugin bumps arrive as clean weekly PRs that naturally obsolete entries in `gradle/vulnerabilities.versions.toml`.
6. **[NEW] `auditVulnerabilityConstraints` Gradle task (Kotlin, inside `VulnerabilityConstraintsSettingsPlugin`) + `.config/mise/tasks/dev/audit-vulnerabilities.zsh`**
   - Registers `auditVulnerabilityConstraints` on the root project in Kotlin, reporting which entries in `gradle/vulnerabilities.versions.toml` are still actively upgrading older transitive versions vs. unused/superseded by upstream plugins.
   - Thin `.zsh` mise task (`mise run dev:audit-vulnerabilities`) invokes `./gradlew auditVulnerabilityConstraints --quiet`.

## 4. Verification Plan & Testing Checklist

- `./gradlew help --quiet && mise run detekt` -> must succeed (`BUILD SUCCESSFUL`).
- Commit and push to `origin/main`, watch `Automatic Dependency Submission`, and verify `gh api 'repos/fnc314/ai-job-tracker/dependabot/alerts?state=open'` drops from `15` to `0`.

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-08/121700_settings-vulnerabilities-plugin-and-dependabot-sunset.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
