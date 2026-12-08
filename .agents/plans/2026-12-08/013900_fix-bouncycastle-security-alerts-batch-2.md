# Implementation Plan: Fix Bouncy Castle Security Alerts (Batch 2)

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** gemini-4-neon  
**Session:** dd24c906-e6ef-4870-96d0-40d67645c1eb  

---

## 1. Executive Summary & Goals

Resolve 6 Dependabot security alerts (`CRITICAL`, `HIGH`, `MEDIUM`) for Bouncy Castle (`org.bouncycastle:bcprov-jdk18on` and `org.bouncycastle:bcpkix-jdk18on`) reported against `settings.gradle.kts`:

- **CRITICAL** `CVE-2026-8763` (`dep-12`, `org.bouncycastle:bcprov-jdk18on`)
- **CRITICAL** `CVE-2025-14813` (`dep-11`, `org.bouncycastle:bcprov-jdk18on`)
- **HIGH** `CVE-2026-5598` (`dep-19`, `org.bouncycastle:bcprov-jdk18on`)
- **HIGH** `CVE-2026-13506` (`dep-13`, `org.bouncycastle:bcprov-jdk18on`)
- **MEDIUM** `CVE-2026-5588` (`dep-9`, `org.bouncycastle:bcpkix-jdk18on`)
- **MEDIUM** `CVE-2026-0636` (`dep-20`, `org.bouncycastle:bcprov-jdk18on`)

`dependencyInsight` on `gradle/tools/plugins-projects` confirms `bcprov-jdk18on:1.80.2` (and `bcpkix-jdk18on`) is pulled in transitively by `com.android.tools.build:gradle:9.5.3` on `plugins-projects`'s `runtimeClasspath`. Adding constraints in `gradle/vulnerabilities.versions.toml`, `CatalogTypes.VulnerabilitiesLibraries`, and `gradle/tools/plugins-projects/build.gradle.kts` upgrades both Bouncy Castle artifacts to `1.85` (and also applies `commons-lang3` and `httpclient` constraints to `plugins-projects`'s classpath).

## 2. Architecture & Design Principles

- **Centralized Security Catalog:** All vulnerability-driven dependency constraints live in `gradle/vulnerabilities.versions.toml`, keeping `gradle/libs.versions.toml` clean of transitive-only overrides.
- **Dual Enforcement:** `CatalogTypes.VulnerabilitiesLibraries` propagates constraints to all Kotlin subprojects via `KotlinConfigConventionPlugin`, while `gradle/tools/plugins-projects/build.gradle.kts` enforces them on the included build-logic classpath itself.

## 3. Proposed Changes & Implementation Steps

1. **`gradle/vulnerabilities.versions.toml`**: Add `bouncycastle = "1.85"` and library entries `bcprov-jdk18on` and `bcpkix-jdk18on`.
2. **`CatalogTypes.kt`**: Add `BCPROV_JDK18ON` and `BCPKIX_JDK18ON` to `CatalogTypes.VulnerabilitiesLibraries`.
3. **`gradle/tools/plugins-projects/build.gradle.kts`**: Add a `constraints { ... }` block inside `dependencies { ... }` for `vulnerabilities.bcprov.jdk18on`, `vulnerabilities.bcpkix.jdk18on`, `vulnerabilities.commons.lang3`, and `vulnerabilities.httpclient`.

## 4. Verification Plan & Testing Checklist

- `./gradlew -p gradle/tools/plugins-projects dependencyInsight --dependency bcprov-jdk18on --configuration runtimeClasspath --quiet` resolves to `1.85`.
- `./gradlew -p gradle/tools/plugins-projects dependencyInsight --dependency bcpkix-jdk18on --configuration runtimeClasspath --quiet` resolves to `1.85`.
- `./gradlew help --quiet && mise run detekt` succeeds.

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-08/013900_fix-bouncycastle-security-alerts-batch-2.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
