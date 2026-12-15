## `scrape:update`

Manually update scraped-posting status in Firestore and seen_jobs.json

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
- **`--json`** — Emit machine-readable JSON output
