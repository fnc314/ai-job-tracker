## `scrape:serve`

Serve the unified /scrape review HTML page locally with 1-click live Firestore and JSON updates

- **Usage:** `scrape:serve [FLAGS]`

### Flags

- **`-p --port <port>`** — Localhost port (default: 4173)

  **Default:** `4173`
- **`-o --output <output>`** — Output HTML path (default: reports/scrape-review.html)
- **`--json-output <json>`** — Output JSON data path (default: reports/scrape-review.json)
- **`--no-refresh`** — Serve existing snapshot without querying Firestore on startup
- **`--open`** — Open the review page in your default browser
