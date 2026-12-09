# Companies List Feature

Provides company listing, filtering, search, and directory navigation across Compose Multiplatform targets.

## Quick Facts

- **Layer:** Feature UI/Domain/Data
- **Targets:** Android, JVM, JS, WasmJS, iOS
- **Key Gradle Modules:**
  - `:frontend:features-companies-list-domain`
  - `:frontend:features-companies-list-data`
  - `:frontend:features-companies-list-ui`

## Background synchronization

The companies repository serves its local cache only while the shared freshness tracker considers it fresh. Successful remote refreshes mark the cache fresh, while forced refreshes invalidate the previous timestamp before fetching. `CompaniesBackgroundSyncTask` participates in background synchronization only when the applications task reports a delta.
