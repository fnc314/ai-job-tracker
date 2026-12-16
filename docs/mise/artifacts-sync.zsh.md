## `artifacts:sync`

Sync local job-applications files into GCS and Firestore artifact subcollections

- **Usage:** `artifacts:sync [FLAGS]`

### Flags

- **`--dry-run`** — Preview changes without writing
- **`--company <company>`** — Limit to a specific company directory
- **`--upload`** — Upload missing/updated artifacts to GCS and bind storage/remoteUrl in Firestore
- **`--include-untracked`** — Also upload local directories without a Firestore application doc to GCS
