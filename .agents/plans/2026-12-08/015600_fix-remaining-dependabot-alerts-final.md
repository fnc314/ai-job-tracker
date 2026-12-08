# Implementation Plan: Fix Remaining Dependabot Security Alerts (Final Batch)

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** gemini-4-neon  
**Session:** dd24c906-e6ef-4870-96d0-40d67645c1eb  

---

## 1. Executive Summary & Goals

Resolve all **17 remaining open Dependabot security alerts** (`2` CRITICAL, `9` HIGH, `6` MEDIUM) reported against `manifest_path: settings.gradle.kts`, spanning **10 packages**:

| Package | Alerts | Severity | Target Patched Version | Current State |
| :--- | :--- | :--- | :--- | :--- |
| `com.fasterxml.jackson.core:jackson-core` | `dep-16`, `dep-17` | HIGH | `2.22.3` | New |
| `com.fasterxml.jackson.core:jackson-databind` | `dep-14`, `dep-15` | HIGH | `2.22.3` | New |
| `com.google.guava:guava` | `dep-21` | HIGH | `33.7.2-jre` / `33.7.2-android` | New |
| `io.opentelemetry:opentelemetry-api` | `dep-10`, `dep-18` | MEDIUM | `1.67.0` | New |
| `org.bitbucket.b_c:jose4j` | `dep-8` | HIGH | `0.9.6` | New |
| `org.jdom:jdom2` | `dep-7` | HIGH | `2.0.6.1` | New |
| `org.bouncycastle:bcprov-jdk18on` | `dep-11`, `dep-12`, `dep-13`, `dep-19`, `dep-20` | CRITICAL / HIGH / MEDIUM | `1.85` | In `vulnerabilities.versions.toml` |
| `org.bouncycastle:bcpkix-jdk18on` | `dep-9` | MEDIUM | `1.85` | In `vulnerabilities.versions.toml` |
| `org.apache.commons:commons-lang3` | `dep-6` | MEDIUM | `3.18.0` | In `vulnerabilities.versions.toml` |
| `org.apache.httpcomponents:httpclient` | `dep-5` | MEDIUM | `4.5.14` | In `vulnerabilities.versions.toml` |

## 2. Architecture & Design Principles

- **Centralized Security Catalog:** All vulnerability-driven dependency constraints live in `gradle/vulnerabilities.versions.toml`, keeping `gradle/libs.versions.toml` strictly for direct dependencies.
- **Complete Build-Logic Coverage:** Constraints must apply both to Kotlin subprojects (via `CatalogTypes.VulnerabilitiesLibraries` in `KotlinConfigConventionPlugin`) AND to every included build-logic classpath (`gradle/tools/plugins-projects`, and if any of the 10 packages appear in `plugins-docs`, `plugins-settings`, or root `buildscript` classpaths, constrain them there too).

## 3. Proposed Changes & Implementation Steps

1. **Expand `gradle/vulnerabilities.versions.toml`**:
   - Add versions and library coordinates for `jackson-core` (`2.22.3`), `jackson-databind` (`2.22.3`), `guava` (`33.7.2-jre` / `33.7.2-android` matching `dependencyInsight`), `opentelemetry-api` (`1.67.0`), `jose4j` (`0.9.6`), and `jdom2` (`2.0.6.1`).
2. **Update `CatalogTypes.VulnerabilitiesLibraries`** in `gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/catalog/CatalogTypes.kt`:
   - Add enum entries for the 6 new libraries so `KotlinConfigConventionPlugin` propagates them to all Kotlin subprojects.
3. **Update `gradle/tools/plugins-projects/build.gradle.kts`**:
   - Add all 6 new `vulnerabilities.*` entries to the `constraints { ... }` block inside `dependencies { ... }`.
4. **Audit Other Build-Logic Classpaths**:
   - Check `gradle/tools/plugins-docs/build.gradle.kts`, `gradle/tools/plugins-settings/build.gradle.kts`, and root `settings.gradle.kts` / `build.gradle.kts` with `dependencyInsight` to ensure none of the 10 packages still resolve to vulnerable versions outside `plugins-projects`.
5. **Update Status & Refresh Dashboard**:
   - Update this plan's status to `Completed` (and sync `.agents/plans/README.md`), commit, push to `origin/main`, watch `Automatic Dependency Submission`, and refresh `security-triage.html`.

## 4. Verification Plan & Testing Checklist

- Run `./gradlew -p gradle/tools/plugins-projects dependencyInsight --dependency <pkg> --configuration runtimeClasspath --quiet` for each of the 6 new packages and confirm each resolves to its patched version.
- Run `./gradlew help --quiet && mise run detekt` and confirm `BUILD SUCCESSFUL`.
- Watch `Automatic Dependency Submission` on `origin/main` and re-fetch `dependabot/alerts?state=open` via `gh api` to verify the open alert count drops.

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-08/015600_fix-remaining-dependabot-alerts-final.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
