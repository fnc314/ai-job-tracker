# Setup Guide

Step-by-step instructions for getting the AI Job Search framework running.

## Fast path: verify the tracker and populate safe mock data

After completing the Firestore and credential prerequisites below, the interactive
wizard verifies the live connection, seeds the schema after confirmation, and can
populate the ordinary tracker workflow with a namespaced mock record:

```bash
mise run setup --check  # read-only readiness report
mise run setup --sheet  # interactive setup; also regenerates the Sheet
```

Mock applications use companies beginning with `Mock` and mock message IDs beginning
with `mock`. The generator writes only a plain inbox-read JSON payload — it makes **no
Composio call** — then normal `mise run tracker import` and `mise run email:collect` create the
Firestore documents and pending proposals. The TUI, dashboard, generated Sheet, and
proposal review behave normally.

```bash
# Preview exactly what would be removed (read-only)
mise run tracker mock-clear

# Delete only namespaced mock applications, their events/artifacts, matching pending
# proposals, and mock processed-message IDs. Requires TRACKER_ALLOW_WRITES=1.
mise run tracker mock-clear --apply
```

## 1. Prerequisites

### Claude Code

Install Claude Code (Anthropic's CLI for Claude):

```bash
npm install -g @anthropic-ai/claude-code
```

You'll need an Anthropic API key or a Claude Pro/Team subscription. See the [Claude Code docs](https://docs.anthropic.com/en/docs/claude-code) for details.

### Python

The tracker CLI (`mise run tracker`) runs the only copy of your application record. The Kotlin implementation is primary; Python 3.15.2 is still needed for some auxiliary scripts during RM-001 migration. Install it with [mise](https://mise.jdx.dev/):

```bash
curl https://mise.run | sh
mise install          # reads mise.toml, installs Python 3.15.2
python3 --version     # 3.15.2
```

The salary lookup tool and the dashboards also work on Python 3.10+, but the tracker itself should run on the pinned version.

Create a virtual environment in the repo root and install the tracker's runtime dependencies:

```bash
python3 -m venv .venv
.venv/bin/pip install -r requirements-tracker.txt
```

PowerShell users can substitute `.venv\Scripts\pip`.

On Windows, `py --version` is often the most reliable check. If your system exposes Python as `python` instead of `python3`, use `python` in the commands below.

### Google Cloud SDK (Firestore, Storage, Sheets)

The tracker stores applications, events, and artifacts in Google Cloud. You need the [Google Cloud SDK](https://cloud.google.com/sdk/docs/install) (`gcloud`) and a Google Cloud project with billing enabled (Firestore and Cloud Storage both require the Blaze plan).

```bash
gcloud auth login
gcloud config set project YOUR_PROJECT_ID
```

Then provision the services the tracker uses. Replace `YOUR_PROJECT_ID` and `YOUR_BUCKET`:

```bash
# Firestore (native mode) and the APIs the tracker calls
gcloud services enable firestore.googleapis.com storage.googleapis.com \
  sheets.googleapis.com drive.googleapis.com \
  --project YOUR_PROJECT_ID

# Artifact bucket (uniform access, no public objects)
gcloud storage buckets create gs://YOUR_BUCKET \
  --project YOUR_PROJECT_ID --location=US \
  --uniform-bucket-level-access

# Service account for the CLI
gcloud iam service-accounts create tracker --project YOUR_PROJECT_ID \
  --display-name="Job tracker CLI"
gcloud projects add-iam-policy-binding YOUR_PROJECT_ID \
  --member="serviceAccount:tracker@YOUR_PROJECT_ID.iam.gserviceaccount.com" \
  --role="roles/datastore.user"
gcloud storage buckets add-iam-policy-binding gs://YOUR_BUCKET \
  --member="serviceAccount:tracker@YOUR_PROJECT_ID.iam.gserviceaccount.com" \
  --role="roles/storage.objectAdmin"

# Key on disk, outside the repo
mkdir -p ~/.config/ai-job-tracker
gcloud iam service-accounts keys create ~/.config/ai-job-tracker/sa.json \
  --iam-account=tracker@YOUR_PROJECT_ID.iam.gserviceaccount.com
chmod 600 ~/.config/ai-job-tracker/sa.json
```

Create the Firestore database in native mode once (its location is permanent):

```bash
gcloud firestore databases create --project YOUR_PROJECT_ID --location=nam5 --type=firestore-native
```

Finally copy `.env.example` to `.env.local` and fill it in `TRACKER_SA_KEY` (default `~/.config/ai-job-tracker/sa.json`), `TRACKER_ALLOW_WRITES=1`, `GOOGLE_API_KEY`, and `TRACKER_SHEET_ID`. `.env.local` is gitignored and mode `600`; mise loads it automatically via `[env] _.file`.

> `firebase.json` and `.firebaserc` pin the maintenance project `dev-fnc314-ai-job-tracker`. For your own fork, change `.firebaserc` to your project id before deploying rules or indexes.

### Firebase CLI and Java (emulator and security rules)

Firebase CLI deploys the Firestore security rules and indexes in this repo, and runs the emulator-backed tests. The emulator requires Java 11 or newer.

```bash
npm install -g firebase-tools
firebase login
firebase deploy --only firestore --project YOUR_PROJECT_ID
```

`firebase.json` points at `firestore.rules` (deny-all for clients; the service account bypasses rules) and `firestore.indexes.json`.

### Composio CLI (Gmail sync and portal tools)

The `/gmail-sync` flow, the scheduled Gmail fetch, and several portal-search skills talk to Composio:

```bash
curl -fsSL https://composio.dev/install | bash
composio login
composio link gmail          # one-time OAuth consent for the mailbox
```

The CLI keeps its own login (`~/.composio/`), so `COMPOSIO_API_KEY` in `.env.local` is optional for CLI-driven flows. Headless runs (including `launchd`) use the CLI login, which is why no cloud secret is required.

### JDK 27 (for Gradle, Kotlin skill tools & backend)

The job portal CLIs live as Kotlin/JVM skill modules under `backend/skills/search/` and are executed on-the-fly via `.agents/skills/_bin/run-skill.zsh` (`--mode auto|local|remote`) or in-process by `backend:service`. `mise install` installs Temurin JDK 27 and Gradle automatically; JDK 27 is also the only JVM toolchain required to build the repository. If `JAVA_HOME` is set manually, point it to JDK 27 (or unset it) so the Gradle launcher also starts on JDK 27.

### LaTeX (for compiling CVs and cover letters)

Install a LaTeX distribution to compile the generated `.tex` files to PDF:

- **Windows:** [MiKTeX](https://miktex.org/download)
- **macOS:** [BasicTeX](https://www.tug.org/mactex/morepackages.html) (`brew install --cask basictex` — recommended ~400MB) or full [MacTeX](https://tug.org/mactex/) (~10GB)
- **Linux:** `sudo apt install texlive-full` or `sudo dnf install texlive-scheme-full`

The CV compiles with `lualatex` (pdflatex often fails on modern MiKTeX installs with `fontawesome5` font-expansion errors). The cover letter compiles with `xelatex` because `cover.cls` requires `fontspec` for its custom Lato/Raleway fonts.

#### Minimal TeX install: TinyTeX/BasicTeX

Full TeX distributions work out of the box, but minimal distributions need a few extra packages before the stock templates compile.

```bash
# Recommended lightweight setup on macOS via Homebrew:
brew install --cask basictex
sudo tlmgr update --self
sudo tlmgr install inconsolata tex-gyre titlesec textpos enumitem ulem xltxtra
```

Alternatively, on macOS a user-level TinyTeX install avoids a system-wide installer and does not require `sudo`:

```bash
curl -fsSL https://yihui.org/tinytex/install-bin-unix.sh -o /tmp/tinytex-install-bin-unix.sh
sh /tmp/tinytex-install-bin-unix.sh /tmp --no-path
export PATH="$HOME/Library/TinyTeX/bin/universal-darwin:$PATH"
```

Then install the template dependencies:

```bash
tlmgr install \
  moderncv fontawesome5 fontawesome6 academicons import luatexbase pgf \
  titlesec textpos xltxtra xunicode cite realscripts needspace
```

For BasicTeX/MacTeX, make sure the TeX binary directory is on `PATH` first (for example via `/Library/TeX/texbin`), then run the same `tlmgr install ...` command.

Quick smoke tests after setup:

```bash
cd cv && lualatex -interaction=nonstopmode -halt-on-error main_example.tex && cd ..

SMOKE_DIR="$(mktemp -d /tmp/ai-job-cover-smoke.XXXXXX)"
cp -R templates/cover-letters/cover.cls templates/cover-letters/OpenFonts "$SMOKE_DIR/"
cat >"$SMOKE_DIR/cover_smoke.tex" <<'EOF'
\documentclass[]{cover}
\begin{document}
\namesection{Test}{Candidate}{test@example.com}
\companyname{Example Company}
\companyaddress{123 Hiring Street\\Example City}
\currentdate{\today}
\lettercontent{Dear Hiring Manager,}
\lettercontent{This smoke test verifies that xelatex can load cover.cls and the bundled fonts.}
\closing{Sincerely,}
\signature{Test Candidate}
\end{document}
EOF
(cd "$SMOKE_DIR" && xelatex -interaction=nonstopmode -halt-on-error cover_smoke.tex)
```

#### Windows: Basic MiKTeX

The full MiKTeX installer bundles every CTAN package and works out of the box, but the smaller [Basic MiKTeX](https://miktex.org/download) installer (`basic-miktex-*.exe`) only ships a minimal package set and needs a couple of one-time settings before the stock templates compile.

By default, MiKTeX installs missing packages on demand but pops up a GUI prompt for each one — which blocks non-interactive terminals (including Claude Code's Bash tool). Turn that into a silent auto-install instead:

```powershell
initexmf --admin --set-config-value=[MPM]AutoInstall=1
initexmf --set-config-value=[MPM]AutoInstall=1
```

(Run the first line from an elevated/Admin PowerShell if you installed MiKTeX for all users; the second line covers a per-user install. Only one will apply depending on how you installed it — running both is harmless.)

If you'd rather not rely on on-the-fly installs at all (for example, for a fully offline compile later), pre-install the same package set the macOS TinyTeX section above lists, using MiKTeX's package manager:

```powershell
mpm --admin --install=moderncv --install=fontawesome5 --install=fontawesome6 --install=academicons --install=import --install=luatexbase --install=pgf --install=titlesec --install=textpos --install=xltxtra --install=xunicode --install=cite --install=realscripts --install=needspace
```

Drop `--admin` if MiKTeX is installed for the current user only. If a package name doesn't resolve, `mpm --find=<name>` searches the repository for the correct name.

Quick smoke tests after setup (PowerShell):

```powershell
Set-Location cv; lualatex -interaction=nonstopmode -halt-on-error main_example.tex; Set-Location ..

$SmokeDir = New-Item -ItemType Directory -Path (Join-Path $env:TEMP "ai-job-cover-smoke-$(Get-Random)")
Copy-Item cover_letters\cover.cls, cover_letters\OpenFonts -Destination $SmokeDir -Recurse
@'
\documentclass[]{cover}
\begin{document}
\namesection{Test}{Candidate}{test@example.com}
\companyname{Example Company}
\companyaddress{123 Hiring Street\\Example City}
\currentdate{\today}
\lettercontent{Dear Hiring Manager,}
\lettercontent{This smoke test verifies that xelatex can load cover.cls and the bundled fonts.}
\closing{Sincerely,}
\signature{Test Candidate}
\end{document}
'@ | Set-Content (Join-Path $SmokeDir "cover_smoke.tex")
Push-Location $SmokeDir; xelatex -interaction=nonstopmode -halt-on-error cover_smoke.tex; Pop-Location
```

### Optional: pdftotext (for the ATS check)

`/apply` runs an ATS parseability check on the compiled CV: it extracts the PDF's text layer and verifies contact details, reading order, and keyword coverage the way an applicant-tracking system sees them. This uses `pdftotext` from [poppler](https://poppler.freedesktop.org/), which is not part of TeX distributions:

- **macOS:** `brew install poppler`
- **Debian/Ubuntu:** `sudo apt install poppler-utils`
- **Windows:** `choco install poppler`

If `pdftotext` is missing, `/apply` skips the mechanical check with a warning and falls back to a visual keyword review — everything else works normally.

### Optional: MCP Server Setup

MCP (Model Context Protocol) servers give AI agents direct access to tools like task runners, IDE integration, email services, and more. This repository does **not** include a project-level MCP config to avoid committing personal credentials and to prevent conflicts between agents. Instead, configure MCP servers in your agent's global config file.

**Where to find MCP server documentation:** `.agents/mcp/README.md` lists every server that may be useful for agents working in this repo, including configuration examples, auth requirements, and setup instructions.

**How to configure MCP for your agent:**

| Agent | Global MCP config location |
| --- | --- |
| Junie | `~/.junie/mcp/mcp.json` |
| Shared agents | `~/.agents/mcp/mcp.json` |
| Cursor | `~/.cursor/mcp.json` |
| Claude Desktop | `~/.claude/claude_desktop_config.json` |

Copy the configuration snippets from `.agents/mcp/README.md` into your agent's global config, replace any placeholder keys with your actual credentials, and restart your agent.

**Recommended servers:**

- **mise** (Required) — Task runner access for all `mise run` commands.
- **JetBrains IDE** (Recommended) — Local IDE integration for file operations.
- **Composio** (Recommended) — Email sync pipeline (`email:sync-labels`, `email:read-inbox`, `email:collect`).

**Optional servers:** `hunter-remote-mcp` (email finding), `KOIN` (Kotlin DI tools).

**Important:** Personal connections (Composio, Hunter.io) should always be configured in your global MCP config, never committed to the repository.

## 2. Fork and clone

```bash
gh repo fork MadsLorentzen/ai-job-search --clone
cd ai-job-search
```

Or manually: fork on GitHub, then clone your fork.

## 3. Install job search CLI dependencies

Run from the repository root to pre-build all executable skill fat JARs (the launcher `.agents/skills/_bin/run-skill.zsh` also builds them on the fly when needed):

```bash
mise run skill:build-all
```

If you're outside Denmark, you can generate an equivalent search skill for your local job board with `/add-portal`. See the "Job search tools" section in the README.

## 4. Run the setup interview

Start Claude Code in the repository:

```bash
claude
```

Then run the onboarding:

```
/setup
```

Claude will offer three paths:

- **Path A (documents folder):** Add your CV, LinkedIn export, diplomas, references, or past applications under `documents/`. Claude reads and cross-references them before proposing profile updates. This is best when you have several source files.
- **Path B (single CV import):** Share one CV/resume by mentioning the file with `@` or pasting the text. Claude extracts it and asks follow-up questions for anything missing.
- **Path C (interview mode):** Answer structured interview questions section by section.

All three paths produce the same result: fully populated profile files.

### What gets populated

| File | Content |
| ------ | --------- |
| `CLAUDE.md` | Your full candidate profile |
| `01-candidate-profile.md` | Structured education, experience, skills |
| `02-behavioral-profile.md` | Behavioral assessment |
| `04-job-evaluation.md` | Personalized skill match areas and career goals |
| `05-cv-templates.md` | Profile statement templates for your background |
| `07-interview-prep.md` | STAR examples from your experience |
| `templates/cv/main_example.tex` | Your LaTeX CV with actual details |
| `search-queries.md` | Job search queries for `/scrape` |

### Re-running setup

You can update specific sections later:

```
/setup --section skills
/setup --section experience
/setup --section search
```

The `--section search` option is especially useful as your priorities evolve. It re-runs the search configuration interview and suggests role types you may not have considered based on your full profile.

## 5. Optional: Set up salary benchmarking

If you have salary data (from a union, salary survey, Glassdoor, or personal research):

1. **Option A:** Create `salary_data.json` manually in the repo root (see `tools/README_SALARY_TOOL.md` for the format)
2. **Option B:** Convert from Excel:

   ```bash
   mise run salary:convert-excel path/to/salary-data.xlsx --source "My Salary Data 2025"
   ```

This creates `salary_data.json` which the `/apply` workflow uses for salary benchmarking. If you skip this step, salary lookup is simply omitted.

## 6. Test the workflow

Find a job posting you're interested in, then:

```
/apply https://jobindex.dk/job/1234567
```

Or paste the job description directly:

```
/apply [paste job posting text here]
```

Claude will:

1. Evaluate the fit against your profile
2. Ask if you want to proceed
3. Draft a tailored CV and cover letter
4. Have a reviewer agent critique the drafts
5. Revise and present the final output

## 7. Compile your documents

After `/apply` creates the LaTeX files:

```bash
# Bash / zsh / Git Bash
cd cv && lualatex main_<company>_<role>.tex && cd ..
cd cover_letters && xelatex cover_<company>_<role>.tex && cd ..
```

```powershell
# PowerShell
Set-Location cv; lualatex main_<company>_<role>.tex; Set-Location ..
Set-Location cover_letters; xelatex cover_<company>_<role>.tex; Set-Location ..
```

These commands apply to the stock templates (moderncv CV, `cover.cls` cover letter). If you'd rather use your own LaTeX template, run `/add-template` — it captures the template's compile engine, fonts, style rules, and page limit, test-compiles it, and wires it into `/apply`. See the "LaTeX templates" section in the README.

## 8. Application Tracking & Dashboards

Applications live in **Firestore**, not in a CSV. Every write goes through `mise run tracker`; the Google Sheet and the dashboards are generated views. See `.agents/skills/job-tracker/SKILL.md` for the invariants.

### Initialize the store

Once the project, service account, and `.env.local` from step 1 exist:

```bash
# Validate the contract, then seed meta/schema
mise run tracker check
mise run tracker seed

# Optional: import an existing CSV (idempotent; re-running skips imported rows)
mise run tracker import --csv path/to/job_search_tracker.csv --dry-run
mise run tracker import --csv path/to/job_search_tracker.csv
```

Writes are refused unless `TRACKER_ALLOW_WRITES=1` is set in the environment; `.env.local` provides it, and `mise` loads that file for you.

### Google Sheet view

Create a spreadsheet, share it with the service-account email as **Editor**, put its id in `TRACKER_SHEET_ID`, then:

```bash
mise run tracker sheet --sync
```

The three tabs (Applications, Events, Summary) are replaced wholesale. Never hand-edit the Sheet: fix the record and re-sync.

### Interactive Terminal TUI

Run the keyboard-navigable terminal tracker:

```bash
mise run tui
```

Use `j`/`k` to navigate, `Enter` to view full dossiers and outreach templates, and `1`–`5` to sort columns. Layout preferences can be tweaked in `ui/terminal/tui_config.json`.

### Web Dashboard & Server

Launch the local web dashboard server (auto-opens in your browser):

```bash
mise run dashboard
```

- Open `http://127.0.0.1:8000` to review status KPIs, interview conversion funnel, and sector distributions.
- Visit `http://127.0.0.1:8000/refresh` or run `mise run report` to regenerate the HTML report from the tracker.

### Email sync and the scheduled fetch (macOS)

`/email-sync` fetches mail, stages a **proposal**, and waits for your review. The fetch half also runs unattended:

```bash
# one manual run
mise run email:read-inbox

# install the two launchd agents (fetch every 12h, sync-due every 15min)
cp deploy/launchd/dev.fnc314.tracker-gmail-fetch.plist ~/Library/LaunchAgents/
cp deploy/launchd/dev.fnc314.tracker-collect.plist ~/Library/LaunchAgents/
launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/dev.fnc314.tracker-gmail-fetch.plist
launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/dev.fnc314.tracker-collect.plist
```

Both agents read the service-account key from disk and reuse your Composio CLI login; nothing is embedded in the plists. Logs: `~/Library/Logs/job-tracker-gmail-fetch.log` and `~/Library/Logs/job-tracker-collect.log`. Review what was staged with:

```bash
mise run tracker proposals list --state proposal:pending
```

The fetcher pages 50 messages at a time because Composio rejects larger single responses, and it never approves a proposal itself.

### Tests

```bash
# offline suite
mise run test

# full suite incl. Firestore emulator (Java required)
firebase emulators:exec --only firestore --project job-search-tracker-test \
  "mise run test"
```

## 9. Pulling upstream updates into your fork

Upstream keeps improving the methodology files your fork has personalized, so plan for updates from day one:

**Prefer releases over raw `master`.** Tagged [releases](../../releases) are vetted checkpoints, each described in [CHANGELOG.md](CHANGELOG.md). Updating to a tag pulls a stable, documented state instead of whatever `master` happens to be mid-review. Fetch tags with `git fetch upstream --tags` and merge a release (for example `git merge v1.0.0`) when you want stability; pull `master` directly only when you specifically want the latest unreleased changes. The steps below apply either way - substitute the release tag for `upstream/master` where you see it.

1. **Commit your personalization to your fork.** `/setup` edits CLAUDE.md and the profile skill files in place — those edits are *yours*, and your fork is private working space, so commit them. The genuinely sensitive files (tracker, salary data, `documents/`, application archives) are gitignored and never enter git either way. An uncommitted working tree is the most common reason `git pull` refuses to merge at all (`Your local changes ... would be overwritten`).
2. **Preview what changed before pulling:**

   ```bash
   git fetch upstream    # or origin, if you cloned the template directly
   mise run dev:check-upstream
   ```

   It compares the `framework_version` markers in your framework files against upstream and lists exactly which methodology files changed, with the diff command for each.
3. **Merge normally.** `git merge upstream/master` (or `git pull`) three-way-merges upstream's edits around your personalization; because methodology edits rarely touch the lines `/setup` filled in, most updates land cleanly. A conflict in a personalized file is a *feature*, not a failure — it means upstream changed methodology in a section you customized, and the version marker plus its changelog commit tell you why. Resolve by keeping your data and adopting the methodology change around it.

### Tracker writes are refused

`mise run tracker` exits with a write-gate error unless `TRACKER_ALLOW_WRITES=1` is in the environment. `.env.local` supplies it; check that you are running from the repo root (where `mise.toml` applies) or export it for the command.

### Firestore permission denied / "Could not automatically determine credentials"

The service-account key is missing or unreadable. Confirm `TRACKER_SA_KEY` points at an existing file (default `~/.config/ai-job-tracker/sa.json`, mode `600`) and that the service account has `roles/datastore.user` on the project and `roles/storage.objectAdmin` on the artifact bucket.

### `firebase emulators` fails to start

The Firestore emulator needs Java 11+. Check `java -version`; on macOS `brew install openjdk` and follow the `brew` caveats to put it on `PATH`.

### `The tool response payload is too large` during Gmail sync

Composio caps a single Gmail response at roughly 50 full messages. `mise run email:read-inbox` pages in batches of 50 for this reason; if you call `GMAIL_FETCH_EMAILS` yourself, keep `max_results` at 50 or use `page_token`.

### `launchd` job exits non-zero or finds no `composio`

Agents start with a minimal `PATH` and do not read your shell profile. `scripts/gmail-fetch.sh` adds `~/.local/bin` and common Homebrew paths and locates `composio` explicitly; if the CLI lives elsewhere, set `COMPOSIO_BIN` in the plist's `EnvironmentVariables`. Inspect `launchctl print gui/$(id -u)/<label>` and the log in `~/Library/Logs/`.

### A leaked key was committed

Removing a secret from the latest commit does not remove it from history. Rotate/revoke the key in Google Cloud first, then rewrite the history (for example `git filter-repo --replace-text replacements.txt`) and force-push. This repo's own history was scrubbed this way on 2026-10-31.

## Troubleshooting

### "salary_data.json not found"

This is expected if you haven't set up salary benchmarking. The `/apply` workflow skips this step automatically.

### Job search CLI tools not working

Make sure JDK 27 is available (`mise install` or `java -version`) and `.agents/skills/_bin/run-skill.zsh <portal>-search --mode local health` runs cleanly. The tools require network access to fetch job listings (or `JOB_TRACKER_BACKEND_URL` for `--mode remote`).

### LaTeX compilation errors

- CV: uses `lualatex` (pdflatex often fails on modern MiKTeX with `fontawesome5` font-expansion errors; lualatex handles the same sources cleanly)
- Cover letter: uses `xelatex` (for custom fonts in `OpenFonts/fonts/`)
- Make sure your LaTeX distribution includes the `moderncv` package

### Fonts not found in cover letter

The cover letter template expects fonts in `templates/cover-letters/OpenFonts/fonts/`. Make sure this directory exists and contains the Lato and Raleway font files.

### Stale `.claude/settings.json` / `.claude/settings.local.json`

Shared Claude Code permissions live in `.claude/settings.json` (scoped to `.agents/skills/_bin/run-skill.zsh:*`, `mise run:*`, and `mise:*`). Delete any legacy `.claude/settings.local.json` left over from older clones (or trim it to your own personal overrides):

```bash
rm .claude/settings.local.json
```

---

## 7. Remote Task Offload (Google Cloud Run & Cloud Scheduler)

You can offload routine sweeps (such as proposal expiration, due-sync processing, and background email inbox scanning) to execute unattended on Google Cloud Run while remaining **strictly $0 / always free tier** using Google Cloud Free Tier quotas:

- **Cloud Run**: Minimum instances = 0 (scale-to-zero compute). First 2M requests/month free.
- **Cloud Scheduler**: 1 scheduled routine sweep CRON job (Google provides 3 free jobs/month).
- **Artifact Registry & Cloud Build**: Sized within free tier limits.

### 1. Enable Required GCP APIs

```bash
gcloud services enable run.googleapis.com \
  cloudscheduler.googleapis.com \
  artifactregistry.googleapis.com \
  cloudbuild.googleapis.com \
  --project YOUR_PROJECT_ID
```

### 2. Create Artifact Registry Repository

```bash
gcloud artifacts repositories create job-tracker-backend \
  --repository-format=docker \
  --location=us-east1 \
  --description="Docker repository for job search tracker backend" \
  --project YOUR_PROJECT_ID
```

### 3. Configure Environment Variables

In your `.env.local`:

```bash
REMOTE_GCP_PROJECT=job-search-fnc314-dev
REMOTE_GCP_REGION=us-east1
REMOTE_SWEEP_CRON="0 */6 * * *"
REMOTE_BUILD_MODE=local   # "local" (uses Docker) or "cloud" (uses Cloud Build)
```

### 4. Deploy via Mise Tasks

All deployment and execution workflows are hidden behind `mise`:

```bash
# Build and deploy Cloud Run service (supporting --local Docker or --cloud Cloud Build)
mise run remote:deploy:service --local

# Deploy Cloud Scheduler CRON job (default: 4x/day routine sweep)
mise run remote:deploy:scheduler

# Or deploy both service and scheduler in sequence:
mise run remote:deploy:all --local

# Trigger an on-demand remote routine sweep:
mise run remote:sweep

# Tear down remote service and scheduler (guarantee $0 cost):
mise run remote:destroy
```
