# Implementation Plan: Detekt 2.0.0-alpha.7 Upgrade & Unified Java 21 Migration

**Status:** In Progress  
**Date:** 2026-12-01  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon (High)  
**Session:** 4fcd9b85-a89a-4441-87df-aa16037261e4  

---

## 1. Executive Summary & Goals

Unify the entire composite monorepo (`records`, `backend`, `frontend`, `internal`, `tests`, `gradle/tools`, `mise.toml`, `gradle/gradle-daemon-jvm.properties`, and GitHub Actions) on **Eclipse Temurin Java 21 LTS** sourced centrally from `gradle/libs.versions.toml`, upgrade **Detekt** from `1.23.8` to **`2.0.0-alpha.7`** (aligned with `compose-rules` **`0.6.10`**, updated type-safe `CatalogTypes.kt` lookups, and `src/*/kotlin` source globbing), adopt shared `KotlinJvmConventionPlugin` and `DetektConventionPlugin` across **all** included builds (`backend`, `records`, `frontend`, `internal`, and `tests`), upgrade to **`dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin` (`3.1.2`)** repo-wide while eliminating `gradle/init.d` / `~/.gradle/init.d` reliance via `SubsystemSettingsPlugin` and root `settings.gradle.kts`, bump all Android modules to **Java 21** `sourceCompatibility` and `targetCompatibility`, gate any Android API-level-sensitive calls flagged by Android Lint's `NewApi` check behind `@RequiresApi` / `Build.VERSION.SDK_INT` checks, verify KDoc/Dokka generation repo-wide, and document the trade-offs between major OpenJDK distributions.

> [!IMPORTANT]
> **Detekt 2.0.0-alpha.7 Breaking Changes:**
>
> - `2.0.0-alpha.7` is a pre-release (published Nov 29, 2026), built against Kotlin Gradle Plugin `2.4.21`, Gradle `9.9.3`, AGP `9.5.3`, and tested against JDK 25.
> - Coordinates migrate from `io.gitlab.arturbosch.detekt` -> **`dev.detekt`**, and `detekt-formatting` -> **`dev.detekt:detekt-rules-ktlint-wrapper`**.
> - `compose-rules` must also bump from `0.6.8` -> **`0.6.10`** (published Nov 30, 2026, explicitly targeting `detekt 2.0.0-alpha.7`).
> - **29 rules** move into a new `standard-library:` ruleset (`config/detekt/detekt-standard-library.yml`), **14 rules** are renamed/split/removed, and `build:` / `output-reports:` / `processors:` top-level sections are removed from `config/detekt/detekt-general.yml`.
> - Enabling Detekt 2.0's updated ruleset and extending `DetektConventionPlugin` repo-wide (`backend`, `internal`, `tests` in addition to `records` and `frontend`) may surface new lint findings that we will fix in source code during Phase 4 (unless you ask to disable specific newly-added rules in `config/detekt/`).

> [!NOTE]
> **Android Lint Annotation Clarification (`@RequiresApi` vs `NewApi`):**
> Android Lint's issue ID is `NewApi`, and the standard AndroidX annotation to gate API-level-specific methods/classes is **`@androidx.annotation.RequiresApi(Build.VERSION_CODES.<X>)`** (paired with runtime `if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.<X>)` guards at call sites, or `@SuppressLint("NewApi")` only when statically guaranteed safe). We will run Android Lint after bumping `jvm-toolchain = "21"` and gate every reported `NewApi` violation with proper `@RequiresApi` + `SDK_INT` checks.

### Execution & Commit Checkpoints

Work will be executed and committed in clean, isolated milestones:

- **Pre-Execution (Commit 0):** Commit and push to `main` the current uncommitted working changes (`.github/workflows/{ci,deploy-backend,mise-docs-all,pages}.yml` Node.js 24 / action upgrades + this plan & `.agents/plans/README.md`).
- **Phase 1 -> Commit 1 (Version Unification):** Commit `gradle/libs.versions.toml` (`jvm-toolchain = "21"`, `detekt = "2.0.0-alpha.7"`, `compose-rules = "0.6.10"`, `version-catalogs-builder = "3.1.2"`, updated coordinates), `mise.toml` (`java = "temurin-21"`), regenerated `gradle/gradle-daemon-jvm.properties` (`toolchainVersion=21`, Adoptium), and `.config/mise/tasks/` `-p` removal.
- **Phase 2 -> Commit 2 (Detekt Config Manipulation / Alignment / Cleanup):** Commit `config/detekt/detekt-general.yml` cleanup, new `config/detekt/detekt-standard-library.yml` (29 relocated rules), and the 14 renamed/split/removed rule updates across `config/detekt/detekt-*.yml`.
- **Phase 3 -> Commit 3 (Repo-Wide Convention & Settings Plugins):** Commit `CatalogTypes.kt`, `DetektConventionPlugin.kt` (`src/*/kotlin` globbing), new `KotlinJvmConventionPlugin.kt`, refactored `BackendServiceConventionPlugin.kt`, updated `AndroidApplicationConventionPlugin.kt`, `plugins-projects` / `plugins-settings` ABI dump updates, `version-catalogs-builder:3.1.2` + `SubsystemSettingsPlugin` / `init.d` de-pollution across root/tool/subsystem settings, and applying convention plugins across `backend`, `records`, `frontend`, `internal`, and `tests`.
- **Phase 4 -> Commit 4 (Repo-Wide Violations, `@RequiresApi` Gating, KDoc/Dokka & Completion):** Commit all Detekt `2.0.0-alpha.7` violation fixes, Android Lint `NewApi` / `@RequiresApi` gating fixes, KDoc/Dokka fixes, plan status update (`Completed` in both plan file and `.agents/plans/README.md`), and push to `origin main`.
- **Final Release (`5.2.0`):** Run `mise run release 5.2.0` (next minor after `5.1.1`), pushing `main` + `version/5.2.0` and verifying the parallel GitHub Actions release (`Release Documentation & Backend`) completes with zero deprecation warnings.

