## `artifacts:add`

Register and upload one or more artifact files (or a directory) to GCS

- **Usage:** `artifacts:add [FLAGS] <id>`

### Arguments

- **`<id>`** — Application ID

### Flags

- **`--kind <kind>`** — Artifact type (e.g. artifact:cv)
- **`--path <path>`** — Local file or directory path (repeatable)
- **`--filename <filename>`** — Override stored filename (single-file only)
- **`--lazy`** — Skip files already uploaded with matching sha256
- **`--no-upload`** — Record the path only
- **`--dry-run`** — Preview without writing
