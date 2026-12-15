@AGENTS.md
<!-- Gemini CLI / Antigravity configuration: funnels directly to AGENTS.md (canonical single source of truth) -->

## Model Routing & Optimization (Gemini / Antigravity)

When delegating a command or skill via `invoke_subagent`, pass the corresponding `subagent_model` (`pro`, `flash`, `flash_lite`) to automatically funnel the task into the optimal model tier.

| `/model` Entry | `subagent_model` | Commands (`.agents/commands/`) | Skills (`.agents/skills/`) |
| :--- | :--- | :--- | :--- |
| `gemini-4-neon-high` | `pro` | `apply.md`, `interview.md` | `job-application-assistant` |
| `gemini-4-neon-medium` | `pro` | `setup.md`, `add-portal.md`, `add-template.md`, `expand.md` | `upskill` |
| `gemini-4-carbon-medium` | `flash` | `rank.md` | — |
| `gemini-4-carbon-low` | `flash` | `outcome.md`, `gmail-sync.md`, `notion-sync.md`, `html-report.md` | `job-search`, `job-scraper`, `job-tracker`, `composio` |
| `gemini-4-hydrogen-low` | `flash_lite` | `scrape.md`, `reset.md` | `ashby-search`, `freehire-search`, `greenhouse-search`, `hn-hiring-search`, `icims-search`, `lever-search`, `linkedin-search`, `remoteok-search`, `smartrecruiters-search`, `taleo-search`, `workable-search`, `workday-search` |

## Plan Exposure via `/artifact` (`agy-cli`)

Whenever creating or updating a `/plan` (adhering to [`.agents/plans/README.md`](.agents/plans/README.md) and [`.agents/plans/TEMPLATE.md`](.agents/plans/TEMPLATE.md)), `agy-cli` MUST also expose the plan through the `/artifact` interface:

1. **Persist the canonical plan** in the target `.agents/plans/` directory (`<plans-dir>/YYYY-MM-DD/HHMMSS_<plan-name>.md`) using [`.agents/plans/TEMPLATE.md`](.agents/plans/TEMPLATE.md) and register/synchronize its status in that directory's `README.md`.
2. **Expose as a user-facing artifact** by writing the plan to the active conversation's artifact directory (`<appDataDir>/brain/<conversation-id>/HHMMSS_<plan-name>.md`) via `write_file` with `ArtifactMetadata` (`UserFacing: true`, `RequestFeedback: true` when awaiting approval, and a concise `Summary`) so it is accessible via `/artifact`.
3. **Keep both in sync** whenever the plan is revised or its status changes.
