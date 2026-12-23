@AGENTS.md

## `agy-cli` / `gemini-cli` Effort-to-Model Tier Mapping

Route autonomous work and subagents using the canonical **Workload Effort & Cost Routing** table in `AGENTS.md`, mapped to `subagent_model`:

| Effort Tier (`AGENTS.md`) | `subagent_model` |
| :--- | :--- |
| **High / Complex** | `pro` |
| **Medium / Standard** | `flash` |
| **Low / Fast / High-Volume** | `flash_lite` |

## Plan Exposure via `/artifact` (`agy-cli`)

Whenever creating or updating a `/plan` (adhering to [`.agents/plans/README.md`](.agents/plans/README.md) and [`.agents/plans/TEMPLATE.md`](.agents/plans/TEMPLATE.md)), `agy-cli` MUST also expose the plan through the `/artifact` interface:

1. **Persist the canonical plan** in the target `.agents/plans/` directory (`<plans-dir>/YYYY-MM-DD/HHMMSS_<plan-name>.md`) using [`.agents/plans/TEMPLATE.md`](.agents/plans/TEMPLATE.md) and register/synchronize its status in that directory's `README.md`.
2. **Expose as a user-facing artifact** by writing the plan to the active conversation's artifact directory (`<appDataDir>/brain/<conversation-id>/HHMMSS_<plan-name>.md`) via `write_file` with `ArtifactMetadata` (`UserFacing: true`, `RequestFeedback: true` when awaiting approval, and a concise `Summary`) so it is accessible via `/artifact`.
3. **Keep both in sync** whenever the plan is revised or its status changes.
