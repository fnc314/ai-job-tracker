---
name: hn-hiring-search
description: Search monthly Hacker News "Who is hiring?" threads for direct engineering leads and roles without ATS gatekeeping.
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh hn-hiring-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# hn-hiring-search

Queries the official Algolia Hacker News Search API for comments inside the latest monthly "Ask HN: Who is hiring?" thread via `.agents/skills/_bin/run-skill.zsh hn-hiring-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search comments in the current monthly hiring thread.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords in comment text (e.g. `Android`, `Staff`, `Principal`).
  - `--location`, `-l <location>`: Optional location filter in comment text.
  - `--limit <n>`: Maximum number of comments to return (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `health`: Verify Algolia HN thread discovery and emit a structured health report.

## Examples

```bash
.agents/skills/_bin/run-skill.zsh hn-hiring-search search -q "Android" --limit 10 --format table
.agents/skills/_bin/run-skill.zsh hn-hiring-search --mode local search -q "Remote" --format json
.agents/skills/_bin/run-skill.zsh hn-hiring-search health --format json
```
