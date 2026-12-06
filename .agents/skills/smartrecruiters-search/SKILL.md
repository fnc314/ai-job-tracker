---
name: smartrecruiters-search
description: Search job postings across company career boards hosted on SmartRecruiters (e.g. Square/Block, SmartRecruiters, Visa, Bosch).
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh smartrecruiters-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# smartrecruiters-search

Searches public SmartRecruiters company boards directly via the official SmartRecruiters Public Postings API via `.agents/skills/_bin/run-skill.zsh smartrecruiters-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search job listings across one or more company identifiers.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords in job title.
  - `--target`, `-c`, `--company <tokens>`: Target company identifier(s), comma-separated.
  - `--location`, `-l <location>`: Filter by location or remote.
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `detail <company> <job_id>`: Fetch full posting description and requirements.
- `health`: Probe default SmartRecruiters boards and emit a structured health report.

## Examples

```bash
.agents/skills/_bin/run-skill.zsh smartrecruiters-search search -q "Android" -c Square --format table
.agents/skills/_bin/run-skill.zsh smartrecruiters-search detail Visa <job_id> --format plain
.agents/skills/_bin/run-skill.zsh smartrecruiters-search health --format json
```
