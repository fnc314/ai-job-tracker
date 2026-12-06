---
name: lever-search
description: Search job postings across company career boards hosted on Lever ATS (e.g., Spotify, Palantir, Affirm, Twitch, etc.). Use to find engineering, Android, mobile, or tech jobs directly at specific firms.
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh lever-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# lever-search

Searches public Lever ATS job boards directly via the official unauthenticated Lever Postings REST API via `.agents/skills/_bin/run-skill.zsh lever-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search job listings across one or more company board sites.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords in job title, team, or description.
  - `--target`, `-b`, `--board <site>`: Target Lever site/board slug (e.g. `spotify`, `palantir`). Can be repeated or comma-separated. Default: standard tech target boards.
  - `--location`, `-l <location>`: Filter by location (e.g. `Pittsburgh`, `Remote`, `New York`).
  - `--jobage <days>`: Filter postings created within the last N days.
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `detail <site|url> [posting_id]`: Fetch full posting description and requirements.
- `health`: Probe default Lever sites and emit a structured health report.

## Examples

```bash
# Search Android roles at Spotify
.agents/skills/_bin/run-skill.zsh lever-search search -q "Android" -b spotify --format table

# Search across multiple Lever companies
.agents/skills/_bin/run-skill.zsh lever-search search -q "Staff" -b "spotify,palantir" --format table

# Fetch job details
.agents/skills/_bin/run-skill.zsh lever-search detail spotify <id> --format plain

# Check portal health
.agents/skills/_bin/run-skill.zsh lever-search health --format json
```
