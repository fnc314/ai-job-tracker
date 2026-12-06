---
name: workable-search
description: Search job postings across company career pages hosted on Workable.
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh workable-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# workable-search

Searches public Workable job boards via the Workable widget endpoint (`https://apply.workable.com/api/v1/widget/accounts/{account}`) via `.agents/skills/_bin/run-skill.zsh workable-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search job listings across one or more company Workable subdomains.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords in title or department.
  - `--target`, `-a`, `--account <subdomains>`: Target company subdomain(s), comma-separated.
  - `--location`, `-l <location>`: Optional location filter.
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `health`: Probe default Workable accounts and emit a structured health report.

## Examples

```bash
.agents/skills/_bin/run-skill.zsh workable-search search -q "engineer" --limit 10 --format table
.agents/skills/_bin/run-skill.zsh workable-search --mode local search -a the-fabulous --format json
.agents/skills/_bin/run-skill.zsh workable-search health --format json
```
