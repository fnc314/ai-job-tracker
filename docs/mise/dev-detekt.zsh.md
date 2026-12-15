## `dev:detekt`

Run Detekt static analysis across records, backend, internal, tests, and frontend

- **Usage:** `dev:detekt [-f --fix] [target]`
- **Aliases:** `detekt`

### Arguments

- **`[target]`** — Subsystem to check

  **Choices:** `all`, `records`, `backend`, `internal`, `tests`, `frontend`

  **Default:** `all`

### Flags

- **`-f --fix`** — Auto-correct supported formatting and style violations

  **Default:** `false`
