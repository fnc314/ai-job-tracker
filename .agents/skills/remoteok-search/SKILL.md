---
name: remoteok-search
description: Search remote software engineering and tech job vacancies across RemoteOK with transparent salary ranges.
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh remoteok-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# remoteok-search

Searches global remote tech postings via the public RemoteOK API feed via `.agents/skills/_bin/run-skill.zsh remoteok-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search listings matching keywords, tags, or locations.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords in title, tags, or description.
  - `--location`, `-l <location>`: Match location filter or country.
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `health`: Probe RemoteOK public API feed and emit a structured health report.

## Examples

```bash
.agents/skills/_bin/run-skill.zsh remoteok-search search -q "Android" --limit 10 --format table
.agents/skills/_bin/run-skill.zsh remoteok-search --mode local search -q "Kotlin" --format json
.agents/skills/_bin/run-skill.zsh remoteok-search health --format json
```
