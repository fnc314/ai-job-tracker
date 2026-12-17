# Implementation Plan: Self-Sufficient Skills & MCP Curation via `mise` + `skills-lock.json`

**Status:** Completed  
**Date:** 2026-12-17  
**Target:** repository-wide  
**Harness:** Antigravity (orchestrator) + Junie CLI (executor)  
**Model:** Claude Opus 5.5 (Low)  
**Session:** 62cb553a-2c9f-473c-a7c8-0d2a449e16bb  

---

## 1. Executive Summary & Goals

Make the repository **fully self-sufficient** for agent skills: no references to home-directory roots (`~/.agents/skills`, `~/.gemini/skills`, plugin dirs). Every skill the repo needs lives in `./.agents/skills`, is either repo-authored, `mise`-synced (tool-bundled), or installed via `npm:skills` and pinned in a **committed** `skills-lock.json`.

Curate the full system inventory (~310 `~/.agents/skills`, 32 `~/.gemini/skills`, plugin skills, and the MCP servers) down to only what **genuinely and meaningfully serves this repo's goal**: a Kotlin Multiplatform + Gradle + Ktor/Cloud Run + Firestore + Mise job-search tracker (scrape → rank → apply → track → interview).

**Decisions (from user):**

1. Un-ignore and commit `skills-lock.json`.
2. Remove all root-directory references; `.agents/skills.json` becomes project-scoped only (or is deleted if fully superseded by `skills-lock.json`).
3. Optimize both skills **and** MCP tool exposure toward the repo goal.
4. Delegate nearly all work to **Junie CLI**; AGY only orchestrates and verifies.
5. Use `jq` (not Python) for verification.

---

## 2. Execution Model

```mermaid
flowchart LR
  AGY["AGY: launch + verify only"] --> J1["Junie 1: curate + resolve sources"]
  J1 --> J2["Junie 2: install via mise exec -- skills add, write skills.json, gitignore"]
  J2 --> J3["Junie 3: MCP curation recommendations + docs"]
  J3 --> AGY2["AGY: jq checks + git diff review"]
```

Each Junie run is non-interactive: `junie --task "<task>"` from the repo root.

---

## 3. Curated Set

| Category | Keep | Source strategy |
| :--- | :--- | :--- |
| Repo-authored | 12 `*-search` portals, `job-application-assistant`, `job-scraper`, `job-search`, `job-tracker`, `upskill` | Already in `./.agents/skills` (tracked in git) |
| Koin / DI | `koin`, `koin-setup`, `koin-diagnose`, `di-migration` | Already in `skills-lock.json` (`InsertKoinIO/koin-skills`) |
| Mise-synced tools | `fnox`, `usage` | `[settings.skills]` auto-sync from `mise.toml` tools |
| Gradle / Kotlin / KMP | `gradle-best-practices`, `gradle-wrapper-upgrade`, `kotlin-tooling-agp9-migration`, `kotlin-tooling-native-build-performance`, `kotlin-tooling-cocoapods-spm-migration`, `kotlin-native-swift-export-migration`, `kotlin-tooling-kotlin-toolchain`, `kotlin-tooling-immutable-collections-0-5-x-migration` | `skills add` from upstream, locked |
| Android / Compose | `adaptive`, `navigation-3`, `r8-analyzer`, `styles`, `android-cli` | `skills add` from upstream and locked, except `styles`, vendored from the local Gemini installation |
| Firebase / GCP | `firebase-firestore`, `firestore-rules-creation`, `firebase-auth-basics`, `google-cloud-recipe-auth` | `skills add` from upstream, locked |
| Web data / Jobs | `firecrawl`, `firecrawl-scrape`, `firecrawl-search`, `firecrawl-job-postings`, `fresh-job-search`, `offer-salary-benchmark` | `skills add` from upstream, locked |
| Integrations | `composio-cli` | `skills add`, locked |

**Dropped:** `mise`, `resume-keyword-optimizer`, `interview-prep-pack-from-the-company-s-own-words`, JPA, Java→Kotlin, Gradle→Kotlin-toolchain migrations/plugin authoring, Chrome extensions, modern-web-guidance, SEO/QA/design-clone/build-* Firecrawl, trademark clearance, startup runway, funding shortlist, all Cloudflare, Wear OS, XML→Compose, and the ~250 unrelated domain skills (sports, agriculture, finance, etc.).

**Skills with no resolvable upstream** (`skills find` fails): Junie reports them; they are either vendored into `./.agents/skills` (committed) or dropped — Junie lists which in its summary for user sign-off.

**MCP curation (recommendation only, no global config edits):** Junie produces `docs/agents/mcp-curation.md` classifying servers — Keep: `gmail`, `composio`, `firecrawl`, `tavily`, `google-developer-knowledge`, `kotzilla`, `jetbrains_air_ide`; Situational: `chrome-devtools-mcp`; Drop for this repo: duplicate `google-cloud-developer_developer-knowledge`. Any project-level MCP config file (if one exists in-repo) is updated accordingly.

---

## 4. Proposed Changes

#### [MODIFY] `.gitignore`

Remove line 48 `skills-lock.json`.

#### [MODIFY or DELETE] `.agents/skills.json`

Remove the `~/.agents/skills` entry. If the `skills` CLI/agents need a manifest, replace with a project-relative entry (`./.agents/skills`); otherwise delete the file since `skills-lock.json` + git-tracked dirs are authoritative.

#### [MODIFY] `skills-lock.json` + [NEW] `./.agents/skills/<installed>/`

Via `mise exec -- skills add <source> --skill <name> -y --agent <agents> --no-telemetry` for each curated external skill.

#### [VERIFY] `mise.toml`

`"npm:skills" = "1.11.0"` already present; Junie only adds `mise` to auto-sync if not already provided by the `mise` tool itself.

#### [NEW] `docs/agents/mcp-curation.md`

MCP keep/drop rationale.

---

## 5. Verification Plan (AGY, `jq`-based)

```zsh
# 1. No home-dir references remain
! jq -e '.. | strings | select(test("^~|^/Users/"))' .agents/skills.json 2>/dev/null

# 2. Every locked skill exists on disk
jq -r '.skills | keys[]' skills-lock.json | while read s; do
  [[ -f ".agents/skills/$s/SKILL.md" ]] || echo "MISSING: $s"
done

# 3. Lockfile reproducible and tracked
mise exec -- skills install --frozen-lockfile
git check-ignore skills-lock.json && echo "STILL IGNORED" || echo "tracked OK"

# 4. Tooling sane
mise config explain && mise ls --current | grep skills
```

Manual: review `git diff --stat` and Junie's dropped/vendored list.

---

## 6. Bookkeeping

- [x] Plan persisted and registered in `README.md`
- [x] User approval
- [x] Junie runs 1–3 complete
- [x] AGY `jq` verification passes
- [x] Single commit + `git push origin main`
- [x] Walkthrough artifact
