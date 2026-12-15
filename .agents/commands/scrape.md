---
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
model_rationale: "Thin wrapper delegating to job-scraper skill"
---

# /scrape - Job Scraper Workflow

Read `.agents/skills/job-scraper/SKILL.md`, then use the unified Kotlin pipeline through `mise run search:scrape`.

The Mise task runs the configured role queries across enabled portals, deduplicates and classifies availability, refreshes `reports/scrape-review.json`, starts the loopback report server, and opens the tracked HTML template by default. Do not invoke portal CLIs individually or mutate application lifecycle status during a scrape.

Summarize eligible, verified-open, unverified, repeat, closed/expired, disabled-portal, and failure counts from the run output and JSON report. Use `mise run search:scrape --health --no-open` for a health-only check, or `mise run scrape:serve --open` to display an existing report without searching again.
