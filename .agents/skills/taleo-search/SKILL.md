---
name: taleo-search
description: Search job postings across enterprise and institutional career portals hosted on Oracle Taleo (e.g. University of Pittsburgh, Hyatt, Schneider).
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh taleo-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# taleo-search

Searches public Oracle Taleo Enterprise career sections via Taleo's jobboard REST endpoint (`/careersection/rest/jobboard/searchjobs`) and parses structured job details from `jobdetail.ftl` via `.agents/skills/_bin/run-skill.zsh taleo-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search job listings across one or more Taleo portals.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords.
  - `--target`, `-c`, `--company <tokens>`: Target company key(s) or `subdomain:section` pairs, comma-separated (default: `cfopitt,hyatt,schneider`).
  - `--location`, `-l <text>`: Filter results by location substring.
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `detail <url|company> [job_id]`: Fetch full posting description and metadata.
  - `--format <json|plain>`: Output format (default: `json`).
- `health`: Probe default Taleo portals and emit a structured health report.

## Examples

```bash
# Search engineering roles across default live Taleo portals
.agents/skills/_bin/run-skill.zsh taleo-search search -q "engineer" --format table

# Search University of Pittsburgh (cfopitt) for software roles
.agents/skills/_bin/run-skill.zsh taleo-search search -q "software" -c cfopitt --format json

# Fetch full details for a Taleo posting
.agents/skills/_bin/run-skill.zsh taleo-search detail cfopitt 26000834 --format plain

# Check portal health
.agents/skills/_bin/run-skill.zsh taleo-search health --format json
```
