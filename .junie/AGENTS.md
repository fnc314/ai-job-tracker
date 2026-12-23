# Junie

Shared agent instructions are in `.agents/`:

- `.agents/README.md` — index and rules
- `.agents/skills/` — canonical skills (`job-tracker`, `job-scraper`, `upskill`, …)
- `AGENTS.md` — workspace role, candidate profile, shared rules
- `.agents/commands/` — the one implementation of the workflow commands

## Interface Execution Rule

Always use the `mise` interface (`mise run <task>` or `mise <task>`) for database mutations, tracker queries, TUI, and dashboard servers. Never invoke raw Python scripts or `.venv` binaries directly.

- Tracker CLI: `mise run tracker <command>` (e.g. `list`, `get`, `add`, `status`, `event`, `score`, `edit`)
- Data Alignment: `mise run align [id]`
- Terminal UI: `mise run tui`
- Dashboard: `mise run dashboard` / `mise run report`

Do not keep copies of skills or commands in `.junie/`. Read them from the paths
above, so a change lands for every agent at once.

## Plan Management Rule (MANDATORY)

All `/plan` artifacts—including drafts, proposals, architecture, design, implementation, and migration plans—**MUST** live only in the canonical plan directories defined by the applicable `.agents/plans/README.md` and use the matching `.agents/plans/TEMPLATE.md`.

- Repository-wide or cross-subsystem plans live in `.agents/plans/`; subsystem plans live in that subsystem's `.agents/plans/` directory.
- Use the `YYYY-MM-DD/HHMMSS_plan-name.md` hierarchy and lowercase kebab-case plan names.
- Start from the applicable `.agents/plans/TEMPLATE.md` and register every plan in the corresponding `.agents/plans/README.md`, keeping status and scope synchronized.
- **Never create or store plans or duplicate plan copies in any `.junie/plans/` directory.** `.junie/` is strictly for Junie configuration, not plan storage.

This rule is non-negotiable. No exceptions.

## Junie CLI Themes

This repository sets `JUNIE_HOME` to its `.junie/` directory in `mise.toml`, so custom themes belong in `.junie/themes/`. The `Red` theme is available at `.junie/themes/Red.json` and appears as `Red` in `/themes`.

Start a fresh CLI from the repository root with `junie` (aliased to `mise exec -- junie` in `mise.toml`), then run `/themes` and select `Red`. Junie loads themes only at startup; a CLI or IDE process already running, or launched outside the Mise environment, will not use this repository's `JUNIE_HOME` and will not discover `.junie/themes/Red.json`.

To install the repository's explicit dark theme, copy `.junie/theme.template.json` to `.junie/themes/dark-explicit.json`, restart Junie CLI, and select `dark-explicit` in `/themes`.
