# Changelog

All notable changes across tagged `version/X.Y.Z` releases are listed below from newest to oldest. Each release lists up to 20 commit messages, with omitted historical commits summarized on the 21st bullet.

## version/6.10.1 (2026-12-31)

- chore(lint): resolve all detekt, ktlint, and konsist violations across repo

## version/6.10.0 (2026-12-31)

- fix: package desktop icon resources and dispatch macOS Dock icon update on AWT EDT
- fix: repair misplaced punctuation from single-line if/else brace wrapping
- style(detekt): require braces on single-line if/else statements
- fix(widgets): enforce uniform wide tile height in JobApplicationCard
- fix(companies-list): align company card name, industry, and URL to logo bounds
- fix(widgets): align TopLevelCard wide header text directly after thumbnail
- feat(desktop): add Cmd+, hotkey for Settings on macOS
- fix(widgets): auto-derive Hunter fallback URL and quiet Skia AVIF decode stacktrace

## version/6.9.1 (2026-12-30)

- fix(docs): exclude dokka-gradle-plugin across all dokka configurations

## version/6.9.0 (2026-12-30)

- feat: add tracker-wide company logo fallback URL and UI retry
- fix(frontend): hash long JVM Preferences keys and align summary menu order
- feat: embed personal financial parameters in /setup and /apply
- feat: add Firebase Remote Config across backend, KMP frontend, and iOS mise tasks
- feat(frontend): top-level navigation dedup and company link
- log fix
- frontend/apps/android namespace adjustment

## version/6.8.0 (2026-12-28)

- chore: fix repo health issues, align docs and .agents, prune stale configs

## version/6.7.2 (2026-12-28)

- chore(release): bump version to 6.7.2

## version/6.7.1 (2026-12-28)

- chore: migrate project to JDK 26 and update Gradle plugins

## version/6.7.0 (2026-12-28)

- fix(docs): scope git tag version detection to HEAD in BuildDocsSiteTask
- fix(docs): suppress Room KLIB inherited KDoc warnings in core:data iOS Dokka

## version/6.6.1 (2026-12-28)

- chore(firebase): align .firebaserc project to dev-fnc314-ai-job-tracker
- fix(settings): restore FlowRow with 72dp tile width to wrap at 4 icons on portrait phones

## version/6.6.0 (2026-12-28)

- feat(settings): arrange app icons in 4-column grid and show platform version in top bar dropdown

## version/6.5.1 (2026-12-28)

- fix(docs): resolve Dokka workflow warnings and bust favicon cache

## version/6.5.0 (2026-12-28)

- feat(branding): add Style Dictionary design tokens and Gradle :generateBrandIcons pipeline

## version/6.4.3 (2026-12-28)

- fix(frontend): fix iOS metadata imports, Pride field icon, and A-J monogram gap

## version/6.4.2 (2026-12-28)

- fix(ci): track brand and app icon PNG assets in git

## version/6.4.1 (2026-12-28)

- fix: resolve pre-existing detekt, konsist, and mise detekt task issues

## version/6.4.0 (2026-12-28)

- feat(frontend): add app-icon switcher in settings across all build targets and distribute brand assets

## version/6.3.3 (2026-12-27)

- chore(deps): update markdown-renderer to 0.47.0

## version/6.3.2 (2026-12-27)

- chore: update GitHub Actions workflows and Gradle plugins to latest versions
- alphabetize mise.toml

## version/6.3.1 (2026-12-26)

- chore(deps): bump kotlin-wrappers, node, and mise tools
- Revert "chore(jdk): temporarily migrate to Zulu JDK 27 to bypass Adoptium outage"
- fix(ui): refine application details main card layout

## version/6.3.0 (2026-12-25)

- build(viewer): finalize 2.0.0 plugin migration and clean up remnants
- build(viewer): migrate to dev.fnc314.gradle.plugins:gradle-build-viewer:2.0.0

## version/6.2.0 (2026-12-24)

