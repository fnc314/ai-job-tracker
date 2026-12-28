## `dev:detekt`

Run Detekt static analysis across records, backend, tests, and frontend

- **Usage:** `dev:detekt [-f --fix] [target]`
- **Aliases:** `detekt`

### Arguments

- **`[target]`** — Subsystem to check

  **Choices:** `all`, `records`, `backend`, `tests`, `frontend`

  **Default:** `all`

### Flags

- **`-f --fix`** — Auto-correct supported formatting and style violations

  **Default:** `false`