---

## 2. Architecture & Design Principles

### 2.1 Single-Source-of-Truth Toolchain & Convention Plugin Flow

```mermaid
flowchart LR
    LibsToml["gradle/libs.versions.toml\n(jvm-toolchain = 21,\ndetekt = 2.0.0-alpha.7,\ncompose-rules = 0.6.10)"]
    CatalogTypes["CatalogTypes.kt\n(Type-safe Gradle catalog lookups)"]
    KotlinJvmPlugin["KotlinJvmConventionPlugin\n(local-kotlin-jvm + Detekt + Testing)"]
    BackendPlugin["BackendServiceConventionPlugin\n(local-backend-service)"]
    KmpAndroidPlugins["KMP & Android Plugins\n(local-kotlin-multiplatform,\nlocal-android-application,\nlocal-android-kmp-library)"]
    SettingsPlugin["SubsystemSettingsPlugin & Root Settings\n(version-catalogs-builder 3.1.2,\nRepositories, PREFER_SETTINGS,\nTYPESAFE_PROJECT_ACCESSORS, local buildCache)"]
    Subsystems["All Included Builds\n(frontend, backend, records,\ninternal, tests, gradle/tools)"]
    DaemonLock["gradle/gradle-daemon-jvm.properties\n(toolchainVersion = 21, Adoptium)"]
    MiseToml["mise.toml\n(java = temurin-21)"]
    LocalCI["Root-Composite Gradle Invocation\n(./gradlew :subsystem:task — zero -p flags,\nzero ~/.gradle/init.d reliance)"]

    LibsToml --> CatalogTypes
    LibsToml --> Subsystems
    CatalogTypes --> KotlinJvmPlugin
    CatalogTypes --> BackendPlugin
    CatalogTypes --> KmpAndroidPlugins
    KotlinJvmPlugin --> BackendPlugin
    KotlinJvmPlugin --> Subsystems
    BackendPlugin --> Subsystems
    KmpAndroidPlugins --> Subsystems
    SettingsPlugin --> Subsystems
    MiseToml --> LocalCI
    DaemonLock --> LocalCI
    LocalCI --> Subsystems
```

### 2.2 JDK Distribution Comparison (Resolved: Eclipse Temurin `temurin-21`)

When selecting a JDK distribution for `mise.toml`, `gradle/gradle-daemon-jvm.properties`, local development, CI (`actions/setup-java`), and Docker (`backend/Dockerfile`), all major OpenJDK builds are **TCK-certified** and binary-compatible, differing primarily in **licensing, LTS cadence, CI/container ubiquity, and specialty extras**:

| Distribution | Maintainer | License | Free Commercial Production Use? | LTS Cadence & Support | Key Strengths / Trade-offs |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Eclipse Temurin** (`temurin-21`) | Eclipse Adoptium | GPLv2 + CPE | **Yes (always free)** | 8, 11, 17, 21, 25 | **Industry default for OSS, Android, Gradle, and GitHub Actions.** Official Docker Hub images (`eclipse-temurin:21-jre-noble`), `actions/setup-java` first-class support, consistent `mise` availability across `macos-arm64` and `linux-x64`. |
| **Oracle JDK** (`oracle-21`) | Oracle | NFTC (No-Fee Terms & Conditions) | **Temporarily** (free for ~3 yrs per LTS; paid OTN license after Sept 2026 for JDK 21) | Commercial LTS | Official reference vendor, but licensing traps on older LTS patch updates make it unsuitable for CI/OSS repos. |
| **Azul Zulu** (`zulu-21`) | Azul Systems | GPLv2 + CPE | **Yes** (Community builds) | 8, 11, 17, 21, 25 | Great Apple Silicon (`macos-arm64`) builds and optional JavaFX (`zulu-fx`) / CRaC builds; less common as default Docker/GHA base image than Temurin. |
| **Amazon Corretto** (`corretto-21`) | AWS | GPLv2 + CPE | **Yes** (long-term free) | 8, 11, 17, 21, 25 | Battle-tested at AWS scale with multi-year free security backports; slightly heavier AWS branding and not pre-cached as default in `eclipse-temurin` Docker images. |
| **Microsoft Build of OpenJDK** (`ms-21` / `microsoft`) | Microsoft | GPLv2 + CPE | **Yes** | 11, 17, 21, 25 | Strong Azure/Windows/macOS ergonomics; fewer minimal JRE Docker base variants than Temurin. |
| **BellSoft Liberica** (`liberica-21`) | BellSoft | GPLv2 + CPE | **Yes** | 8, 11, 17, 21, 25 | Offers `lite` (small container) and `full` (bundled JavaFX) variants; smaller community mindshare than Temurin. |
| **GraalVM** (`graalvm-community-21`) | Oracle / GraalVM | GPLv2 + CPE (Community) / GFTC (Oracle GraalVM) | Community: **Yes** | 17, 21, 25 | Best for AOT `native-image` binaries or polyglot workloads; unnecessary overhead for standard Gradle/Android/Ktor JVM builds. |
| **JetBrains Runtime (JBR)** | JetBrains | GPLv2 + CPE | **Yes** | IDE-aligned | Enhanced HiDPI/font rendering for Compose Desktop / IntelliJ; not meant for Cloud Run server runtimes. |

