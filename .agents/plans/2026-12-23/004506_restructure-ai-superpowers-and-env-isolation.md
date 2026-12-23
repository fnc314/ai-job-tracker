# Implementation Plan: Restructure AI Superpowers, Opt-In Skills, and Local Environment Isolation

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 3c9a7dc0-41cc-463d-9ddd-a4822f3e7ce8  

---

## 1. Executive Summary & Goals

Loading Junie CLI, Antigravity (`agy-cli`), and Antigravity IDE in this repository currently triggers a massive overload of skills, plugins, and MCP tools—pushing preliminary `/context` to **2x the allotted amount**—due to two compounding issues:

1. **Local environment bloat (`~/`):**
   - `~/.agents/skills/` contains **310 skills** (37 `firecrawl*` + ~250 unrelated domain skills).
   - Parallel global skill directories hold another **78 skills** (`~/.gemini/skills`: 32, `~/.claude/skills`: 34, `~/.junie/skills`: 12).
   - `~/.gemini/config/plugins/` loads **19 global plugins** (including `ai-job-tracker` which duplicates this repo's `AGENTS.md` and skills, plus `firecrawl`, `cloudflare`, `data-agent-kit-plugin`, `google-cloud-developer`, `modern-web-guidance-plugin`, etc.).
   - Global MCP configs (`~/.gemini/antigravity/mcp_config.json`, `~/.gemini/settings.json`, `~/.junie/mcp/mcp.json`, `~/.claude/settings.json`) load 10+ MCP servers and 6+ plugins across every workspace.
2. **Repository-level sprawl & duplication:**
   - **Single-model bias** in `GEMINI.md` (hardcoded `gemini-4-*` model IDs) and `.agents/agents/gemini-research-expert.md`.
   - **Non-canonical root files & duplicates:** Root `/JUNIE.md` duplicates `.junie/AGENTS.md`; `.claude/commands/*.md` and `.claude/skills/{job-application-assistant,job-scraper,job-search,upskill}` contain tracked copies instead of pointing canonically to `.agents/`.
   - **Committed symlink farms:** Running `skills add` created 5 parallel symlink trees committed to git (`.junie/skills/`, `.claude/skills/`, `.continue/skills/`, `.qwen/skills/`, and root `skills/`), even though `.junie/config.json` already points directly to `../.agents/skills`.
   - **Uninvoked skills & always-on external tooling:** `mise.toml` installs `npm:firecrawl-cli` and `npm:modern-web-guidance` unconditionally, and `skills-lock.json` pins 27 external skills—including one-off migration skills that the repository itself does not invoke.

This plan executes in **two ordered phases**:

- **Phase 1 (Global Environment First):** Prune and clean `~/` global skills/MCPs with a backup, and install a confirmation safeguard that blocks accidental global (`-g` / `--global`) skill installs.
- **Phase 2 (Repository Restructuring):** Scrub single-model bias while preserving a **model-agnostic cost/effort routing table** in `AGENTS.md`, enforce canonical `.agents/` redirections, trim `skills-lock.json` to only repo-consumed skills, gate third-party enhancement tools behind explicit `mise run skills:install` flags, and expose simple `mise` convenience aliases.

---

## 2. Phase 1: Global Environment Pruning, Cleanup & Safeguards

> [!IMPORTANT]
> Phase 1 runs **before** any git-tracked repository changes so your local environment is clean and isolated first.

### 2.1 Backup & Prune Global Skills, Plugins & MCPs (`~/`)

1. Back up all existing global skill directories and Antigravity plugins:

   ```zsh
   mkdir -p ~/ai/skills/backups && tar -czf ~/ai/skills/backups/$(date +%Y%m%d).tar.gz \
     ~/.agents/skills ~/.junie/skills ~/.gemini/skills ~/.claude/skills ~/.gemini/config/plugins 2>/dev/null
   ```

2. Clear bloated/stale global skill directories so agents rely on per-repository `./.agents/skills`:

   ```zsh
   rm -rf ~/.agents/skills/*
   rm -rf ~/.junie/skills/*
   rm -rf ~/.gemini/skills/*
   ```

3. **Prune global Antigravity plugins (`~/.gemini/config/plugins/`):** Remove unused/duplicate global plugins—especially `ai-job-tracker` (which duplicates this repo's rules/skills), `firecrawl`, `cloudflare`, `data-agent-kit-plugin`, and `modern-web-guidance-plugin`—to immediately slash Antigravity / Antigravity IDE `/context` down to bare essentials.
4. **Trim global MCP servers:** Review `~/.gemini/settings.json` and `~/.gemini/antigravity/mcp_config.json` to disable/remove heavy global MCP servers (`firecrawl`, `datacloud_*_remote`, etc.) that should only be enabled per-project or on demand.

### 2.2 Global-Install Safeguard (`scripts/skills-safe.zsh`)

- #### [NEW] `scripts/skills-safe.zsh`

  - Wrapper around `mise exec -- skills "$@"` that inspects arguments for `-g` or `--global`.
  - If `-g` / `--global` is detected, prints a clear warning explaining that global installs pollute all workspaces and prompts for explicit interactive confirmation (`y/N`) before proceeding (aborting with exit code `1` if declined or non-interactive).

- #### [MODIFY] `mise.toml`

  - Wire `[shell_alias]`:
    - `junie = "mise exec -- junie"` (existing)
    - `skills = "scripts/skills-safe.zsh"` (new safeguard)

### 2.3 System Wide Cloud Drive Synchronizations

Google Drive for Desktop is mounted at `~/Library/CloudStorage/GoogleDrive-fnc314@gmail.com`. Because Google Drive for Desktop has no supported CLI to register a new "My Mac" watched folder, choose one of:

- **Option 1 — Symlink into My Drive (automated, scriptable):**

  ```zsh
  mkdir -p "$HOME/Library/CloudStorage/GoogleDrive-fnc314@gmail.com/My Drive/ai-backups/skills"
  mkdir -p ~/ai/skills
  ln -sfn "$HOME/Library/CloudStorage/GoogleDrive-fnc314@gmail.com/My Drive/ai-backups/skills" ~/ai/skills/backups
  ```

- **Option 2 — My Mac watched folder (manual UI):** Keep `~/ai/skills/backups` as a regular local directory and add it in **Google Drive → Settings → Preferences → My Mac → Add folder**.

---

## 3. Phase 2: Git-Tracked Repository Restructuring

### A. Model-Agnostic Cost/Effort Routing & Single-Model Scrub

#### [MODIFY] `AGENTS.md`

- Add a **model-agnostic Workload Effort & Cost Routing** table (moved from `GEMINI.md` and generalized) so any harness/orchestrator can route autonomous work and subagents to the most cost-efficient tier:
  - **High / Complex** (`apply.md`, `interview.md`, `job-application-assistant`)
  - **Medium / Standard** (`setup.md`, `add-portal.md`, `add-template.md`, `expand.md`, `upskill`, `rank.md`, `outcome.md`, `gmail-sync.md`, `notion-sync.md`, `html-report.md`, `job-search`, `job-scraper`, `job-tracker`, `composio`)
  - **Low / Fast / High-Volume** (`scrape.md`, `reset.md`, and the 12 `*-search` portal skills)
- Strip the 100+ lines of empty `[YOUR_NAME]` / `[SKILLS]` candidate-profile template boilerplate at the bottom of `AGENTS.md` (the real profile lives in `.agents/skills/job-application-assistant/01-candidate-profile.md`) to cut project-level `/context` overhead.

#### [MODIFY] `GEMINI.md`

- Remove the hardcoded `gemini-4-neon-*` / `gemini-4-carbon-*` / `gemini-4-hydrogen-*` model IDs and duplicated command/skill matrix.
- Keep `GEMINI.md` as `@AGENTS.md` plus:
  - A **thin `agy-cli` / `gemini-cli` tier-to-`subagent_model` mapping** (`High / Complex` → `pro`, `Medium / Standard` → `flash`, `Low / Fast / High-Volume` → `flash_lite`) referencing the canonical Workload Effort & Cost Routing table in `AGENTS.md`, so `agy-cli` and `gemini-cli` stay cost-effective across `/model` tiers without hardcoding transient model IDs.
  - The `/artifact` exposure rule.

#### [RENAME] `.agents/agents/gemini-research-expert.md` → `.agents/agents/research-expert.md`

- Remove the `gemini-` prefix and scrub any Gemini-specific model directives inside the prompt.
- Update references in `.agents/README.md` and any `.agents/commands/` or `.agents/skills/` files.

#### [MODIFY] `CODEX.md`, `OPENCODE.md`, `CLAUDE.md`

- Trim duplicated quickstart prose and ensure each root file is a minimal `@AGENTS.md` pointer directing the harness to `.agents/README.md`, `.agents/commands/`, and `.agents/skills/`.

---

### B. Canonical `.agents/` Redirections & Symlink Farm Cleanup

#### [DELETE] `JUNIE.md`

#### [MODIFY] `.junie/AGENTS.md`

- Migrate the Junie CLI theme instructions (`Red` and optional `dark-explicit.json`) from root `/JUNIE.md` into `.junie/AGENTS.md`.
- Delete `/JUNIE.md` so `.junie/AGENTS.md` is the single canonical Junie entry point.

#### [MODIFY] `.claude/`

- Keep `.claude/CLAUDE.md` as a thin canonical pointer to `AGENTS.md` and `.agents/`.
- Remove duplicated tracked files under `.claude/commands/*.md` and `.claude/skills/{job-application-assistant,job-scraper,job-search,upskill}/` (verifying first that `.agents/commands/` and `.agents/skills/` have the latest content).

#### [DELETE + GITIGNORE] Duplicate Symlink Farms

- Remove the 5 committed symlink trees generated by `skills add`:
  - `.junie/skills/` (`.junie/config.json` already sets `"skill-locations": ["../.agents/skills"]`)
  - `.claude/skills/`
  - `.continue/skills/`
  - `.qwen/skills/`
  - `skills/` (root)
- Add those generated agent-specific symlink directories to `.gitignore` so future `skills add` runs never pollute git or duplicate `.agents/skills/`.

---

### C. Trimmed `skills-lock.json` & Third-Party Tool Flags

#### [MODIFY] `skills-lock.json`

- Trim `skills-lock.json` to **only** the specific external skills actually invoked by the repository's workflows.
- Remove one-off migration skills and uninvoked third-party skills (`kotlin-tooling-agp9-migration`, `kotlin-tooling-cocoapods-spm-migration`, `kotlin-native-swift-export-migration`, `kotlin-tooling-immutable-collections-0-5-x-migration`, `kotlin-tooling-kotlin-toolchain`, `di-migration`, etc.).

#### [MODIFY] `mise.toml`

- Remove `"npm:modern-web-guidance"` and `"npm:firecrawl-cli"` from default `[tools]` so cloning the repo does not pull Firecrawl into every user's environment.
- Keep `"npm:skills"` and project-scoped `[settings.skills]` (`dir = "./.agents/skills"`).
- Document and expose convenience `[shell_alias]` entries (`junie`, `skills`) so users never have to memorize raw `mise exec -- ...` invocations.

#### [NEW] `.config/mise/tasks/skills/install.zsh`

- Add a documented, flag-driven Mise task (`mise run skills:install`) mirroring how job-source flags work (`--linkedin`, etc.), with flags strictly for **third-party enhancement tools**:
  - `--firecrawl`: `firecrawl`, `firecrawl-scrape`, `firecrawl-search`, `firecrawl-job-postings`
  - `--tavily`: `tavily-search` (gated behind `TAVILY_API_KEY`)
  - `--composio`: `composio-cli`
  - `--firebase`: `firebase-firestore`, `firestore-rules-creation`, `firebase-auth-basics`
  - `--koin`: `koin`, `koin-setup`, `koin-diagnose`
  - `--android`: `adaptive`, `navigation-3`, `r8-analyzer`, `android-cli`
  - `--gradle`: `gradle-best-practices`, `gradle-wrapper-upgrade`
  - `--dry-run`: print exact `skills add` commands without executing.
- All installs target `./.agents/skills` only (`-y --no-telemetry`, never `-g`).

#### [MODIFY] `.agents/mcp/README.md` & `.agents/README.md`

- Document the `mise run skills:install` third-party flags, `mise` aliases (`junie`, `skills`), and required env vars (`FIRECRAWL_API_KEY`, `TAVILY_API_KEY`).
- Clarify that MCP servers are **never** auto-installed by the repo; users opt in per harness using `.agents/mcp/README.md`.

---

## 4. Verification Plan

### Automated Checks

```zsh
# 1. Confirm global skills are pruned and safeguard blocks -g without confirmation
ls -1 ~/.agents/skills | wc -l
echo "n" | scripts/skills-safe.zsh add -g example/skill || echo "Safeguard blocked global install OK"

# 2. Confirm root JUNIE.md is gone and .junie/AGENTS.md exists
test ! -f JUNIE.md && test -f .junie/AGENTS.md

# 3. Confirm no duplicated symlink farms remain tracked
git ls-files .junie/skills .claude/skills .continue/skills .qwen/skills skills

# 4. Confirm no hardcoded gemini-4-* model IDs remain in root agent docs
rg "gemini-4-" GEMINI.md AGENTS.md CLAUDE.md CODEX.md OPENCODE.md .junie/AGENTS.md .agents/README.md

# 5. Dry-run the new third-party tool flags
mise run skills:install --firecrawl --tavily --dry-run

# 6. Run repo lint & checks
mise run lint
```

### Manual Verification

- Launch `junie` (via `mise` alias) from the repo root and confirm Junie loads `.junie/AGENTS.md` and `../.agents/skills` only, with minimal MCP tools.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/004506_restructure-ai-superpowers-and-env-isolation.md`
- [x] Registry `README.md` row added (`Draft / Proposed`)
- [ ] Execute Phase 1 (global cleanup + safeguard)
- [ ] Execute Phase 2 (repo restructuring + verification)
- [ ] Update plan status to `Completed` and create walkthrough artifact