- chore(jdk): temporarily migrate to Zulu JDK 27 to bypass Adoptium outage
- chore(ci): revert docs-navgraph JDK 27 back to temurin after CI validation
- chore(ci): temporarily use zulu for JDK 27 in docs-navgraph during Adoptium outage
- feat(docs): navgraph multi-size screenshot generation and interactive viewport viewer
- feat(frontend): multi-size compose previews, PDF paper container, and details screen fixes
- build(viewer): extract ejectable gradle/tools/build-viewer plugins and add scoped invocation root
- feat(build-viewer): sort overview properties alphabetically (case-insensitive)
- build(report): report full composite build-tree paths in build-viewer
- build: drop legacy ai-job-tracker_ rootProject prefix and add Shift+Tab in build-viewer
- build(report): include tests and gradle/tools builds in build-viewer
- refactor(gradle): align canonical GAV coordinates and upgrade gradle-build-viewer TUI
- refactor(frontend): relocate internal apps and browser-extensions into frontend
- feat(gradle): add self-reporting build plugins, loopback HTTP server, and gradle-build-viewer TUI

## version/6.1.1 (2026-12-23)

- chore(release): align gradle/tools.versions.toml version with repo release
- chore(release): bump AGENTS.md framework_version during mise run release

## version/6.1.0 (2026-12-23)

- ci(workflows): modular release and parallel documentation workflows

## version/6.0.2 (2026-12-23)

- fix(android): resolve Robolectric SDK jar via Gradle in offline mode
- feat(docs): add Dokka homepage link back to main docs site

## version/6.0.1 (2026-12-23)

- ci(pages): cache Robolectric Android SDK jars
- fix(docs): configure external documentation links and structure browser extension docs

## version/6.0.0 (2026-12-23)

- feat(browser-extensions): add MV3 extension modules, convention plugin, and backend autofill API
- chore: untrack .junie/settings.json
- feat(onboarding): onboarding scaffolding, agent handoff, and Typst README alignment
- chore: untrack personal profile files and add anonymized example scaffolds
- refactor: remove @Suppress annotations and fix integration points
- fix: resolve Kotlin compiler warnings across backend and frontend
- ci: remove obsolete secrets:decrypt step from security-guards job

## version/5.18.0 (2026-12-23)

- feat(release): support patch/minor/major bumps, interactive selector, and iOS MARKETING_VERSION

## version/5.17.2 (2026-12-23)

- style: fix Detekt WhenEntryBracing and formatting violations
- ci: migrate smoke compilation job from LaTeX to Typst

## version/5.17.1 (2026-12-23)

- chore(release): bump version to 5.17.1

## version/5.17.0 (2026-12-23)

- feat: migrate document compilation to Typst engine with Company prominent_color

## version/5.16.0 (2026-12-23)

- chore(agents): restructure AI superpowers, canonical .agents/ routing, and opt-in skills
- feat(cli): paginate Composio email inbox reads

## version/5.15.0 (2026-12-18)

- docs(agents): integrate Firecrawl research guidance
- chore(junie): update workspace settings metadata
- build: update Gradle settings plugins and toolchains
- feat: add Firecrawl provider configuration
- mise.toml

## version/5.14.0 (2026-12-18)

- build: throttle Gradle sync and align iOS version
- chore(tooling): replace actionlint and refresh Mise tools
- chore(gitignore): ignore local Junie state safely
- chore(junie): configure repo-local CLI theme
- docs(plans): mark Junie theme plan complete
- Add explicit Junie dark theme
- mise.toml updates
- chore(agents): optimize-skills-json-and-lockfile
- .agents/README.md; .junie/{config.json,config.template.jsonc,JUNIE.md}
- Prints mid-operation feedback
- mise up -b
- Consolidate feature Koin DI into frontend:features:*:module

## version/5.13.1 (2026-12-16)

- Add Google Maven Central mirror ahead of mavenCentral() to prevent CI 429 rate limits

## version/5.13.0 (2026-12-16)

- Migrate docs site builder to Gradle :buildDocsSite, add dependency report, expandable changelog, and unify AI Job Tracker branding
- ci(cache): switch setup-gradle@v6 to Enhanced Caching provider

