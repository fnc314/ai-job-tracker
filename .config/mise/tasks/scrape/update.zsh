#!/usr/bin/env zsh
#MISE description="Update scraped posting status (closed, applied, ignore, reopen) in Firestore, seen_jobs.json, and review HTML/JSON"
#USAGE arg "<target>" var=#true help="One or more posting IDs or URLs"
#USAGE flag "--closed" help="Mark posting(s) as closed / no longer accepting applications"
#USAGE flag "--applied" help="Mark posting(s) as already applied"
#USAGE flag "--ignore" help="Mark posting(s) as ignored"
#USAGE flag "--reopen" help="Reopen posting(s) back to NEW"
#USAGE flag "--reason <reason>" help="Optional closure or dismissal rationale"
#USAGE flag "--app-id <id>" help="Optional tracker application ID to link when using --applied"
#USAGE flag "-o --output <output>" help="Output HTML path (default: reports/scrape-review.html)"
#USAGE flag "--json-output <json>" help="Output JSON data path (default: reports/scrape-review.json)"
#USAGE flag "--no-regen" help="Skip rewriting scrape-review.json and scrape-review.html"
#USAGE flag "--json" help="Emit machine-readable JSON output"

set -euo pipefail

cli_args=("scrape" "update" "$@")
gradle_args=()
for arg in "${cli_args[@]}"; do
  if [[ "$arg" == *'"'* && "$arg" == *"'"* ]]; then
    print -u2 -- "Cannot pass an argument containing both single and double quotes through Gradle --args"
    exit 2
  elif [[ "$arg" == *'"'* ]]; then
    gradle_args+=("'$arg'")
  else
    gradle_args+=("\"$arg\"")
  fi
done

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="${(j: :)gradle_args}"
