## `scrape:report`

Generate the unified /scrape review HTML page and JSON snapshot

- **Usage:** `scrape:report [FLAGS]`

### Flags

- **`-o --output <output>`** — Output HTML path (default: reports/scrape-review.html)
- **`--json-output <json>`** — Output JSON data path (default: reports/scrape-review.json)
- **`--sync-matched`** — Persist auto-matched APPLIED/CLOSED tracker matches back to Firestore and seen_jobs.json
