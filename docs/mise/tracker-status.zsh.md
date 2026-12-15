## `tracker:status`

Update the status of an application

- **Usage:** `tracker:status [--note <note>] <id> <status>`

### Arguments

- **`<id>`** — Application ID (required)
- **`<status>`** — New status (required; case-insensitive)

  **Choices:** `TRACKER_STATUS_UNSPECIFIED`, `NO_RESPONSE`, `OFFER_DECLINED`, `APPLICATION_WITHDRAWN`, `REJECTED`, `PULLED`, `DRAFTED`, `SUBMITTED`, `RECRUITER_SCREENED`, `INTERVIEWING`, `NEGOTIATING_PRE_OFFER`, `OFFER`, `NEGOTIATING_POST_OFFER`, `HIRED`, `DRAFTING`, `RANKED`

### Flags

- **`--note <note>`** — Optional context note
