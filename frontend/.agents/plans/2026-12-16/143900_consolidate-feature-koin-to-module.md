# Implementation Plan: Consolidate Feature Koin DI into `frontend:features:*:module`

**Status:** Completed  
**Date:** 2026-12-16  
**Target:** `frontend/features`  
**Harness:** Antigravity  
**Model:** Gemini 4 Hydrogen (Low)  
**Session:** d78d80cd-2732-4e3a-9ed7-9bae14762979  

---

## 1. Architectural Verification

**Verdict: Valid — and a significant architectural improvement.**

Currently, all 12 active features in `frontend/features/` spread Koin across all 4 submodules:

- `*:domain` applies `tools.plugins.projects.dependencies.koin` (+ `libs.koin.core`) and defines `di/*DomainModule.kt`.
- `*:data` applies `tools.plugins.projects.dependencies.di` (an alias for `KoinDependenciesConventionPlugin`) and defines `di/*DataModule.kt`.
- `*:ui` applies `tools.plugins.projects.dependencies.di`, defines `di/*UiModule.kt`, and has **41** `koinViewModel()` / `koinInject()` call sites (mostly default parameters on `*Screen(...)` composables).
- `*:module` only aggregates `includes(dataModule, domainModule, uiModule)`.

Consolidating Koin exclusively into `frontend:features:*:module` is 100% feasible and clean:

1. **`*:domain` (Pure Kotlin, zero Koin):** Exposes domain models, repository interfaces, and use cases.
2. **`*:data` (Pure data layer, zero Koin):** Keeps `*Impl` classes `internal` in `impl/` packages (preserving existing Konsist rules) and exposes **public factory functions** returning the `*:domain` interface (e.g., `public fun createCompanyDetailsRepository(...): CompanyDetailsRepository = CompanyDetailsRepositoryImpl(...)`).
3. **`*:ui` (Pure Compose UI, zero Koin):** Removes `= koinViewModel()` / `= koinInject()` default parameters from `*Screen(...)` composables so every screen accepts its `ViewModel` and callbacks explicitly. Removes `di/*UiModule.kt`.
4. **`*:module` (Single Koin composition root per feature):** Applies `tools.plugins.projects.dependencies.koin`, `tools.plugins.projects.compose`, `tools.plugins.projects.dependencies.compose`, and `tools.plugins.projects.dependencies.navigation`. Wires repositories (via `*:data` factories), use cases, `viewModel { ... }`, and `navigation<...Route> { ... }` (resolving `koinViewModel()` / `koinInject()` at the navigation boundary and passing them into `*Screen(...)`).

```mermaid
flowchart TD
    subgraph Feature ["frontend:features:<name>"]
        M[":module\n(ONLY module with Koin + Compose Nav3)"]
        D[":domain\n(Pure Kotlin interfaces & use cases)"]
        DA[":data\n(internal *Impl + public factory functions)"]
        U[":ui\n(Pure Compose screens & ViewModels, no Koin)"]
    end
    M --> U
    M --> D
    M --> DA
    DA --> D
    U --> D
```

> [!IMPORTANT]
> **Compose Compiler in `*:module`:** Because `navigation<...Route> { ... }` lambdas in Koin Navigation 3 are `@Composable`, `*:module/build.gradle.kts` will need `alias(tools.plugins.projects.compose)` and `alias(tools.plugins.projects.dependencies.compose)` alongside `tools.plugins.projects.dependencies.koin` and `tools.plugins.projects.dependencies.navigation`.

---

## 2. Target Pattern (Before vs. After)

### `*:data` — Public Factory Function (no Koin)

```kotlin
/** Creates a [CompanyDetailsRepository] backed by [CompanyDetailsRepositoryImpl]. */
public fun createCompanyDetailsRepository(
  remoteDataSource: CompanyDetailsRemoteDataSource,
): CompanyDetailsRepository = CompanyDetailsRepositoryImpl(remoteDataSource)
```

### `*:ui` — Pure Composable Screen (no Koin)

```kotlin
// Before:
public fun CompanyDetailsScreen(
  companyId: String,
  viewModel: CompanyDetailsViewModel = koinViewModel(),
  ...
)

// After:
public fun CompanyDetailsScreen(
  companyId: String,
  viewModel: CompanyDetailsViewModel,
  ...
)
```

### `*:module` — Single Koin Composition Root

```kotlin
@OptIn(KoinExperimentalAPI::class)
public val companyDetailsModule: Module = module {
  single<CompanyDetailsRepository> { createCompanyDetailsRepository(get()) }
  factory { LoadCompanyDetailsUseCase(get()) }
  viewModel { CompanyDetailsViewModel(get()) }
  navigation<JobApplicationCompanyDetailsRoute> { key ->
    val navigator = LocalAppNavigator.current
    val fileOpener = koinInject<PlatformFileOpener>()
    val viewModel = koinViewModel<CompanyDetailsViewModel>()
    CompanyDetailsScreen(
      companyId = key.companyId,
      viewModel = viewModel,
      onNavigateBack = navigator::popBackStack,
      onNavigateToApplication = { id -> navigator.navigateToApplicationDetails(ApplicationId(id)) },
      onOpenUrl = { url -> fileOpener.openUrl(url) },
    )
  }
}
```

---

## 3. Queued Junie CLI Migration Batches

All 12 active features in `frontend/features/` are partitioned into 4 independent batches of 3 features each, followed by a final architectural guardrail & verification batch:

### Batch 1 — Core Lists & Details

- `frontend/features/company-details`
- `frontend/features/companies-list`
- `frontend/features/job-applications-list`

### Batch 2 — Application Workflows

- `frontend/features/job-application-details`
- `frontend/features/add-job-application`
- `frontend/features/tracker-edits`

### Batch 3 — Discovery & AI Apply

- `frontend/features/scrape`
- `frontend/features/scrape-result`
- `frontend/features/ai-apply`

### Batch 4 — Settings, Auth & Documents

- `frontend/features/settings`
- `frontend/features/sign-in`
- `frontend/features/documents-viewer`

### Batch 5 — Konsist Guardrail & Full Verification

- Add a Konsist test in `tests/architecture/src/test/kotlin/dev/fnc314/aijobtracker/architecture/FrontendArchitectureTest.kt` asserting:
  - No Kotlin file in `frontend/features/*/{domain,data,ui}` imports `org.koin.*`.
  - No `build.gradle.kts` in `frontend/features/*/{domain,data,ui}` applies `tools.plugins.projects.dependencies.koin` or `tools.plugins.projects.dependencies.di`.
- Update `frontend/apps/*` if any app-level caller referenced `*FeatureModule` or `*UiModule` directly instead of `*Module`.

---

## 4. Verification Plan

1. **Per-batch build & test:**
   - `./gradlew :frontend:apps:core:compileCommonMainKotlinMetadata`
   - `./gradlew :frontend:apps:android:assembleDebug`
2. **Static analysis & Konsist:**
   - `MISE_JOBS=1 mise run lint` (`detekt`, no-skip `konsist` including the new Koin boundary rule, `actionlint`).
3. **Zero Koin leakage check:**
   - `rg -n "org\.koin|dependencies\.(koin|di)" frontend/features/*/{domain,data,ui}/` returns **0** matches.

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-16/143900_consolidate-feature-koin-to-module.md` (kebab-case title)
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
