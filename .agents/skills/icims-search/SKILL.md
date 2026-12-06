---
name: icims-search
description: Search job postings across enterprise company career portals powered by iCIMS ATS (e.g. ComPsych, Shure, StoneX, Benjamin Moore).
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh icims-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# icims-search

Searches public enterprise iCIMS career portal pages via iframe search endpoints (`https://<portal>/jobs/search?ss=1&searchKeyword=...&in_iframe=1`) and extracts structured posting metadata and JSON-LD details via `.agents/skills/_bin/run-skill.zsh icims-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search job listings across one or more company iCIMS portals.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords in job title or description.
  - `--target`, `-p`, `--portal <hosts>`: Target iCIMS portal hostname(s), comma-separated (default: `careers-compsych.icims.com,careers-shure.icims.com,careers-stonex.icims.com,careers-benjaminmoore.icims.com`).
  - `--location`, `-l <text>`: Filter results by location substring.
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `detail <url|portal> [job_id]`: Fetch full posting description, location, employment type, and deadlines.
  - `--format <json|plain>`: Output format (default: `json`).
- `health`: Probe default iCIMS portals and emit a structured health report.

## Examples

```bash
# Search Mobile roles across default live iCIMS portals
.agents/skills/_bin/run-skill.zsh icims-search search -q "Mobile" --format table

# Search a specific iCIMS portal
.agents/skills/_bin/run-skill.zsh icims-search search -q "engineer" -p careers-compsych.icims.com --limit 5 --format json

# Fetch full details for a job URL
.agents/skills/_bin/run-skill.zsh icims-search detail "https://careers-compsych.icims.com/jobs/2272/senior-mobile-engineer/job" --format plain

# Check portal health
.agents/skills/_bin/run-skill.zsh icims-search health --format json
```