> [!TIP]
> **Aligned Decision:** Standardize on **Eclipse Temurin (`temurin-21`)** across `mise.toml`, `gradle/gradle-daemon-jvm.properties`, `backend/Dockerfile` (`eclipse-temurin:21-jre-noble`), and GitHub Actions (`distribution: 'temurin'`, `java-version: '21'`).

---

## 3. Proposed Changes & Implementation Steps

### 3.1 Phase 1 — Centralized Version Catalog, Mise Runtime & Daemon JVM Lock

#### [MODIFY] [libs.versions.toml](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/libs.versions.toml)

- Bump `jvm-toolchain` from `"17"` to **`"21"`** (single source of truth for all included builds).
- Bump `detekt` from `"1.23.8"` to **`"2.0.0-alpha.7"`**.
- Bump `compose-rules` from `"0.6.8"` to **`"0.6.10"`**.
- Add `version-catalogs-builder = "3.1.2"` under `[versions]` plus plugin/library coordinates for `dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin` so `plugins-settings` and settings files resolve it cleanly from the catalog.
- Replace `detekt-formatting` with `detekt-rules-ktlint-wrapper` and update plugin ID:

  ```toml
  detekt-rules-ktlint-wrapper = { module = "dev.detekt:detekt-rules-ktlint-wrapper", version.ref = "detekt" }
  detekt-gradle-plugin = { module = "dev.detekt:detekt-gradle-plugin", version.ref = "detekt" }
  version-catalogs-builder-gradle-plugin = { module = "dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin:dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin.gradle.plugin", version.ref = "version-catalogs-builder" }
  ...
  detekt = { id = "dev.detekt", version.ref = "detekt" }
  local-backend-service = { id = "dev.fnc314.aijobtracker.backend-service" }
  version-catalogs-builder = { id = "dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin", version.ref = "version-catalogs-builder" }
  ```

#### [MODIFY] [mise.toml](file:///Users/fnc314/Code/ai/ai-job-tracker/mise.toml)

- Change `java = "26.0.2+101"` to:

  ```toml
  java = "temurin-21"
  ```

  (Resolves cross-platform on macOS `arm64` and GitHub Actions `linux-x64` without OS-specific `+build` failures, fixing the broken `CI` and `mise docs all` workflows.)

#### 3.1.1 Gradle Daemon JVM Lock & `.properties` Audit (Zero Rogue Daemons)

Audit of every `.properties` file and Gradle invocation across the repository surfaced **two critical daemon-drift vectors**:

