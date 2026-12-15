#!/usr/bin/env zsh
#MISE description="Generate the unified /scrape review HTML page and JSON snapshot"
#USAGE flag "-o --output <output>" help="Output HTML path (default: reports/scrape-review.html)"
#USAGE flag "--json-output <json>" help="Output JSON data path (default: reports/scrape-review.json)"
#USAGE flag "--sync-matched" help="Persist auto-matched APPLIED/CLOSED tracker matches back to Firestore and seen_jobs.json"

set -euo pipefail

cli_args=("scrape" "report" "$@")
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
