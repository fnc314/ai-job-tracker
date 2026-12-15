## `tracker:edit`

Modify fields of an existing application record

- **Usage:** `tracker:edit [FLAGS] [id]`

### Arguments

- **`[id]`** — Application ID or UUID to edit

### Flags

- **`--company <company>`** — New company name
- **`--role <role>`** — New role title
- **`--status <status>`** — New funnel status (case-insensitive)

  **Choices:** `TRACKER_STATUS_UNSPECIFIED`, `NO_RESPONSE`, `OFFER_DECLINED`, `APPLICATION_WITHDRAWN`, `REJECTED`, `PULLED`, `DRAFTED`, `SUBMITTED`, `RECRUITER_SCREENED`, `INTERVIEWING`, `NEGOTIATING_PRE_OFFER`, `OFFER`, `NEGOTIATING_POST_OFFER`, `HIRED`, `DRAFTING`, `RANKED`
- **`--channel <channel>`** — Application channel
- **`--job-url <job_url>`** — Job posting URL
- **`--note <note>`** — Optional context note for the event