1. **`gradle/gradle-daemon-jvm.properties` currently pins `toolchainVersion=26`:**
   - Even with `mise.toml` set to `temurin-21`, root Gradle invocations inspect [gradle/gradle-daemon-jvm.properties](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/gradle-daemon-jvm.properties#L12) (`toolchainVersion=26`) and download/spawn a **JDK 26 daemon**, which will break Detekt or drift from `temurin-21`.
   - **Fix [MODIFY] [gradle-daemon-jvm.properties](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/gradle-daemon-jvm.properties):** Regenerate via:

     ```bash
     ./gradlew updateDaemonJvm --jvm-version=21 --jvm-vendor=adoptium
     ```

     so `toolchainVersion=21` and all platform Foojay URLs point to Eclipse Adoptium (Temurin) 21.
2. **All `.properties` files verified free of `JAVA_HOME` / `org.gradle.java.home` overrides:**
   - Audited `gradle.properties`, `frontend/gradle.properties`, `records/gradle.properties`, `local.properties`, `frontend/local.properties`, `focus.properties` files, and `gradle/wrapper/gradle-wrapper.properties`. None set `org.gradle.java.home`, `JAVA_HOME`, or `systemProp.java.version`, and no sub-build has its own `gradle/gradle-daemon-jvm.properties`.
3. **Eliminate rogue `-p <subsystem>` Gradle daemons in `.config/mise/tasks/`:**
   - Several task scripts in `.config/mise/tasks/` (`remote/deploy/service.zsh`, `tracker/companies/{audit,deduplicate,enrich,migrate-potentials,recalculate}.zsh`, `tracker/emails/backfill.zsh`) currently invoke `./gradlew -p backend ...`. Passing `-p backend` treats `backend/` as an independent root build, bypassing root `gradle/gradle-daemon-jvm.properties` and root `gradle.properties` and spawning a separate daemon.
   - **Fix [MODIFY] `.config/mise/tasks/**/*.zsh`:** Replace every `./gradlew -p backend ...` (and any other `-p <subsystem>`) with root-composite invocations (e.g. `./gradlew :backend:service:installDist`, `./gradlew :backend:service:run --args="..."`) so **every** invocation shares the single root Gradle daemon locked to Temurin 21.

---

### 3.2 Phase 2 — Detekt `2.0.0-alpha.7` YAML Config Migration (`config/detekt/`)

#### [MODIFY] [detekt-general.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-general.yml)

- Remove obsolete Detekt 1.x top-level sections (`build:`, `output-reports:`, `processors:`), retaining valid 2.0 `config:` and `console-reports:` sections (with `config.validation: true`).

#### [NEW] `config/detekt/detekt-standard-library.yml`

- Create the new `standard-library:` ruleset file containing the **29 rules migrated out of `complexity`, `performance`, `potential-bugs`, and `style`**:
  - From `complexity`: `NestedScopeFunctions`, `ReplaceSafeCallChainWithRun`
  - From `performance`: `ArrayPrimitive`, `CouldBeSequence`, `ForEachOnRange`
  - From `potential-bugs`: `DontDowncastCollectionTypes`, `DoubleMutabilityForCollection`, `IteratorHasNextCallsNextMethod`, `IteratorNotThrowingNoSuchElementException`, `MapGetWithNotNullAssertionOperator`
  - From `style`: `AlsoCouldBeApply`, `MultilineRawStringIndentation`, `RedundantHigherOrderMapUsage`, `TrimMultilineRawString`, `UnnecessaryApply`, `UnnecessaryFilter`, `UnnecessaryLet`, `UseAnyOrNoneInsteadOfFind`, `UseCheckNotNull`, `UseCheckOrError`, `UseEmptyCounterpart`, `UseIfEmptyOrIfBlank`, `UseIsNullOrEmpty`, `UseLet`, `UseOrEmpty`, `UseRequire`, `UseRequireNotNull`, `UseSumOfInsteadOfFlatMapSize`, `UselessCallOnNotNull`

#### [MODIFY] Existing `config/detekt/detekt-*.yml`

- Remove the 29 relocated rules from [detekt-complexity.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-complexity.yml), [detekt-performance.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-performance.yml), [detekt-potential-bugs.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-potential-bugs.yml), and [detekt-style.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-style.yml).
- Update the **14 renamed/split/removed rules** across [detekt-comments.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-comments.yml), [detekt-empty-blocks.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-empty-blocks.yml), [detekt-naming.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-naming.yml), and [detekt-style.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/config/detekt/detekt-style.yml):
  - `CommentOverPrivateFunction` -> `DocumentationOverPrivateFunction`
  - `CommentOverPrivateProperty` -> `DocumentationOverPrivateProperty`
  - `EmptyKtFile` -> `EmptyKotlinFile`
  - `FunctionMaxLength` / `FunctionMinLength` -> `FunctionNameMaxLength` / `FunctionNameMinLength`
  - `MayBeConst` -> `MayBeConstant`
  - `RedundantVisibilityModifierRule` -> `RedundantVisibilityModifier`
  - `SpacingBetweenPackageAndImports` -> `SpacingAfterPackageAndImports`
  - `UnnecessaryAbstractClass` -> `AbstractClassCanBeConcreteClass` + `AbstractClassCanBeInterface`
  - `UntilInsteadOfRangeTo` -> `RangeUntilInsteadOfRangeTo`
  - `UnusedImports` -> `UnusedImport`
  - `UnusedPrivateMember` -> `UnusedPrivateFunction`
  - Remove obsolete `PreferToOverPairSyntax` and `UnnecessaryAnnotationUseSiteTarget` (enable `CollapseAnnotationUseSiteTargets` as appropriate).
- Verify all property names and types pass Detekt 2.0 strict YAML config validation (`config.validation: true`).

---

### 3.3 Phase 3 — Repo-Wide Convention Plugins, `CatalogTypes.kt` & Settings/`init.d` De-Pollution

#### [MODIFY] [CatalogTypes.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/catalog/CatalogTypes.kt)

- Replace `DETEKT_FORMATTING(catalogKey = "detekt-formatting")` with:

  ```kotlin
  DETEKT_RULES_KTLINT_WRAPPER(catalogKey = "detekt-rules-ktlint-wrapper"),
  ```

- Add `LOCAL_BACKEND_SERVICE("local-backend-service")` to `CatalogTypes.Plugins`.
- Verify every `Versions`, `Libraries`, `Bundles`, and `Plugins` key in `CatalogTypes.kt` matches `gradle/libs.versions.toml`.

#### [MODIFY] [DetektConventionPlugin.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/config/DetektConventionPlugin.kt)

- Migrate import from `io.gitlab.arturbosch.detekt.extensions.DetektExtension` to **`dev.detekt.gradle.extensions.DetektExtension`**.
- Use **`src/*/kotlin` globbing** via `fileTree("src")` for `detekt.source.setFrom(...)` so every Kotlin source set (`main`, `commonMain`, `jvmMain`, `androidMain`, `jsMain`, `wasmJsMain`, `iosMain`, `webMain`, `test`, `commonTest`, `jvmTest`, etc.) is covered automatically without hardcoded directories:

  ```kotlin
  detekt.toolVersion.set(CatalogTypes.Versions.DETEKT.asString(this))
  detekt.source.setFrom(
    fileTree("src") {
      include("*/kotlin/**/*.kt", "*/kotlin/**/*.kts")
    },
  )
  detekt.config.setFrom(
    fileTree(configDir).include("detekt-*.yml"),
  )
  detekt.buildUponDefaultConfig.set(false)
  detekt.allRules.set(false)
  detekt.parallel.set(true)
  ```

- Update `detektPlugins` dependency from `DETEKT_FORMATTING` to **`CatalogTypes.Libraries.DETEKT_RULES_KTLINT_WRAPPER(this).get()`**.
- Update KDoc to reference `dev.detekt:detekt-rules-ktlint-wrapper` and use 2-space indentation.

#### [NEW] `gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/functional/KotlinJvmConventionPlugin.kt`

- Implement and register `KotlinJvmConventionPlugin` (wiring up the existing `local-kotlin-jvm` = `"dev.fnc314.aijobtracker.kotlin-jvm"` catalog plugin ID in `gradle/libs.versions.toml` and `plugins-projects/build.gradle.kts`) so **all pure-JVM modules repo-wide** share one source of truth:
  - Applies `CatalogTypes.Plugins.KOTLIN_JVM` (`org.jetbrains.kotlin.jvm`).
  - Configures `KotlinJvmProjectExtension`:
    - `jvmToolchain(CatalogTypes.Versions.JVM_TOOLCHAIN.asInt(this))`
    - `explicitApi()` (with opt-out/override support for generated Protobuf code in `records/proto` if needed)
    - `compilerOptions`: `jvmTarget` (`JVM_TOOLCHAIN`), `apiVersion` and `languageVersion` (`CatalogTypes.Versions.KOTLIN`)
  - Configures `JavaPluginExtension` `sourceCompatibility` and `targetCompatibility` from `JavaVersion.toVersion(CatalogTypes.Versions.JVM_TOOLCHAIN.asString(this))`.
  - Applies `TestingConventionPlugin` (unified JUnit/test logging) and `DetektConventionPlugin` (`dev.detekt` `2.0.0-alpha.7`), and applies `dev.fnc314.aijobtracker.gradletools.docs.leaf` when the module participates in Dokka (`records`, `backend`, `frontend`, `internal`; skipped on `tests/` or handled cleanly by `docs:generate`).

#### [MODIFY] [BackendServiceConventionPlugin.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/config/BackendServiceConventionPlugin.kt)

- Delegate JVM toolchain, compiler options, testing, Detekt, and Dokka setup to `KotlinJvmConventionPlugin` (`plugins.apply(KotlinJvmConventionPlugin::class.java)`) instead of duplicating `kotlinJvm` + hardcoded `jvmToolchain(21)`, and add the common backend dependencies (`ktor-server-core`, `ktor-server-netty`, `firebase-admin`, `kotlinx-coroutines-core`, `kotlinx-datetime`, `kotlinx-serialization-json`).

#### [MODIFY] [AndroidApplicationConventionPlugin.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/functional/AndroidApplicationConventionPlugin.kt)

- `compileOptions.configure()` (in [AndroidPluginExtensions.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/AndroidPluginExtensions.kt#L80-L94)) already sets `sourceCompatibility` and `targetCompatibility` via `CatalogTypes.Versions.JVM_TOOLCHAIN` (`21`) and enables `isCoreLibraryDesugaringEnabled = true`.
- Lock the Kotlin JVM toolchain / `jvmTarget` on the Android Application project via `CatalogTypes.Versions.JVM_TOOLCHAIN`, apply `DetektConventionPlugin` if not already covered, and remove the unused `org.gradle.api.JavaVersion` import.

#### [MODIFY] [AndroidKmpLibraryConventionPlugin.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-projects/src/main/kotlin/dev/fnc314/aijobtracker/gradle/plugins/functional/AndroidKmpLibraryConventionPlugin.kt)

- Already inherits `jvmToolchain(JVM_TOOLCHAIN)` (`21`) via `configureKotlinMultiplatformExtension()`; verify `android.compilations` / `compilerOptions.jvmTarget` resolves cleanly to `JVM_21` across all KMP Android library modules.

#### 3.3.1 Settings Plugin, `version-catalogs-builder:3.1.2` & `init.d` De-Pollution

Audit of [gradle/init.d/root.init.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/init.d/root.init.gradle.kts), root [settings.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/settings.gradle.kts), [subsystem.settings.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/settings-plugins/subsystem.settings.gradle.kts), [SubsystemSettingsPlugin.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-settings/src/main/kotlin/dev/fnc314/aijobtracker/gradletools/settings/SubsystemSettingsPlugin.kt), and the latest **`dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin` `3.1.2`** (published on Gradle Plugin Portal) showed:

- `version-catalogs-builder` (`3.1.2`) handles workspace root discovery and declarative `versionCatalogsBuilder { catalog(...) }` registration (replacing manual `resolveRoot` + `versionCatalogs.create` boilerplate across root, tool builds, and subsystems), and intentionally leaves repositories, feature previews, and `buildCache` to the host settings / `SubsystemSettingsPlugin`.
- `SubsystemSettingsPlugin` (`dev.fnc314.aijobtracker.gradletools.settings.subsystem`) **already exists** and configures `TYPESAFE_PROJECT_ACCESSORS`, `pluginManagement.repositories`, and `dependencyResolutionManagement.repositories`, while only **three** behaviors from `gradle/init.d/root.init.gradle.kts` are missing from `settings.gradle.kts` / `subsystem.settings.gradle.kts` / `SubsystemSettingsPlugin`:
  1. `gradlePluginPortal()` in `dependencyResolutionManagement.repositories` (missing from `subsystem.settings.gradle.kts` and `SubsystemSettingsPlugin`).
  2. `repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)` in `dependencyResolutionManagement` (missing from root `settings.gradle.kts`, `subsystem.settings.gradle.kts`, and `SubsystemSettingsPlugin`).
  3. Local `buildCache` configuration (`isEnabled = true`, `isPush = true`, `directory = gradle.gradleUserHomeDir.resolve("build-caches")`).
- **Concrete changes:**
  - **[MODIFY] Root [settings.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/settings.gradle.kts) & Tool Builds ([plugins-docs/settings.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-docs/settings.gradle.kts), [plugins-projects/settings.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-projects/settings.gradle.kts), [plugins-settings/settings.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-settings/settings.gradle.kts)):** Apply `dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin` at **`3.1.2`** and replace manual `versionCatalogs { create(...) }` blocks with declarative `versionCatalogsBuilder { catalog("libs"); catalog("local"); catalog("tools") }` (plus `catalog("docsLibs", file("gradle/docsLibs.versions.toml"))` in `plugins-docs`, and `catalog("local"); catalog("tools")` in root `settings.gradle.kts`). Add `repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)` and `buildCache { local { ... } }` in root `settings.gradle.kts`.
  - **[MODIFY] [plugins-settings/build.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-settings/build.gradle.kts), [SubsystemSettingsPlugin.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/plugins-settings/src/main/kotlin/dev/fnc314/aijobtracker/gradletools/settings/SubsystemSettingsPlugin.kt) & [subsystem.settings.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/tools/settings-plugins/subsystem.settings.gradle.kts):** Have `SubsystemSettingsPlugin` depend on and apply `version-catalogs-builder` (`3.1.2`) for root discovery + catalog registration (removing hand-rolled `resolveRoot` and `versionCatalogs.create`), add `gradlePluginPortal()` to `dependencyResolutionManagement.repositories`, set `repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)` (so KMP Node/Yarn/Wasm repositories created by Kotlin plugins still work cleanly), and configure `buildCache { local { ... } }`.
  - **[MODIFY] [pages.yml](file:///Users/fnc314/Code/ai/ai-job-tracker/.github/workflows/pages.yml) & [DELETE] [root.init.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/gradle/init.d/root.init.gradle.kts):** Remove the `cp gradle/init.d/root.init.gradle.kts "${HOME}/.gradle/init.d/"` step in `pages.yml` and retire `gradle/init.d/root.init.gradle.kts` (also eliminating its noisy `logger.error("Settings Dir ...")` output).
  - Verify with an **isolated `GRADLE_USER_HOME` clean-clone test** (zero `init.d` scripts) so fresh clones behave identically regardless of `~/.gradle/init.d`.

#### 3.3.2 Repo-Wide Convention Plugin Adoption Across All Included Builds

| Included Build / Modules | Current Setup | Planned Convention Plugin Adoption |
| :--- | :--- | :--- |
| **`records/build.gradle.kts` + `records/{parser,proto}`** | Hardcoded `JavaVersion.VERSION_17`, manual `io.gitlab.arturbosch.detekt` wiring, duplicated `jvmToolchain`/`jvmTarget` | Adopt `libs.plugins.local.kotlin.jvm` in `records/parser` and `records/proto`; remove duplicated Detekt & hardcoded `VERSION_17` blocks from [records/build.gradle.kts](file:///Users/fnc314/Code/ai/ai-job-tracker/records/build.gradle.kts) (keeping `maven-publish` cleanly). |
| **`backend/*` (9 library modules + `oauth`)** | 8 modules duplicate `jvmToolchain` + `JvmTarget` + `KotlinVersion`; `oauth` hardcodes `jvmToolchain(21)`; none apply Detekt | Adopt `libs.plugins.local.kotlin.jvm` across all 9 (`ai:client`, `artifact-compilation`, `company-metadata-enrichment`, `email-classification`, `event-chain`, `job-post-ranking`, `job-post-scraping`, `oauth`, `tracker-conventions`) and eliminate duplicated toolchain boilerplate. |
| **`backend/service`** | Hardcodes `jvmToolchain(21)` and manually declares Ktor/Firebase/Kotlinx deps | Adopt `libs.plugins.local.backend.service` (which delegates to `KotlinJvmConventionPlugin` and wires shared backend dependencies). |
| **`frontend/apps/{cli,terminal,desktop}`** | Raw `libs.plugins.kotlinJvm` with no explicit `jvmToolchain` | Adopt `libs.plugins.local.kotlin.jvm` (unifies toolchain, `JvmTarget`, testing, and Detekt with the rest of `frontend`). |
| **`internal/apps/terminal/roadmap`** | Raw `libs.plugins.kotlinJvm` with no explicit `jvmToolchain` | Adopt `libs.plugins.local.kotlin.jvm`. |
| **`tests/{common,architecture,standards}`** | Raw `libs.plugins.kotlinJvm` + repeated `jvmToolchain(...)` | Adopt `libs.plugins.local.kotlin.jvm` (with Dokka leaf disabled/skipped if `tests` is excluded from `docs:generate`). |
| **`gradle/tools/plugins-{projects,docs,settings}`** | Already reads `libs.versions.jvm.toolchain` and `libs.versions.kotlin` directly (cannot self-apply `plugins-projects`) | Keep reading `libs.versions.jvm.toolchain` (`21`); update `plugins-projects` and `plugins-settings` ABI dumps in `gradle/tools/plugins-*/api/`. |

- Also update [.config/mise/tasks/dev/detekt.zsh](file:///Users/fnc314/Code/ai/ai-job-tracker/.config/mise/tasks/dev/detekt.zsh) and [.config/mise/tasks/frontend/detekt.zsh](file:///Users/fnc314/Code/ai/ai-job-tracker/.config/mise/tasks/frontend/detekt.zsh) so `mise run detekt` runs Detekt across `records`, `backend`, `frontend` (including JVM apps), and `internal`.

---

### 3.4 Phase 4 — Repo-Wide Lint Violations, Android `@RequiresApi` Gating & KDoc/Dokka Audit

#### 3.4.1 Android Lint `NewApi` & `@RequiresApi` Gating

- With `jvm-toolchain = "21"`, `compileSdk = 37`, `minSdk = 24`, and `isCoreLibraryDesugaringEnabled = true` (`desugar_jdk_libs = 2.1.5`), run Android Lint across `:frontend:apps:android` and all Android KMP library modules.
- Inspect every `NewApi` finding (including any Java 21 stdlib APIs like `SequencedCollection` / `List.reversed()` / `removeFirst()` / `removeLast()` on `ArrayList` or platform APIs on `android.*`).
- Gate any flagged logic cleanly with `@RequiresApi(Build.VERSION_CODES.<X>)` and runtime `if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.<X>)` fallbacks (or Kotlin stdlib equivalents where appropriate, e.g., avoiding `java.util.List.removeFirst()` JDK 21 dispatch issues on Android < API 35).
- Verify existing `SDK_INT` checks in [JobTrackerFirebaseMessagingService.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/apps/android/src/main/kotlin/dev/fnc314/aijobtracker/frontend/app/android/JobTrackerFirebaseMessagingService.kt), [PlatformFileSaver.android.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/core/data/src/androidMain/kotlin/dev/fnc314/aijobtracker/frontend/core/data/platform/PlatformFileSaver.android.kt), [NotificationPermissionRequester.android.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/settings/ui/src/androidMain/kotlin/dev/fnc314/aijobtracker/frontend/features/settings/ui/NotificationPermissionRequester.android.kt), [PermissionNotificationControl.android.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/settings/ui/src/androidMain/kotlin/dev/fnc314/aijobtracker/frontend/features/settings/ui/PermissionNotificationControl.android.kt), and [PlatformAppSettingsOpener.android.kt](file:///Users/fnc314/Code/ai/ai-job-tracker/frontend/features/settings/ui/src/androidMain/kotlin/dev/fnc314/aijobtracker/frontend/features/settings/ui/PlatformAppSettingsOpener.android.kt) pass Android Lint cleanly without warnings.

#### 3.4.2 Repo-Wide Detekt 2.0 Violation Remediation & Thorough KDoc/Dokka Audit

1. Run `mise run detekt` across all included builds (`records`, `backend`, `frontend`, `internal`, `tests`) and fix all newly surfaced Detekt `2.0.0-alpha.7` findings cleanly in source code.
2. Author complete, accurate KDocs on every new/modified public declaration (`KotlinJvmConventionPlugin`, `DetektConventionPlugin`, `BackendServiceConventionPlugin`, `AndroidApplicationConventionPlugin`, `SubsystemSettingsPlugin`, and any Android `@RequiresApi` helper functions/classes).
3. Scan all KDoc comments across `gradle/tools/`, `backend/`, `records/`, `frontend/`, `internal/`, and `tests/` for stale references (`io.gitlab.arturbosch.detekt`, `detekt-formatting`, `JVM 17`, `JavaVersion.VERSION_17`) or broken `[Symbol]` links that cause Dokka unresolved-link errors/warnings.
4. Update `gradle/tools/plugins-projects/api/` and `gradle/tools/plugins-settings/api/` reference dumps via Gradle ABI validation.
5. Run `mise run docs:generate` and `mise run dev:konsist` as mandatory verification gates.

---

## 4. Verification Plan & Testing Checklist

1. **Mise & Gradle daemon JVM verification (single Temurin 21 daemon):**

   ```bash
   mise install && java -version
   ./gradlew --status
   ```

   Confirm Temurin 21 is active and `./gradlew --status` shows daemons running strictly on Java 21 (zero JDK 26 / rogue daemons).
2. **Clean-clone verification without `~/.gradle/init.d`:**

   ```bash
   GRADLE_USER_HOME=$(mktemp -d) ./gradlew :records:parser:test --no-daemon
   ```

   Confirm the build resolves repositories, catalogs, and type-safe project accessors cleanly with zero `init.d` scripts.
3. **No `-p` subsystem invocations or hardcoded Java literals:**

   ```bash
   git grep -- "gradlew.*-p " .config/mise/tasks/
   git grep -E "VERSION_17|JVM_17|jvmToolchain\(17\)|jvmToolchain\(21\)" -- "*.kts" "*.kt"
   ```

   Confirm zero matches in build scripts, convention plugins, and mise tasks.
4. **Detekt `2.0.0-alpha.7` repo-wide validation:**

   ```bash
   mise run detekt
   ```

   Confirm zero config validation errors and zero rule violations across `records`, `backend`, `frontend`, `internal`, and `tests`.
5. **Konsist & Dokka KDoc verification:**

   ```bash
   mise run dev:konsist
   mise run docs:generate
   ```

   Confirm all KDoc, visibility, convention rules, and full multi-build Dokka HTML generation succeed cleanly.
6. **Full monorepo build & unit test suite:**

   ```bash
   ./gradlew buildAll
   ./gradlew :backend:service:installDist
   mise run test
   ```

7. **Android build & Android Lint (`NewApi` verification):**

   ```bash
   ./gradlew :frontend:apps:android:assembleDebug :frontend:apps:android:lintDebug
   ```

   Confirm zero `NewApi` errors across Android app and KMP library targets.
8. **Workflow lint:**

   ```bash
   actionlint .github/workflows/*.yml
   ```

9. **Post-push CI & release check:** Confirm `CI` and `mise docs all` GitHub Actions workflows install `temurin-21` cleanly on `ubuntu-latest` without `no metadata found` errors, and confirm the `version/5.2.0` release run (`Release Documentation & Backend`) succeeds in parallel (Docs/Pages + Cloud Run backend) with zero deprecation warnings.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-01/192000_detekt-2-and-unified-java-21-migration.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] **Pre-Execution Commit 0:** Commit and push existing `.github/workflows/*.yml` changes + plan docs to `main`
- [x] **Phase 1 Commit 1:** Commit version unification (`libs.versions.toml`, `mise.toml`, `gradle-daemon-jvm.properties`, `.config/mise/tasks/` `-p` removal)
- [x] **Phase 2 Commit 2:** Commit Detekt `2.0.0-alpha.7` `config/detekt/` alignment & cleanup (`c0ea9828`)
- [x] **Phase 3 Commit 3:** Commit repo-wide convention & settings plugins (`CatalogTypes.kt`, `KotlinJvmConventionPlugin`, `DetektConventionPlugin`, `BackendServiceConventionPlugin`, `version-catalogs-builder:3.1.3` targeting JVM 17 + `SubsystemSettingsPlugin`/`init.d` cleanup, and included-build adoption)
- [ ] **Phase 4 Commit 4:** Commit repo-wide violation fixes, `@RequiresApi` gating, KDoc/Dokka fixes, mark plan `Completed`, and push `git push origin main`
- [ ] **Final Release:** Run `mise run release 5.2.0` and verify `version/5.2.0` parallel release (Pages + Cloud Run backend)
