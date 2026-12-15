## `scrape:report`

Run the unified scrape pipeline, refresh JSON, and open the review page

- **Usage:** `scrape:report [FLAGS]`

### Flags

- **`--mode <mode>`** — Execution mode

  **Choices:** `auto`, `local`, `remote`

  **Default:** `auto`
- **`-q --query <keywords>`** — Override the six configured role queries
- **`--focus <focus>`** — Focus category or phrase
- **`--portal <portal>`** — Limit search to one portal slug
- **`-l --location <location>`** — Location filter forwarded to portals
- **`--limit <limit>`** — Max results per portal

  **Default:** `20`
- **`--priority <priority>`** — Priority filter

  **Choices:** `all`, `high`, `medium`
- **`--no-save-seen`** — Skip persisting scraped session to backend cache
- **`--json`** — Output results as JSON
- **`--health`** — Only check portal health (probe each portal)
- **`--no-open`** — Do not open the review page after the scrape
- **`-p --port <port>`** — Local review server port

  **Default:** `4173`
