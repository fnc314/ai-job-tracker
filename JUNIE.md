# Junie Instructions

## Canonical Plan Management (MANDATORY)

All `/plan` artifacts—including drafts, proposals, architecture, design, implementation, and migration plans—must follow the canonical repository plan rules in the applicable `.agents/plans/README.md` and `TEMPLATE.md`.

- Store repository-wide or cross-subsystem plans in `.agents/plans/`; store subsystem plans only in that subsystem's `.agents/plans/` directory.
- Use the canonical `YYYY-MM-DD/HHMMSS_plan-name.md` hierarchy with a lowercase kebab-case plan name.
- Start each plan from the applicable `TEMPLATE.md` and register it in the corresponding `README.md`, keeping its status and scope synchronized.
- **Never create, store, or maintain plans or duplicate plan copies in any `.junie/plans/` directory.** `.junie/` is reserved for Junie configuration and session settings.

## Junie CLI Themes

This repository sets `JUNIE_HOME` to its `.junie/` directory in `mise.toml`, so custom themes belong in `.junie/themes/`. The `Red` theme is available at `.junie/themes/Red.json` and appears as `Red` in `/themes`.

Start a fresh CLI from the repository root with `mise exec -- junie`, then run `/themes` and select `Red`. Junie loads themes only at startup; a CLI or IDE process already running, or launched outside the Mise environment, will not use this repository's `JUNIE_HOME` and will not discover `.junie/themes/Red.json`.

## Optional Explicit Dark Theme

To install the repository's fully explicit version of Junie's built-in dark theme, copy `.junie/theme.template.json` to `.junie/themes/dark-explicit.json`:

```sh
mkdir -p .junie/themes
cp .junie/theme.template.json .junie/themes/dark-explicit.json
```

If launching Junie without this repository's Mise environment, copy the file to `$JUNIE_HOME/themes/dark-explicit.json` or, when `JUNIE_HOME` is unset, `~/.junie/themes/dark-explicit.json`. Restart Junie CLI to load the theme, then run `/themes` and select `dark-explicit`. The built-in theme and current selection remain unchanged unless you select the custom theme.
