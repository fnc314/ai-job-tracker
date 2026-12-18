---
name: job-search
description: AI job search assistant — evaluate jobs, tailor CVs, write cover letters, prep interviews
arguments: mode
user_invocable: true
recommended_model: gemini-4-carbon-low
subagent_model: flash
recommended_effort: low
---

# job-search -- Router

## Mode Routing

| Input | Action |
| ------- | -------- |
| (empty) | Show command menu |
| `find jobs <query>` | `.agents/skills/firecrawl-job-postings/SKILL.md`; use `.agents/skills/fresh-job-search/SKILL.md` when recency and a pay-band comparison are requested |
| `setup` | `.agents/commands/setup.md` |
| `apply <url>` | `.agents/commands/apply.md` |
| `interview` | `.agents/commands/interview.md` |
| `rank` | `.agents/commands/rank.md` |
| `scrape` | `.agents/commands/scrape.md` |
| `upskill` | `.agents/commands/upskill.md` |
| `outcome` | `.agents/commands/outcome.md` |
| `expand` | `.agents/commands/expand.md` |
| `html-report` | `.agents/commands/html-report.md` |
| `add-portal` | `.agents/commands/add-portal.md` |
| `add-template` | `.agents/commands/add-template.md` |
| `gmail-sync` | `.agents/commands/gmail-sync.md` |
| `notion-sync` | `.agents/commands/notion-sync.md` |
| `reset` | `.agents/commands/reset.md` |

## Context Loading

Read `AGENTS.md` for candidate profile and shared workflow rules, then read and execute the requested mode file in `.agents/commands/`. For a current-job-search request that is not `/scrape`, load the routed Firecrawl job-search skill. `/scrape` always remains the canonical mise/Kotlin multi-portal pipeline; Firecrawl is for ad-hoc web research and retrieval, not a replacement for it.

## Artifact Placement

All application artifacts (CV, cover letter, outcome.md) are stored under:

```
job-applications/<YYYY-MM-DD>/<company>/<role>/
```

- **Company and role** use lower-kebab-case, stripping stop words ('the', 'a', 'an', 'of', 'and') and corporate suffixes ('inc', 'llc', etc.) (e.g., `snap/software-engineer-android-level-5/2026-10-30/`)
- **Date subdirectory** allows multiple applications to the same role over time
- Each dated folder contains:
  - `main_<company>_<role>.tex` — CV source *(HR-visible; frozen at `SUBMITTED`)*
  - `main_<company>_<role>.pdf` — Compiled CV *(HR-visible; frozen at `SUBMITTED`)*
  - `cover_<company>_<role>.tex` — Cover letter source *(HR-visible; frozen at `SUBMITTED`)*
  - `cover_<company>_<role>.pdf` — Compiled cover letter *(HR-visible; frozen at `SUBMITTED`)*
  - `application_answers.md` — Verbatim portal / application question answers *(HR-visible `APPLICATION_ANSWERS`; frozen at `SUBMITTED`)*
  - `job_posting.md` — Original posting text *(HR-visible `POSTING`; frozen at `SUBMITTED`)*
  - `outcome.md` — Private fit evaluation, `## Artifacts Generated` manifest, interview stages, and application-specific feedback/notes *(mutable post-submission)*

See `.agents/commands/apply.md` and `.agents/commands/outcome.md` (and `.agents/skills/job-application-assistant/08-application-forms.md` for `application_answers.md` and post-submission immutability rules) for the canonical schema.
