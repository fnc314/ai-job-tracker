---
name: workday-search
description: Search job postings across company career sites powered by Workday CXS (e.g., Nvidia, Target, Adobe, Autodesk, PayPal, etc.). Use to find engineering, Android, mobile, or tech jobs directly at enterprise firms.
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh workday-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# workday-search

Searches enterprise Workday candidate portals directly via the Workday CXS JSON API via `.agents/skills/_bin/run-skill.zsh workday-search` (`--mode auto|local|remote`, defaulting to `auto`).

## Commands

- `search`: Search job listings across configured Workday tenants.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` fat JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords (e.g. `Android`, `Staff`, `Principal`).
  - `--target`, `-t`, `--tenant <name>`: Target tenant key (e.g. `nvidia`, `target`, `paypal`, `autodesk`).
  - `--location`, `-l <location>`: Filter results by location text.
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `detail <tenant|url> [externalPath]`: Fetch full posting description and requirements.
- `health`: Probe default Workday tenants and emit a structured health report.

## Examples

```bash
# Search Android roles at Nvidia
.agents/skills/_bin/run-skill.zsh workday-search search -q "Android" -t nvidia --format table

# Search Android roles at Target
.agents/skills/_bin/run-skill.zsh workday-search search -q "Android" -t target --format table

# Search all configured Workday tenants
.agents/skills/_bin/run-skill.zsh workday-search search -q "Android" --format table

# Check portal health
.agents/skills/_bin/run-skill.zsh workday-search health --format json
```
