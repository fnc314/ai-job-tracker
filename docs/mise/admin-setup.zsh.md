## `admin:setup`

Run first-time setup (validate environment, scaffold local profiles, optional agent onboarding)

- **Usage:** `admin:setup [FLAGS]`
- **Aliases:** `setup`

### Flags

- **`--check`** — Show readiness report without writing
- **`--sheet`** — Sync the Google Sheet after mock injection
- **`--count <count>`** — Number of synthetic applications to create
- **`--onboard`** — Launch interactive agentic /setup onboarding after scaffolding
- **`--agent <agent>`** — Agent CLI to invoke for --onboard (auto, claude, gemini, opencode, codex)

  **Default:** `auto`
