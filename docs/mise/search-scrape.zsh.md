## `search:scrape`

Search job portals and collect new listings (auto/local/remote offload via Kotlin skill JARs or @backend)

- **Usage:** `search:scrape [FLAGS]`
- **Aliases:** `scrape`

### Flags

- **`--mode <mode>`** — Execution mode

  **Choices:** `auto`, `local`, `remote`

  **Default:** `auto`
- **`-q --query <keywords>`** — Override query terms (defaults to 'Android')
- **`--limit <limit>`** — Max results per portal

  **Default:** `20`
- **`--priority <priority>`** — Priority filter

  **Choices:** `all`, `high`, `medium`
- **`--focus <focus>`** — Focus category filter
- **`--no-save-seen`** — Skip persisting scraped session to backend cache
- **`--json`** — Output results as JSON
- **`--health`** — Only check portal health (probe each portal)
