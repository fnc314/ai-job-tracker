# Junie Instructions

## Canonical Plan Management (MANDATORY)

All `/plan` artifacts—including drafts, proposals, architecture, design, implementation, and migration plans—must follow the canonical repository plan rules in the applicable `.agents/plans/README.md` and `TEMPLATE.md`.

- Store repository-wide or cross-subsystem plans in `.agents/plans/`; store subsystem plans only in that subsystem's `.agents/plans/` directory.
- Use the canonical `YYYY-MM-DD/HHMMSS_plan-name.md` hierarchy with a lowercase kebab-case plan name.
- Start each plan from the applicable `TEMPLATE.md` and register it in the corresponding `README.md`, keeping its status and scope synchronized.
- **Never create, store, or maintain plans or duplicate plan copies in any `.junie/plans/` directory.** `.junie/` is reserved for Junie configuration and session settings.
