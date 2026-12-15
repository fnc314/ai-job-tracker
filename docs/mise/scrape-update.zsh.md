## `scrape:update`

Update scraped posting status (closed, applied, ignore, reopen) in Firestore, seen_jobs.json, and review HTML/JSON

- **Usage:** `scrape:update [FLAGS] <target>…`

### Arguments

- **`<target>…`** — One or more posting IDs or URLs

### Flags

- **`--closed`** — Mark posting(s) as closed / no longer accepting applications
- **`--applied`** — Mark posting(s) as already applied
- **`--ignore`** — Mark posting(s) as ignored
- **`--reopen`** — Reopen posting(s) back to NEW
- **`--reason <reason>`** — Optional closure or dismissal rationale
- **`--app-id <id>`** — Optional tracker application ID to link when using --applied
- **`-o --output <output>`** — Output HTML path (default: reports/scrape-review.html)
- **`--json-output <json>`** — Output JSON data path (default: reports/scrape-review.json)
- **`--no-regen`** — Skip rewriting scrape-review.json and scrape-review.html
- **`--json`** — Emit machine-readable JSON output
