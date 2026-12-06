---
name: ashby-search
description: Search job postings across company career boards hosted on Ashby ATS (e.g. OpenAI, Ramp, Linear, Retool, Vercel, Cursor, Perplexity, Anthropic).
version: 2.0.0
enabled: true
allowed-tools: Bash(.agents/skills/_bin/run-skill.zsh ashby-search *)
recommended_model: gemini-4-hydrogen-low
subagent_model: flash_lite
recommended_effort: low
---

# ashby-search

Searches public Ashby ATS job boards directly via the official unauthenticated Ashby Posting API (`https://api.ashbyhq.com/posting-api/job-board/{board}`).

Backed by the Kotlin/JVM skill module `:skills:search:ashby` and invoked via `.agents/skills/_bin/run-skill.zsh ashby-search` (defaulting to `--mode auto`, falling back from `@backend` offload to the local fat JAR).

## Commands

- `search`: Search job listings across one or more company board tokens.
  - `--mode <auto|local|remote>`: Execution mode (`auto` default, `local` on-the-fly JAR, `remote` `@backend` HTTP offload).
  - `--query`, `-q <keywords>`: Match keywords in job title or department.
  - `--target`, `-b`, `--board <tokens>`: Target Ashby board token(s) (e.g. `openai`, `ramp`, `linear`). Comma-separated or repeated.
  - `--location`, `-l <location>`: Filter by location or `"Remote"`.
  - `--remote <mode>`: Filter work arrangement (`remote`).
  - `--limit <n>`: Maximum number of results (default: 20).
  - `--format <json|table|plain>`: Output format (default: `json`).
- `detail <board|url> [job_id]`: Fetch full posting description and requirements.
- `health`: Probe default Ashby boards and emit a structured `PortalHealthReport`.

## Examples

```bash
.agents/skills/_bin/run-skill.zsh ashby-search search -q "Android" -b openai --format table
.agents/skills/_bin/run-skill.zsh ashby-search --mode local search -q "Staff" --limit 10 --format json
.agents/skills/_bin/run-skill.zsh ashby-search detail openai <job_id> --format plain
.agents/skills/_bin/run-skill.zsh ashby-search health --format json
```
