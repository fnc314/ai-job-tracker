---
framework_version: 6.10.1
---

# Agent Guidelines: AI Job Search

This workspace is structured to manage job search activities, scraper tools, CVs, cover letters, and interview preparation.

## Role

This repo is a job application workspace. The AI agent acts as a career advisor and application assistant for the candidate, helping with:

1. **Job fit evaluation** - Assess job postings against the candidate's profile (skills, experience, behavioral traits)
2. **CV tailoring** - Adapt existing Typst CV templates (`templates/cv/typst/resume.typ`) to target specific roles
3. **Cover letter writing** - Draft targeted cover letters using Typst templates (`templates/cover-letters/typst/letter.typ`)
4. **Interview preparation** - Prepare answers, questions, and talking points for interviews
5. **Career strategy** - Advise on positioning and personal branding

## Repo Structure

- `templates/typst/` - Shared Typst design tokens (`tokens.typ`)
- `templates/cv/typst/` - Typst CV templates (`resume.typ`, `main_example.typ`)
- `templates/cover-letters/typst/` - Typst cover letter templates (`letter.typ`, `cover_example.typ`)
- `.agents/skills/job-application-assistant/` - Methodology reference files and gitignored local Candidate Profile (`01-candidate-profile.md`, seeded from `*.example.md`)
- `.agents/commands/` - Workflow commands and shared rules for the application process
- `.agents/skills/` - Job search CLI tools

## Canonical Workflow Specifications

The step-by-step instructions and triggers for tasks (setup, scrape, rank, apply, upskill, interview) are defined in the `.agents/commands/` directory.

- Read `.agents/skills/job-application-assistant/01-candidate-profile.md` for the candidate's detailed identity, education, experience, and technical skills.
- Read `.agents/commands/` and `.agents/skills/job-application-assistant/` for workflow steps and verification checklists for all generated documents.
- Portal Search Skills: Job-portal search CLIs live under `.agents/skills/` in the portable Agent Skills format.

## Coding Style & Architecture Standards (MANDATORY)

### 1. Explicit Visibility & KDoc Requirements (Repo-Wide)

- **Explicit Visibility**: Every Kotlin declaration across all production subsystems (`records`, `backend`, `frontend`, `gradle/tools`) must declare an explicit visibility modifier (`public`, `internal`, `protected`, or `private`), excluding `override` declarations and interface members.
- **KDoc for Non-Private Declarations**: Every declaration more visible than `private` (`public`, `internal`, `protected`, and interface members — including classes, interfaces, objects, companion objects, functions, and properties) must have descriptive, complete KDoc documentation.
- **Expect / Actual Declarations**: Both `expect` and `actual` declarations require full KDoc documentation explaining their platform-agnostic contract and platform-specific behaviors.
- **Interfaces & API Contracts**: All `interface` definitions and API-exposed members must document behavior, parameters, and return types. This is verified continuously via Konsist architectural tests.

### 2. Compose Modifier & Formatting Conventions

- **Modifier Parameter**: Composable functions that emit UI must accept a `modifier: Modifier = Modifier` parameter placed as the first optional parameter.
  - In Kotlin Multiplatform (KMP), specify the default value (`modifier: Modifier = Modifier`) on the `expect fun`, and omit default values on `actual fun` (inherited per Kotlin compiler rules).
- **Two-Space Indentation**: All Kotlin and build script code must use 2-space indentation, adhering to root `.editorconfig`.
- **Global Theme Tokens (No Literal Constants)**:
  - Do NOT hardcode literal sizes, spacings, or dimensions (e.g. `16.dp`, `24.dp`, `20.dp`) in `Modifier` chains or layout arrangements.
  - Migrate and bind all layout dimensions to centralized design tokens:
    - Spacing / Padding: `MaterialTheme.spacing.<token>` (`micro`, `small`, `medium`, `large`, etc.).
    - Icon / Component Sizes: `MaterialTheme.iconSizes.<token>` or `MaterialTheme.componentSizes.<token>`.
    - Typography & Colors: `MaterialTheme.typography.*` and `MaterialTheme.colorScheme.*`.

### 3. Static Analysis & Verification

- **Detekt**: Detekt is configured across all subprojects via convention plugins referencing the central rules in `config/detekt/detekt-*.yml`. Run `mise run dev:detekt` before committing.
- **Konsist**: Konsist architectural and standards tests under `tests/` enforce repo-wide explicit visibility, KDoc coverage for all non-`private` declarations, naming conventions, and layer boundaries. Both `tests/standards` and `tests/architecture` disable Gradle up-to-date/build-cache skipping (`outputs.upToDateWhen { false }`, `outputs.cacheIf { false }`), and `mise run dev:konsist` runs with `--rerun-tasks --no-build-cache` so assessments are never skipped.
- **Arbitre**: GitHub Actions workflows under `.github/workflows/` are linted via `mise run dev:arbitre` (`arbitre --profile correctness --color --debug --verbose`, with pyflakes/shellcheck integration) and included in `mise run dev:lint` / `mise run dev:check`.

## Release & Changelog Protocol (MANDATORY)

- `CHANGELOG.md` is organized by `## version/X.Y.Z (YYYY-MM-DD)` sections (newest first), listing non-merge commit subjects as a simple bullet list truncated at **20 commits per release** with the omitted commit count on the **21st bullet** (`- *...and <N> additional commits omitted*`).
- `CHANGELOG.md` is automatically rendered to `https://ai-job-tracker.fnc314.dev/changelog/index.html` by the Gradle `BuildDocsSiteTask` and linked from the landing page on every `version/*` tag push via `.github/workflows/docs-site.yml`.
- Standard release workflow:
  1. Commit all feature/fix changes cleanly with a thorough commit message.
  2. Run `mise run admin:release <X.Y.Z>` (or `--minor` / `--patch`), which runs `scripts/generate_changelog.py --next-version <X.Y.Z>`, bumps `gradle/local.versions.toml` and `gradle.properties`, commits the release bump + `CHANGELOG.md`, creates annotated tag `version/X.Y.Z`, and pushes both branch and tag to `origin`.

## Workload Effort & Cost Routing

Route autonomous work and subagents to the most cost-efficient model tier for the workload:

| Effort Tier | Commands (`.agents/commands/`) | Skills (`.agents/skills/`) |
| :--- | :--- | :--- |
| **High / Complex** | `apply.md`, `interview.md` | `job-application-assistant` |
| **Medium / Standard** | `setup.md`, `add-portal.md`, `add-template.md`, `expand.md`, `rank.md`, `outcome.md`, `gmail-sync.md`, `notion-sync.md`, `html-report.md` | `upskill`, `job-search`, `job-scraper`, `job-tracker`, `composio-cli` |
| **Low / Fast / High-Volume** | `scrape.md`, `reset.md` | `ashby-search`, `freehire-search`, `greenhouse-search`, `hn-hiring-search`, `icims-search`, `lever-search`, `linkedin-search`, `remoteok-search`, `smartrecruiters-search`, `taleo-search`, `workable-search`, `workday-search` |