## version/5.12.4 (2026-12-16)

- fix(navgraph): render Compose screen thumbnails and nav-graph.json for Pages site

## version/5.12.3 (2026-12-16)

- docs(frontend): enforce explicit visibility and non-private KDoc repo-wide
- docs(backend): add KDoc to all non-private declarations
- docs(tools,internal): enforce explicit visibility and non-private KDoc
- test(konsist): never skip assessments and enforce repo-wide visibility & non-private KDoc

## version/5.12.2 (2026-12-16)

- fix(docs): register root :exportNavGraphAssets task for GitHub Pages release
- perf(dokka): tune worker isolation, CI build caching, and KMP source sets
- feat(lint): add actionlint to unified mise linting protocols
- chore(tooling): remove pyproject.toml and uv.lock in favor of pipx:pyflakes

## version/5.12.1 (2026-12-16)

- chore(release): add Python/uv metadata and sync pyproject.toml in release task
- fix(ci): harden workflows against Dokka OOM, add Gradle caching, and serialize lint jobs
- fix(konsist): resolve explicit return type, visibility, and tool-naming violations
- fix(gradle): add Google Maven repository to pluginManagement for Android settings plugin
- Kdocer customized

## version/5.12.0 (2026-12-16)

- chore(kdoc): add project-level .kdocer.yaml configuration
- build(gradle): align composite build cache, KMP lock delegation, and Android settings
- feat(cli): enhance artifacts sync with GCS upload, deduplication, and cloud binding
- fix(ranking): enforce word-boundary matching and role-aware deal-breakers
- adds modern-web-guidance as a direct dependency

## version/5.11.0 (2026-12-15)

- aligns all /plans/ with repo canonnical structure
- junie rules
- updates profile for keywords and skills
- feat(scrape): unify current-run review pipeline
- feat(scrape): add unified /scrape review HTML page, live update server, and CLI
- fix(docs): validate generated site and releases
- feat(job-details): support copying tracker IDs
- fix(tracker): preserve status task arguments
- fix(ai-apply): allow copying user chat messages
- docs(tracker): document submission note flag
- feat(cli): support multiple tracker statuses
- refactor(records): extract DocumentIdGenerator and PostingSimilarity into records:conventions
- style(widgets): format platform clipboard adapters

## version/5.10.0 (2026-12-15)

- style(mise): fix indentation in mise.toml
- style(frontend): align visibility, KDoc, and formatting with Detekt/Konsist
- style(backend): align visibility, KDoc, and formatting with Detekt/Konsist
- style(records): align parser visibility and formatting with Detekt/Konsist
- style(gradle): enforce explicit visibility and return types in convention plugins
- docs(plans): standardize plan naming, frontmatter, and README registries
- fix(widgets): replace deprecated clipboard API
- ci(workflows): align GitHub Actions workflows and release pipeline
- docs(site): add navigation graph and screen gallery page
- build(gradle): align composite build cache configuration
- Add composite build cache alignment plan
- Keep proposal selection immutable
- fix(backend): align job-post module coordinates

## version/5.9.0 (2026-12-15)

- settings.gradle.lockfile
- fix(mise): harden zsh task execution and error handling
- build(gradle): migrate toolchains to JDK 27
- java version pin; zshellcheck addition and execution
- security(gradle): substitute org.lz4:lz4-java with maintained at.yawk.lz4:lz4-java:1.16.0
- refactor(backend): group job-post-ranking and job-post-scraping under backend/job-post/
- fix(artifacts): emit compiled .pdf artifacts and hide .tex files from UI
- fix(ai-apply): deduplicate PrefillFromScrape to preserve session on back navigation
- chore(mise): auto-launch Android debug APK after install
- feat: expressive waveform indicator and async scrape jobs
- gemini configs for antigravity cli; enhancement to read-inbox.zsh for greater depth scans
- version updates
- feat(frontend): pull-down-to-refresh for remotely mutable lists
- mise deps updated
- fix(frontend): fix in-app PDF/Markdown viewer and DAO cancellation logging (005000_fix-in-app-pdf-md-viewer-and-dao-cancellation)
- fix(backend): initialize Firebase app before loading GCS artifact content
- feat(cli): support repeatable paths, directories, and --lazy in artifacts add
- chore(mise): add usage choices to task specs and update tracker docs
- chore(deps): bump Gradle to 9.9.4
- Align tracker list Mise help
- *...and 1 additional commit omitted*

