# Implementation Plan: Force Refresh Data Synchronization from Firebase to Room

**Status:** Completed  
**Date:** 2026-11-09  
**Target:** `frontend`  
**Harness:** Junie  
**Model:** Not recorded in the source plan  
**Session:** session-261109-010258-1hn2  

---

## 1. Executive Summary & Goals

Implement a user-triggered refresh for the `job-applications-list` feature. When the user requests refresh, fetch the complete application list from Firebase/Firestore rather than returning a populated local cache, replace stale Room and in-memory records with the fetched data, and render the refreshed list while correctly ending the refreshing state.

The normal load remains cache-first. Force refresh is explicit and must not introduce background polling, push notifications, or changes outside the `job-applications-list` feature.

## 2. Architecture & Design Principles

- Carry `forceRefresh` from `LoadAllJobApplicationsUseCase.Params` through `LoadAllJobApplicationsUseCaseImpl` to `JobApplicationsListRepository`.
- For a forced refresh, bypass the cache-first return, fetch remote applications, then clear and replace local Room and memory-cache contents so records deleted remotely do not remain locally.
- Preserve existing data or propagate the remote error according to the feature's error-handling behavior if the forced remote fetch fails; do not clear the local cache before a successful fetch is available.
- Keep the refresh intent in the ViewModel's unidirectional state flow: show `isRefreshing`, load fresh results, reapply filter/sort rules, and reset `isRefreshing` after completion.
- Keep implementation scoped to `features/job-applications-list`, its tests, and its README.

```mermaid
graph TD
    UI[JobApplicationsListScreen / ViewModel] -->|JobApplicationsListUiIntent.Refresh| UC[LoadAllJobApplicationsUseCase]
    UC -->|invoke forceRefresh = true| Repo[JobApplicationsListRepositoryImpl]
    Repo -->|Fetch remote records| RemoteDS[RemoteJobApplicationsListDataSourceImpl]
    RemoteDS --> Firestore[(Firebase / Firestore)]
    Repo -->|Clear and replace after successful fetch| LocalDS[LocalJobApplicationsListDataSourceImpl]
    LocalDS -->|deleteAll and insertAll| DAO[JobApplicationDao]
    DAO --> Room[(SQLite database)]
    LocalDS --> Memory[In-memory cache]
    Repo -->|Return refreshed domain models| UC
    UC --> UI
```

## 3. Proposed Changes & Implementation Steps

1. **Propagate force refresh through repository and use case.** Add `forceRefresh: Boolean = false` to the repository contract, preserve cache-first behavior for ordinary loads, and have the use case pass through `params.forceRefresh`. On forced loads, fetch remote data and use the cache-replacement operation; retain cached data or propagate the failure on remote errors according to established error handling.
2. **Replace local cache atomically in effect.** Add `clearAndSaveJobApplications(applications)` to the local data-source contract and implementation. Clear the in-memory cache and replace Room data by deleting old rows and inserting the fresh entities; ensure stale records absent from the remote response are removed.
3. **Connect UI refresh and document behavior.** Confirm `JobApplicationsListUiIntent.Refresh` invokes the use case with `forceRefresh = true`, preserves the current screen data or presents the established error behavior if refresh fails, updates and re-filters/re-sorts successful results, and always resets `isRefreshing`. Update the feature README and tests in data, domain, and UI layers.

## 4. Verification Plan & Testing Checklist

- Verify a forced repository load calls the remote source despite a populated cache and replaces the local data.
- Verify cache replacement deletes stale Room entries and replaces the in-memory cache.
- Verify the use case forwards `forceRefresh = true`.
- Verify the ViewModel refresh intent displays updated records and resets its refreshing state; cover the remote-failure behavior without losing existing content unexpectedly.
- Compile common Kotlin metadata and run the feature's relevant unit tests; verify the updated feature README using the repository's documentation check.

## 5. Bookkeeping

- [x] Matching implementation plan persisted in the canonical frontend plan directory.
- [x] Frontend plan registry entry exists with matching `Completed` status and scope.
- [x] Implementation and documentation delivery steps are recorded as completed in the source plan.
