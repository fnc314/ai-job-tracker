---
name: greenhouse-search
description: Search job postings across company career boards hosted on Greenhouse (e.g., Duolingo, Figma, Stripe, Airbnb, Reddit, Robinhood, Gusto). Use to find engineering, Android, mobile, or tech jobs directly at specific firms.
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh greenhouse-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# greenhouse-search

Searches public Greenhouse ATS job boards directly via the official unauthenticated Greenhouse Job Board API via `.agents/skills/_bin/run-skill.zsh greenhouse-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search job listings across one or more company board tokens.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords in job title or description.
  - `--target`, `-b`, `--board <token>`: Target Greenhouse board token (e.g. `duolingo`, `figma`, `reddit`). Can be repeated or comma-separated. Default: standard tech target boards.
  - `--location`, `-l <location>`: Filter by location (e.g. `Pittsburgh`, `Remote`, `New York`).
  - `--jobage <days>`: Filter postings updated within the last N days.
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `detail <board|url> [job_id]`: Fetch full posting description and requirements.
- `health`: Probe default Greenhouse boards and emit a structured health report.

## Examples

```bash
# Search Android roles at Duolingo
.agents/skills/_bin/run-skill.zsh greenhouse-search search -q "Android" -b duolingo --format table

# Search Staff / Principal roles across multiple companies
.agents/skills/_bin/run-skill.zsh greenhouse-search search -q "Principal" -b "duolingo,figma,reddit,stripe" --format table

# Fetch job details
.agents/skills/_bin/run-skill.zsh greenhouse-search detail duolingo 8851677002 --format plain

# Check portal health
.agents/skills/_bin/run-skill.zsh greenhouse-search health --format json
```