## version/5.8.0 (2026-12-09)

- updates node
- feat(tracker): add company application limits, eligibility evaluator, and policy seeding
- fix(frontend): wire Room 3 KSP codegen across KMP targets and name DB ai_job_tracker.db
- fix(frontend): restore KMP Inspector DB, WorkManager, Coil, and Firestore capture
- Implement cross-platform background sync, persisted cache freshness, and Settings sync controls (232723_cross-platform-background-sync)
- Fix DI nullability, explicit OperationResult writes, cache invalidation, and canonical location schema
- Align frontend Koin best practices: compiler plugin, DSL, startup, and Nav3
- updates mise deps
- adds koin skills from npm:skills tool; adds npm:skills tool to mise.toml
- chore(ci): use standard v* tags instead of commit hashes in ci.yml
- fix(security): publish vulnerability constraints from settings plugin to cover root settings classpath

## version/5.7.0 (2026-12-08)

- fixes some poor hanging edits; tweaks tests/build.gradle.kts
- New email to use; fixes some compilation issues; general enhancements
- ci(deps): bump the actions group with 3 updates (#4)
- build(gradle): pull plugin IDs from tools catalog in plugins-docs and plugins-settings
- feat(build): add settings-vulnerabilities plugin and Dependabot audit workflow (121700_settings-vulnerabilities-plugin-and-dependabot-sunset)
- chore(frontend): gitignore and untrack kotlin-js-store yarn.lock files

## version/5.6.0 (2026-12-08)

- web-app builds; docs for SignInViewModel
- feat(frontend): integrate Google Auth on Web via Firebase signInWithPopup (024700_web-google-auth-integration)

## version/5.5.1 (2026-12-08)

- fix(docs): provide Google Services config during Dokka generation
- build(records): move protoc coordinate to libs.versions.toml (4.36.2)
- fix(security): constrain remaining vulnerable transitive dependencies (015600_fix-remaining-dependabot-alerts-final)
- ci(deps): add .github/dependabot.yml configuration
- fix(security): constrain Bouncy Castle 1.85 and plugins-projects classpath (013900_fix-bouncycastle-security-alerts-batch-2)
- fix(security): gitignore firebase.js, add example template, and sanitize example API keys
- fix(security): fix mise-docs-all permissions and constrain commons-lang3 & httpclient (011747_fix-medium-security-alerts-batch-1)
- chore(archive): compress legacy archive into archive/20261208.zip
- refactor(catalog): bind CatalogTypes enums to CatalogSource and rename Libs*
- build(catalog): migrate local plugins from libs.versions.toml to tools.versions.toml (005345_migrate-local-plugins-to-tools-catalog)
- build(desktop): replace deprecated compose.desktop.common with libs.compose.desktop

## version/5.5.0 (2026-12-08)

- refactor(detekt): remove all @Suppress annotations with proper refactors and tests
- style(detekt): resolve remaining detekt and ktlint violations repo-wide
- fix(detekt): restore DevicesCommand closing brace and import JobApplicationEditsRoute in AppScaffold
- style(detekt): eradicate remaining style, complexity, compose, and exception violations
- style(detekt): eradicate formatting and naming violations
- style(detekt): eradicate MagicNumber violations
- style(detekt): eradicate BracesOnWhenStatements violations
- style(detekt): eradicate MaximumLineLength violations
- style(detekt): eradicate DataClassShouldBeImmutable violations
- build(detekt): unify detekt mise tasks under dev:detekt with --fix and aggregate plugin (230417_unify-detekt-mise-tasks)
- build(settings): add BuildCacheSettingsPlugin and adopt settings plugins (211714_build-cache-settings-plugin)
- feat(frontend): add ToolbarRegistry and ScaffoldManager (153402_toolbar-registry-and-scaffold-manager)
- build(settings): add RepositorySettingsPlugin (143140_settings-repositories-plugin)
- mise toml file

## version/5.4.0 (2026-12-05)

- feat(artifacts,scrape): add /artifacts/content proxy, history tap navigation, and default DRAFTED linking
- fix(deploy): use zsh scripts in deployment task
- docs(agents): annotate commands/skills with model routing and update GEMINI.md

## version/5.3.1 (2026-12-05)

- fix(frontend): resolve Compose 1.13 build compatibility
- chore(deps): refresh version catalog

## version/5.3.0 (2026-12-05)

- feat(scrape): wire live APIs and session archival
- feat(frontend,backend,records): scrape top-level destination and mobile ui
- feat(skills,backend,records): migrate search skills to Kotlin, add cached scrape APIs, and retire bun
- fix(backend): remove redundant null-safety compiler warnings
- docs(plan): close release checklist
- docs(plan): mark migration reconciliation complete
- fix(docs): remove stale frontend module check
- test(linkedin): isolate CLI validation from network
- fix(ci): allow full docs generation to finish
- fix(ci): align smoke checks with repository structure

## version/5.2.0 (2026-12-01)

- chore: complete Detekt 2 and Java 21 migration phase 4
- refactor(cli): centralize tracker event mapping
- feat(scoring): add configurable weights and location tiers
- refactor(backend): modularize service routes and workflows
- refactor(roadmap): split terminal editor and view layers
- refactor(terminal): split tracker workflow screens
- refactor: reorganize multiplatform sources and navigation
- feat(gradle): adopt KotlinJvmConventionPlugin, Detekt 2.0, and version-catalogs-builder 3.1.3 repo-wide
- chore(detekt): migrate config/detekt YAML rulesets to Detekt 2.0.0-alpha.7
- chore(deps): unify JVM toolchain and Gradle daemon on Temurin 21 and bump Detekt/settings catalog
- ci(workflows): upgrade GitHub Actions to Node.js 24 and persist Java 21 / Detekt 2 plan

## version/5.1.1 (2026-12-01)

- ci(release): run backend Cloud Run deploy in parallel on version tags
- chore(deps): update usage and node via mise.toml
- fix(backend): pin eclipse-temurin:21-jre-noble and use GCE Ubuntu mirror for Cloud Build

## version/5.1.0 (2026-12-01)

- feat: dynamic scoring weights, bucketed multi-factor location scoring, and settings UI

## version/5.0.0 (2026-11-30)

- feat: enforce post-submission immutability (HR-isomorphism), add CHANGELOG.md & website changelog
- new gradle version

## version/4.3.6 (2026-11-26)

- fix(docs): bundle accurate Clikt package-list with DRI location overrides

## version/4.3.5 (2026-11-26)

- ci(pages): separate build and deploy jobs to avoid deploy-pages artifact race condition

## version/4.3.4 (2026-11-26)

- chore(release): bump version to 4.3.4

## version/4.3.3 (2026-11-26)

- feat(docs): configure third party external documentation links in Leaf docs plugin

## version/4.3.2 (2026-11-26)

- fix(docs): exclude dokka-gradle-plugin from dokkaPlugin runtime classpath

## version/4.3.1 (2026-11-26)

- fix(docs): resolve custom Dokka plugin via version catalog instead of loose jar

## version/4.3.0 (2026-11-26)

- style(timeline): use Outlined Material icons and scale to 75% size
- style(timeline): remove background circles behind timeline node icons and scale cleanly
- style(timeline): calibrate JetLime timeline node icon size and vertical alignment
- fix(frontend): center align JetLime timeline node icons and resize to small icon token
- feat(frontend): migrate to EncryptedDataStore, cache push tokens, and add JetLime events screen
- feat(frontend): integrate JetLime timeline in job application details

## version/4.2.2 (2026-11-25)

- fix(docs): align Dokka plugin jar version with release and resolve KDoc link warning

## version/4.2.1 (2026-11-25)

- chore(release): push by default on release task and keep suppression flags

## version/4.2.0 (2026-11-25)

- chore(release): bump version to 4.2.0

## version/4.1.0 (2026-11-25)

- feat(docs): native NavigationTreePlugin in plugins-docs and catalog modernization
- refactor(auth): move AuthRepository and auth models to core:auth and eliminate domain leak
- refactor(frontend): rename artifact-previewer feature to documents-viewer
- docs(plans): update status of clean architecture 4.1.0 release plan to Completed
- refactor(frontend): align clean architecture, extract :module di layer, and update release script

## version/4.0.0 (2026-11-25)

- chore(release): allow --suppress-auto-push flag in release task
- feat(docs): dokka plugin gradle project rework, 3-layer dokka conventions, and 1:1 project hierarchy
- fix(hooks): stage auto-generated task docs in pre-commit hook
- compose nav graph plugin
- ai apply pipeline isolation and agent embedding plan
- new compose bom

## version/3.4.2 (2026-11-24)

- correction

## version/3.4.1 (2026-11-24)

- fix(tasks): fix zsh read prompt syntax and tag sorting in admin:release

## version/3.4.0 (2026-11-24)

- updates version to 3.4.0
- deps; ui tweaks; docs
- fix(docs): repair markdown rendering, raw HTML blocks, badges, and assets in docs site generator
- chore(release): record completed backend deployment plan 214205_deploy-backend
- feat(backend): event-driven company metrics sync via CloudEvents and CLI hooks

## version/3.3.1 (2026-11-23)

- Version update
- missed change
- chore(release): draft version/3.3.1 docs site fix and timeline enhancements
- updates
- structure of tests to a mutli-module structure
- Global formatting and lint adherance
- global practice enhancements and applications of linter/formatter; caching to CI Dokka tasks

## version/3.3.0 (2026-11-22)

- version/3.3.0
- version/3.3.0
- feat(mise): update release task to edit local.versions.toml, create git tag, and prompt push
- feat(settings): add PermissionNotificationControl, deregister roadblock, and ElevatedButton styling
- feat(data): implement PlatformPushTokenProvider and migrate to Firebase Messaging V1
- feat(core): implement multiplatform AuthTokenProvider and Ktor BearerAuth plugin
- feat(backend): add notification routes, Firestore security rules, and CLI device tools
- Alphabetize mise.toml; declare JAVA_HOME in .env.local

## version/3.2.0 (2026-11-21)

- updates version
- version updates and file format

## version/3.1.1 (2026-11-21)

- mise.toml fix for docs github workflow

## version/3.1.0 (2026-11-21)

- parsing; formatting of JOB-APPLICATION-STATES.md

## version/3.0.1 (2026-11-20)

- uses java v5 step

## version/3.0.0 (2026-11-20)

- feat(notifications): add multiplatform push notification architecture, backend FCM dispatch, and proposal override UI
- reworks pre-commit to check for necessary artifacts to sync
- explicit artifact upload points within JOB-APPLICATION-STATES
- tweaks to email classification

## version/2.9.0 (2026-11-20)

- docs: establish canonical job application states and lifecycle gates
- state alignment
- ux tweaks
- fix(android): enable built-in Kotlin in AGP 9 to compile Android application sources
- feat(frontend): introduce AppText and link modifiers for universal selectable and interactive text

## version/2.8.0 (2026-11-20)

- ui tweaks; version 2.8.0
- feat(auth): configure dynamic OAuth credentials via environment variables without hardcoded secrets

## version/2.7.3 (2026-11-20)

- docs(plans): mark backend assisted auth and desktop loopback plan as completed
- feat(frontend): implement desktop OAuth loopback and Keychain credential persistence
- feat(backend): implement backend/oauth module and auth exchange endpoints
- docs(plan): add architecture plan for backend-assisted auth api and desktop loopback
- docs(plan): specify macOS Keychain and encrypted vault for desktop token storage
- docs(plan): add architecture plan for desktop JVM Google OAuth loopback sign-in
- fix(frontend): update desktop and terminal mainClass to dev.fnc314.aijobtracker namespace
- attempts to resolve crashing ktlint plugin in AS
- file format
- file format

## version/2.7.2 (2026-11-20)

- AS fixes
- chore(gradle): sort bundles section alphabetically in libs.versions.toml
- feat(gradle): decouple local project catalog into local.versions.toml
- chore(release): unify repository version to 2.7.2 across catalog and subprojects
- fixes setup instructions
- package alignment
- restores build_docs_site.py

## version/2.7.1 (2026-11-20)

- new .githooks

## version/2.7.0 (2026-11-19)

- enforcement of naming convention
- updates gradle and some other deps in mise (bun, gcloud, firebase)
- refactor(frontend): align top-level destination to Apply and drop Enum suffix
- feat(records,backend,frontend): refactor company logo sub-object and fix metrics calculation
- fix(frontend): resolve three compiler warnings
- docs(plan): align fix-company-metrics-defect plan with canonical TEMPLATE.md format
- stashed changes
- ai-apply; backend fixes
- refactor(email): harden pipeline with html stripping, label preservation, and otp filtering
- build and style fixes
- fixes logs
- feat(frontend): add collapsible job application sections with animated chevron
- fix(frontend): map SUBMITTED and lifecycle aliases to TrackerStatus in core-data
- fix(tasks): correct search:apply argument handling and delegation
- fix(report): output html report to reports/dashboard/ instead of legacy ui/ directory
- feat(tasks): restore functional mise tasks to Kotlin CLI, add proposals edit, and prune obsolete migrations
- email mise tasks
- feat(tasks): migrate all mise tasks to .zsh and standardize GitHub Actions workflows to use zsh

## version/2.6.0 (2026-11-17)

- docs(release): document version 2.6.0 release and RM-001 completion in CHANGELOG
- chore(archive): move legacy lib directory to archive/lib
- docs(tasks): regenerate task documentation for shell task wrappers
- feat(migration): complete RM-001 100% Kotlin migration, archive scripts, convert mise tasks to shell, remove Python from mise.toml
- docs(plans): record and index rm-001 domain scripts and lead plan
- feat(tracker): port lead command to Kotlin, archive alignment, salary, and proposals scripts, bump RM-001 to 90%
- renamed files
- docs(plans): complete 195419-rm-001-next-slices-plan
- feat(tracker): migrate export command to Kotlin, archive superseded scripts, bump RM-001 to 85%
- style(roadmap): add blank lines between metadata fields for GitHub markdown rendering
- docs(plans): complete 193505-rm-001-chipping-away-plan and bump roadmap to 80%
- feat(salary): implement SalaryBenchmarkEngine and SalaryCommand in Kotlin
- chore(plans): standardize plan filenames to kebab-case and update template
- feat(cli): migrate proposals management to Kotlin and convert mise tasks
- chore(rm-001): archive one-off migration scripts and bump completion to 75%
- fix(email): prioritize scripts over legacy lib and stage pending proposals
- fix(records): add Pinterest application to tracker, relocate artifacts, and update UNRESOLVED bottom table
- fix(records): add Lyft application to tracker, relocate artifacts, and update UNRESOLVED bottom table
- fix(records): resolve Thomson Reuters and The Washington Post company aliases and add resolved applications
- ci(deploy): configure Workload Identity Federation for Cloud Run backend deployment
- *...and 3 additional commits omitted*

## version/2.5.2 (2026-11-16)

- firestore.rules
- fix(auth,android): configure dedicated debug keystore and update server client ID for dev-fnc314-ai-job-tracker
- docs(android): add adb logcat diagnostics for AIJT and Firebase auth
- refactor(logging): standardize Android log calls and AppLogger default tag to AIJT
- fix(widgets): migrate rememberTransformableState to non-deprecated 4-arg lambda
- fix(ios): update bundle identifier to dev.fnc314.aijobtracker
- feat(infra): migrate GCP and Firebase projects to dev-fnc314-ai-job-tracker
- mise.toml format
- adds firebase and gcloud deps
- feat(security,frontend): implement backend api auth, in-repo encrypted credentials, and network config
- feat(mobile,backend): implement mobile migration, on-device PDF rendering, and Cloud Run backend
- feat(arch): standardize SAM fun interfaces and operator invoke pattern

## version/2.5.1 (2026-11-16)

- fix(docs): resolve all remaining KDoc link references in Factory, Logging, Widgets, and AppNavigator
- fix(docs): resolve all remaining cross-module KDoc link references in frontend
- fix(docs): resolve broken KDoc links across core modules
- fix(build): add kotlin.native.ignoreDisabledTargets to suppress CI simulator warnings
- fix(build): remove unused ExperimentalPathApi opt-in and suppress experimental AGP warnings
- fix(build): suppress generic AGP SDK location warnings in gradle.properties
- fix(docs): wire all 50 monorepo modules into Dokka aggregation and inject brand favicon
- resolved some unresolved.md

## version/2.5.0 (2026-11-16)

- feat(docs): overhaul Dokka integration to reflect multi-build architecture and nested README frontpieces

## version/2.1.0 (2026-11-16)

- fix(docs): add brand favicon and apple touch icons to public docs site
- docs(readme): add vector brand logo to header banner
- feat(ui): add categorized sections, sticky headers, jump navigation, and scroll stabilization
- feat(ui): add interactive title dropdown summary widget to top app bar
- feat(branding): design cross-platform logo and update app identifiers
- chore: remove obsolete launchd deploy directory
- deletes

## version/2.0.0 (2026-11-15)

- docs(plans): mark naming inconsistencies and alignment plan as completed in registry
- docs(site): bump public documentation landing badge to version/2.0.0 and update branding to AI Job Tracker
- refactor(build): update rootProject names to ai-job-tracker and verify clean Dokka docs site
- refactor(frontend): align packages, directories, and CMP resources to dev.fnc314.aijobtracker.frontend
- refactor(backend,internal): align packages and directories to dev.fnc314.aijobtracker
- refactor(records): align records proto and parser packages and directories to dev.fnc314.aijobtracker.records
- refactor(plugins): migrate gradle tools and plugins to dev.fnc314.aijobtracker with directory alignment
- docs(plans): record approved naming inconsistencies and alignment plan
- fix(guards): allow !.env.ci in ALLOWED_IGNORE_NEGATIONS

## version/1.0.0 (2026-11-15)

- fix(docs): update TimestampConverter reference to fromRemote in Dokka kdoc
- fix(env): use portable {{env.HOME}} for ANDROID paths in mise.toml
- ci: fix GRADLE_USER_HOME in .env.ci without quotes
- ci: set ANDROID_SDK_ROOT and GRADLE_OPTS in .env.ci
- ci: add .env.ci, pass --stacktrace to docs:generate, and load .env.ci in workflow
- chore(ci): include gradle init.d script, accept android licenses, and fix frontend settings
- fix(ci): configure Android SDK paths and user home directly without deprecated tools package
- feat(gradle): enable TYPESAFE_PROJECT_ACCESSORS feature preview and configure Android SDK in CI
- fix(frontend): remove duplicate legacy dokka configuration block from frontend/build.gradle.kts
- fix(gradle): declare repositories in subsystem and project-plugins settings.gradle.kts
- fix(gradle): add google() and mavenCentral() repositories to root and frontend pluginManagement
- fix(backend): replace type-safe projects accessors with project() dependencies for composite build compatibility
- fix(records): use project(":records-proto") instead of projects.recordsProto for safe standalone evaluation
- fix(env): remove redundant hardcoded JAVA_HOME in mise.toml so mise java plugin automatically provides it
- fix(env): scope macos-specific JAVA_HOME and ANDROID paths in mise.toml
- fix(env): remove corrupted encrypted COMPOSIO_API_KEY from mise.toml (loaded via .env.local)
- fix(ci): selectively install mise tools without requiring age decryption key
- docs(plan): mark public documentation and release plan completed
- feat(release): add GitHub Pages workflow, site assembler, and release automation task
- feat(docs): migrate dokka aggregation to root and streamline task docs
- *...and 367 additional commits omitted*
