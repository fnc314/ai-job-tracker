# Implementation Plan: Fix Medium Security Alerts (Batch 1)

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (Low)  
**Session:** dd24c906-e6ef-4870-96d0-40d67645c1eb  

---

## 1. Executive Summary & Goals

Resolve the 3 selected **MEDIUM** GitHub security alerts:

1. `actions/missing-workflow-permissions` in `.github/workflows/mise-docs-all.yml`
2. `CVE-2025-48924` (`org.apache.commons:commons-lang3` `< 3.18.0`)
3. `CVE-2020-13956` (`org.apache.httpcomponents:httpclient` `< 4.5.13`)

---

## 2. What is a Gradle Dependency Constraint?

A **Gradle dependency constraint** (`dependencies { constraints { ... } }`) sets a minimum/preferred version for a transitive dependency **without adding that dependency to modules that don't already use it**.

```kotlin
dependencies {
  constraints {
    implementation(vulnerabilities.commons.lang3) {
      because("CVE-2025-48924: prevent uncontrolled recursion")
    }
  }
}
```

- If a module already pulls `commons-lang3` transitively at `3.14.0`, Gradle upgrades it to `3.18.0`.
- If a module does not use `commons-lang3`, nothing is added.
- We always prefer **upgrading the parent dependency** first when a newer parent version already ships the patched transitive; when a constraint is needed, it is declared in a dedicated `gradle/vulnerabilities.versions.toml` catalog wired through `settings.gradle.kts` / `versionCatalogsBuilder` (and `CatalogSource.VULNERABILITIES` in `CatalogTypes.kt`), never as hardcoded coordinate strings.

---

## 3. Proposed Changes & Implementation Steps

1. **`.github/workflows/mise-docs-all.yml` (`actions/missing-workflow-permissions`)**
   - The workflow only runs `actions/checkout@v7` and `mise run docs:all` (no git push or release).
   - Add top-level `permissions:` block:

     ```yaml
     permissions:
       contents: read
     ```

2. **Trace & resolve `org.apache.commons:commons-lang3` (`CVE-2025-48924`, `>= 3.18.0`)**
   - `:backend:service:runtimeClasspath` does not pull `commons-lang3`.
   - Run `dependencyInsight` across `frontend`, `internal`, `tests`, and `gradle/tools` to identify the parent dependency pulling `< 3.18.0`.
   - Upgrade the parent dependency in `gradle/libs.versions.toml` if a patched version is available; otherwise add a `dependencies.constraints` entry for `org.apache.commons:commons-lang3:3.18.0`.

3. **Trace & resolve `org.apache.httpcomponents:httpclient` (`CVE-2020-13956`, `>= 4.5.13`)**
   - `:backend:service:runtimeClasspath` already resolves `4.5.14` (via `firebase-admin:9.12.0` → `google-api-client:2.9.2`).
   - Run `dependencyInsight` across `frontend`, `internal`, `tests`, and `gradle/tools` to identify which module/parent still pulls `< 4.5.13`.
   - Upgrade the parent dependency if possible; otherwise add a `dependencies.constraints` entry for `org.apache.httpcomponents:httpclient:4.5.14`.

---

## 4. Verification Plan & Testing Checklist

- [x] `./gradlew help --quiet` succeeds across root and all included builds.
- [x] `dependencyInsight` confirms `commons-lang3 >= 3.18.0` and `httpclient >= 4.5.13` wherever present.
- [x] `mise run detekt` passes with 0 issues.

---

## 5. Bookkeeping (MANDATORY)

*All steps below are mandatory.*

- [x] Plan persisted at `.agents/plans/2026-12-08/011747_fix-medium-security-alerts-batch-1.md`
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
