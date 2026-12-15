# Frontend Multiplatform Workspace Architecture & Design Plans

This directory contains design and implementation plans for the `frontend` project.

> [!NOTE]
> For repository-wide cross-subsystem plans that span `records`, `backend`, and `frontend` (such as Dokka documentation aggregation and Detekt/Konsist linting), refer to the root architectural plans directory at [`.agents/plans/`](../../.agents/plans/README.md).

---

## Plan Invariants (MANDATORY)

1. **Target-Derived Location**: Subsystem plans specific to `frontend` live here. Cross-subsystem plans belong in root `.agents/plans/`.
2. **Date Subdirectory**: Plans must be saved in a `YYYY-MM-DD/` folder matching creation date.
3. **24-Hour Timestamp Prefix**: Filenames must be formatted as `HHMMSS_<plan-name>.md` using a 24-hour clock (`00`-`23` for `HH`).
4. **Registry Synchronization**: Register the plan in the table below with its relative path (`./YYYY-MM-DD/HHMMSS_<plan-name>.md`), status, and scope.
5. **Mandatory Opening Frontmatter**: Start every plan from [`TEMPLATE.md`](../../../.agents/plans/TEMPLATE.md) (`Status`, `Date`, `Target` block); `Status` must match the registry row.

---

### Frontend Plans

