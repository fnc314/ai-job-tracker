## `tracker:list`

List applications with optional filters

- **Usage:** `tracker:list [FLAGS]`

### Flags

- **`--status <status>`** — Filter by status (repeatable)

  **Choices:** `TRACKER_STATUS_UNSPECIFIED`, `NO_RESPONSE`, `OFFER_DECLINED`, `APPLICATION_WITHDRAWN`, `REJECTED`, `PULLED`, `DRAFTED`, `SUBMITTED`, `RECRUITER_SCREENED`, `INTERVIEWING`, `NEGOTIATING_PRE_OFFER`, `OFFER`, `NEGOTIATING_POST_OFFER`, `HIRED`, `DRAFTING`, `RANKED`
- **`--open`** — Only open applications
- **`--limit <limit>`** — Max results to return
- **`--json`** — Output as JSON
