## `search:rank`

Evaluate a job posting against the candidate profile (single-job fit score)

- **Usage:** `search:rank [FLAGS] <url_or_jd>`
- **Aliases:** `rank`

### Arguments

- **`<url_or_jd>`** — Job URL, local file path, or job description text (required)

### Flags

- **`--json`** — Output as JSON instead of markdown
- **`--weights <json>`** — Custom ScoringWeights JSON
- **`--ignore-location`** — Override location weighting to 0% (ignore location misses)
- **`--offline`** — Skip Firestore auto-load and use JAR snapshot or built-in defaults