| Plan | Status | Scope / Focus Area |
| :--- | :--- | :--- |
| [`060517_expressive-waveform-long-running-api-calls.md`](./2026-12-15/060517_expressive-waveform-long-running-api-calls.md) | Completed | Add Material 3 Expressive animated waveform indicator (`ExpressiveWaveformIndicator`) for long-running API calls app-wide, scrape-in-progress experience, and async `/jobs/scrape?async=true` + `GET /scrape/jobs/{jobId}` + FCM notifications to eliminate `SocketTimeoutException`, delegating to `Junie CLI` |
| [`052855_pull-down-to-refresh-remotely-mutable-lists.md`](./2026-12-15/052855_pull-down-to-refresh-remotely-mutable-lists.md) | Completed | Add and standardize Material 3 `PullToRefreshBox` across Scrape Results, Companies, Job Applications, Job Application Events, and Job Application Artifacts (including scrollable empty states), filter `job-scraper` from Scrape portal options to fix 400 Bad Request, and make Scrape error states recoverable, delegating implementation to `Junie CLI` |
| [`005000_fix-in-app-pdf-md-viewer-and-dao-cancellation.md`](./2026-12-10/005000_fix-in-app-pdf-md-viewer-and-dao-cancellation.md) | Completed | Fix in-app `.pdf` and `.md` viewing for cloud artifacts (binary `ByteArray` fetching, `X-API-Key` auth, `ArtifactsList` routing) and rethrow `CancellationException` in `LocalJobAppsListDS` |
| [`002619_fix-kmp-inspector-network-db-work.md`](./2026-12-09/002619_fix-kmp-inspector-network-db-work.md) | Completed | Fix KMP Inspector Room 3 re-attach on toggle, Android `WorkManagerCollector` startup order, Coil instrumented public `HttpClient`, structured Firestore recordings in Network panel, header redaction, and clean `AppLogger` tagging |
| [`232723_cross-platform-background-sync.md`](./2026-12-08/232723_cross-platform-background-sync.md) | Completed | Cross-platform background sync (`WorkManager` + `koin-androidx-workmanager`, iOS `BGAppRefreshTask` + remove nested `iosApp/iosApp`, Desktop coroutine + focus, Web Page Visibility/online), persisted `CacheFreshnessTracker`, Settings sync controls, reactive Room observation, and delta-gated Companies sync |
| [`212304_align-frontend-koin-best-practices.md`](./2026-12-08/212304_align-frontend-koin-best-practices.md) | Completed | Align frontend Koin 4.x & KMP usage: enable Koin Compiler Plugin, standardize constructor DSL, centralize `initApp` startup, adopt Koin Navigation 3, and unify route-owned `ToolbarConfig` |
| [`024700_web-google-auth-integration.md`](./2026-12-08/024700_web-google-auth-integration.md) | Completed | Integrate Google Sign-In on Web (`jsMain` + `wasmJsMain`) using Firebase Auth `signInWithPopup` via `window.__aiJobTrackerAuth` ESM bridge |
| [`153402_toolbar-registry-and-scaffold-manager.md`](./2026-12-07/153402_toolbar-registry-and-scaffold-manager.md) | Completed | Introduce `ToolbarRegistry` and `ScaffoldManager` in `frontend/core/navigation` and `frontend/apps/core` to decouple route-to-toolbar configuration from `AppScaffold` |
| [`142800_scrape-mobile-ui-and-navigation.md`](./2026-12-02/142800_scrape-mobile-ui-and-navigation.md) | Draft / Proposed | Implement `Scrape` TopLevelDestination (`Explore`), `FitTier` + `FitBadge` + `FitBadgeText`, split `features/scrape` (4-line card + plain-text Source, full-surface swipe reveal, ≥48dp `LaunchScrapeSheet`, full-page `ScrapeHistoryRoute` with Date sort & 3-beat CRT delete animation) and `features/scrape-result`, `AiApplyRoute` prefill handoff, Phase 0.5 `@Preview` suite, and HTML/image review gallery |
| [`204022_jetlime-timeline-integration.md`](./2026-11-25/204022_jetlime-timeline-integration.md) | Completed | Integrate JetLime Compose Multiplatform timeline library into frontend:features:job-application-details:ui, replacing custom grid layout |
| [`042907_compose-nav-graph-plugin.md`](./2026-11-24/042907_compose-nav-graph-plugin.md) | Completed | Integrate skydoves compose-nav-graph plugin to generate visual PNG and interactive HTML navigation graphs with representative previews |
| [`112000_ai-apply-pipeline-isolation-and-agent-embedding-plan.md`](./2026-11-23/112000_ai-apply-pipeline-isolation-and-agent-embedding-plan.md) | Completed | Architectural assessment of why client-side Firebase AI is rejected in `frontend/features/ai-apply` and feasibility analysis of embedding `.agents` configurations within multiplatform `frontend/apps` |
| [`145500_frontend-fcm-and-proposal-override-ui.md`](./2026-11-20/145500_frontend-fcm-and-proposal-override-ui.md) | Completed | Frontend FCM device token registration, push notification deep linking to `JobApplicationEditsRoute`, and inline transition override modal in `TrackerEditsScreen` |
| [`054440_universal_text_selection_and_hyperlinks.md`](./2026-11-20/054440_universal_text_selection_and_hyperlinks.md) | Completed | Universal text selection and copiable text with accessible clickable hyperlink text components across Compose UI |
| [`015319_desktop-jvm-google-signin-oauth-loopback.md`](./2026-11-20/015319_desktop-jvm-google-signin-oauth-loopback.md) | Draft | Google Sign-In via Browser Loopback OAuth 2.0 with PKCE on Desktop (JVM) to unlock Compose desktop app |
| [`184800_collapsible-sections-animated-chevron-plan.md`](./2026-11-17/184800_collapsible-sections-animated-chevron-plan.md) | Completed | Collapsible categorized job application sections with smooth animated chevron (> when collapsed, v when open) |
| [`131500_compose-multiplatform-pdf-rendering-plan.md`](./2026-11-16/131500_compose-multiplatform-pdf-rendering-plan.md) | Completed | In-app cross-platform PDF rendering solution in Compose Multiplatform across Android (PdfRenderer), iOS (CoreGraphics), Desktop (PDFBox), and Web |
| [`004109_job-applications-categorized-sections-plan.md`](./2026-11-16/004109_job-applications-categorized-sections-plan.md) | Completed | Categorized sections (Interviewing, In Draft, Applied, Rejected) with sticky headers, quick-jump navigation, and differentiated Material 3 card styling |
| [`002919_top-app-bar-title-dropdown-plan.md`](./2026-11-16/002919_top-app-bar-title-dropdown-plan.md) | Completed | Interactive animated title dropdown summary widget in CenterAlignedTopAppBar across Job Applications, Details, Companies, and Company Details screens |
| [`add-job-application-url-and-records-dep.md`](./2026-11-03/232245_add-job-application-url-and-records-dep.md) | Completed | Job URL navigation support and records composite build integration |
| [`build-logs-and-compiler-warnings-triage-plan.md`](./2026-11-05/160417_build-logs-and-compiler-warnings-triage-plan.md) | Completed | Build logs and compiler warnings triage & resolution |
| [`clean-architecture-datasources-repositories-plan.md`](./2026-11-05/164709_clean-architecture-datasources-repositories-plan.md) | Completed | Clean Architecture layer decoupling: DataSources in core, Repositories in features |
| [`compose-resources-migration-plan.md`](./2026-11-05/160417_compose-resources-migration-plan.md) | Completed | Migration of all UI literals to `composeResources` |
| [`create-core-modules-and-notes-widget.md`](./2026-11-03/205720_create-core-modules-and-notes-widget.md) | Completed | Core widget extraction (`NotesWidget`, `StatusBadge`, `FitBadge`) |
| [`custom-gradle-plugins-architecture-plan.md`](./2026-11-05/164709_custom-gradle-plugins-architecture-plan.md) | Completed | Custom convention plugins in `gradle/tools/project-plugins` |
| [`firebase-android-and-multiplatform-integration.md`](./2026-11-03/230050_firebase-android-and-multiplatform-integration.md) | Completed | GitLive Firebase SDK multiplatform data store implementation |
| [`fix-android-defects.md`](./2026-11-03/205720_fix-android-defects.md) | Completed | Android runtime, build, and edge-to-edge UI defect fixes |
| [`integrate-records-fix-icons.md`](./2026-11-04/064700_integrate-records-fix-icons.md) | Completed | Protobuf records integration and Material icon fixes |
| [`kmp-mobile-tracker-ui.md`](./2026-11-02/221655_kmp-mobile-tracker-ui.md) | Completed | Foundation KMP tracker architecture, models, and initial UI screens |
| [`m3-theming-adaptive-layout-and-widgets.md`](./2026-11-04/122940_m3-theming-adaptive-layout-and-widgets.md) | Completed | Material 3 token system, dynamic colors & adaptive layouts |
| [`module-readmes-plan.md`](./2026-11-05/164709_module-readmes-plan.md) | Completed | Module `README.md` documentation standard & verification script |
| [`unified-remote-datasource-and-firebase-generics.md`](./2026-11-06/190000_unified-remote-datasource-and-firebase-generics.md) | Completed | Unified RemoteDataSource and Feature-specific Firebase generics mapping |
| [`kmp-inspector-seamless-integration.md`](./2026-11-06/200000_kmp-inspector-seamless-integration.md) | Completed | Seamless KMP Inspector integration for debug vs release variants |
| [`refactor-settings-feature-and-add-remote-config.md`](./2026-11-06/220000_refactor-settings-feature-and-add-remote-config.md) | Completed | Refactor settings feature to mirror job-applications-list and add Firebase Remote Config dependencies |
| [`konsist-architecture-tests-plan.md`](./2026-11-06/230000_konsist-architecture-tests-plan.md) | Completed | Draft Konsist tests enforcing module structure, .impl. packaging, and architecture invariants |
| [`internalize-data-sources-konsist-and-templates.md`](./2026-11-06/233000_internalize-data-sources-konsist-and-templates.md) | Completed | Internalize feature data source contracts and implementations, and enforce via Konsist |
| [`mvi-architecture-and-ui-model-separation-plan.md`](./2026-11-05/160417_mvi-architecture-and-ui-model-separation-plan.md) | Completed | MVI state/intent architecture & UI model decoupling |
| [`platform-agnosticism-renaming-plan.md`](./2026-11-05/160417_platform-agnosticism-renaming-plan.md) | Completed | Platform-agnostic module renaming (`apps/core`, `features/*`) |
| [`repackaging-shared-and-job-applications-modularization.md`](./2026-11-04/195448_repackaging-shared-and-job-applications-modularization.md) | Completed | Feature packaging and modularization (`features/job-applications-*`) |
| [`room3-platform-support-and-caching-plan.md`](./2026-11-05/163042_room3-platform-support-and-caching-plan.md) | Completed | Room 3 multiplatform platform support, Uuid7 & caching |
| [`root-scaffold-and-navigation-enhancement-plan.md`](./2026-11-05/160417_root-scaffold-and-navigation-enhancement-plan.md) | Completed | Navigation backstack & adaptive scaffold enhancement |
| [`testing-bundles-plan.md`](./2026-11-05/164709_testing-bundles-plan.md) | Completed | Multiplatform testing catalog bundles & convention plugin |
| [`thinning-apps-core-and-core-navigation.md`](./2026-11-05/160417_thinning-apps-core-and-core-navigation.md) | Completed | Decoupling navigation routes to feature modules |
| [`ui-flow-improvements-and-modularization.md`](./2026-11-04/133245_ui-flow-improvements-and-modularization.md) | Completed | UI screen flows and widget extractions |
| [`unit-tests-coverage-plan.md`](./2026-11-05/164709_unit-tests-coverage-plan.md) | Completed | 5:1 Unit test coverage across platform-agnostic business logic |
| [`sorting-and-timestamp-investigation-and-fix.md`](./2026-11-08/162542_sorting-and-timestamp-investigation-and-fix.md) | Completed | Investigation and fix for sorting mechanism and timestamp formatting |
| [`expandable-job-application-tiles-plan.md`](./2026-11-08/165857_expandable-job-application-tiles-plan.md) | Completed | Expandable job application tiles with 90x90 logo, chevron, and 3x3 grid details on compact screen widths |
| [`add-coil-version-catalog.md`](./2026-11-08/173039_add-coil-version-catalog.md) | Completed | Add Coil 3.6.3 version catalog entries for CMP-compatible images |
| [`android-date-display-and-style-fix-plan.md`](./2026-11-08/191000_android-date-display-and-style-fix-plan.md) | Completed | Android date display, timestamp deserialization, and typography/color contrast resolution |
| [`koin-annotations-entry-point-and-build-logs-resolution.md`](./2026-11-08/193000_koin-annotations-entry-point-and-build-logs-resolution.md) | Completed | Koin Annotations entry point migration and assembleDebug build logs resolution |
| [`job-applications-list-ui-data-and-date-formatting-plan.md`](./2026-11-08/212000_job-applications-list-ui-data-and-date-formatting-plan.md) | Completed | Fix `%s`/`%d` Compose string resources, logo transparency bleed-through & banner guard, card layout truncation, and missing data fallbacks |
| [`migrate-apps-to-navigation3-plan.md`](./2026-11-08/230400_migrate-apps-to-navigation3-plan.md) | Completed | Migrate ui/kmp/apps/* and core:navigation to Jetpack Navigation 3 (NavDisplay, NavBackStack, EntryProvider) |
| [`refresh-firebase-room-sync-plan.md`](./2026-11-09/010500_refresh-firebase-room-sync-plan.md) | Completed | Force refresh mechanism re-reading from Firebase, updating Room, and updating UI |
| [`pull-to-refresh-and-firebase-sync-plan.md`](./2026-11-09/044100_pull-to-refresh-and-firebase-sync-plan.md) | Completed | Pull-to-refresh experience with PullToRefreshBox, ViewModel isRefreshing fix, and fresh Firebase server queries |
| [`fix-tracker-edits-koin-crash-plan.md`](./2026-11-09/045300_fix-tracker-edits-koin-crash-plan.md) | Completed | Resolve TrackerEdits Koin NoDefinitionFoundException crash by injecting DatabaseHolder |
| [`squash-tracker-edits-navigation-and-title-plan.md`](./2026-11-09/050600_squash-tracker-edits-navigation-and-title-plan.md) | Completed | Squash duplicate navigation arrow and screen title in Tracker Edits screen and AppScaffold |
| [`fix-settings-customization-and-kmp-inspector-plan.md`](./2026-11-09/052100_fix-settings-customization-and-kmp-inspector-plan.md) | Completed | Fix Settings customization reactivity and KmpInspector checkbox controller parity |
| [`rework-sign-in-feature-architecture-plan.md`](./2026-11-09/123100_rework-sign-in-feature-architecture-plan.md) | Completed | Rework sign-in feature architecture: separate UseCases/Impls, visibility, and resolve Koin SignOutUseCase crash |
| [`fix-job-application-details-and-navigation-loop-plan.md`](./2026-11-09/130424_fix-job-application-details-and-navigation-loop-plan.md) | Completed | Fix job application details loading, repository & DI data flow, error state safety, and list navigation loop |
| [`company-cards-date-and-toolbar-plan.md`](./2026-11-10/154700_company-cards-date-and-toolbar-plan.md) | Completed | CompanyCard date display, top-most toolbar restructuring, and company status filters |
| [`fix-kmp-inspector-rm007.md`](./2026-11-10/231600_fix-kmp-inspector-rm007.md) | Completed | Fix KMP Inspector integration: wire install() on Android, Compose wrapper on iOS/JVM, global Inspector.enabled switch, Room inspector placeholder, inspector initial state fix, and Settings navigation restructuring |
| [`rm-008-materialkolor-integration.md`](./2026-11-11/010500_rm-008-materialkolor-integration.md) | Completed | Integrate MaterialKolor 6.0.0 into design-system: add dependency, replace color derivation with DynamicMaterialExpressiveTheme, and mirror to tools version catalog |
| [`app-navigator-refactoring-plan.md`](./2026-11-11/114200_app-navigator-refactoring-plan.md) | Completed | Replace callback-heavy FeatureNavigationHook with AppNavigator interface, JvmInline navigation IDs, minimized route params, JobApplication* route naming, and TopLevelDestinationEnum |
| [`config-change-nav-and-settings-color-ux.md`](./2026-11-11/185500_config-change-nav-and-settings-color-ux.md) | In Progress | Fix configuration-change navigation state loss on foldables and replace Settings color hex input with a full color picker dialog with dropdown-based channel inputs |
| [`roadmap-tui-form-validation-and-percentage-editing.md`](./2026-11-11/203500_roadmap-tui-form-validation-and-percentage-editing.md) | Completed | Roadmap TUI: form field validation for all editors, read-only indicators for pure fields (id, title, creationDate, age), and percentage editing via arrow keys with Shift/Option modifiers |
| [`roadmap-tui-scanner-raw-mode-fix.md`](./2026-11-11/210200_roadmap-tui-scanner-raw-mode-fix.md) | Completed | Roadmap TUI: fix Scanner input buffering conflict with Mordant raw mode — arrow keys now work in all input flows |
| [`roadmap-tui-ghostty-terminal-fix.md`](./2026-11-11/210730_roadmap-tui-ghostty-terminal-fix.md) | Completed | Roadmap TUI: fix JNA `tcgetattr` ENODEV error on Ghostty terminal — falls back to `stty`-based raw mode with manual escape sequence parsing |
| [`roadmap-tui-infinite-loop-and-ctrl-c-fix.md`](./2026-11-11/210900_roadmap-tui-infinite-loop-and-ctrl-c-fix.md) | Completed | Roadmap TUI: fix infinite screen flash loop, Ctrl+C exit, and refactor Main.kt into `roadmap/` and `tracker/` subpackages |
| [`integrate-kermit-logger.md`](./2026-11-12/030100_integrate-kermit-logger.md) | Completed | Bridge Kermit 2.2.0 logging to KMP Inspector via `KmpInspectorLogWriter` expect/actual so all logs appear in the Inspector's Logs panel |
| [`223200_core-logging-module.md`](./2026-11-12/223200_core-logging-module.md) | Completed | New `core/logging` module wrapping Kermit with `AppLogger`, moved `KmpInspectorLogWriter`, Koin DI, and wiring into `core/widgets` and `apps/core` |
| [`roadmap-tui-stty-non-blocking-read-fix.md`](./2026-11-11/211600_roadmap-tui-stty-non-blocking-read-fix.md) | Completed | Roadmap TUI: fix `stty min 0` non-blocking read causing infinite loop on Ghostty — changed to `min 1` with polling fallback |
| [`rm-009-unify-top-level-card-and-company-dedup.md`](../../../.agents/plans/2026-11-11/220303_rm-009-unify-top-level-card-and-company-dedup.md) | Completed | RM-009: Unified Grid-based TopLevelCard, CompanyLogoImage size/loading/HTTP-error unification, and canonical company slug deduplication |
