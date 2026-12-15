#!/usr/bin/env zsh
#MISE description="Serve the unified /scrape review HTML page locally with 1-click live Firestore and JSON updates"
#USAGE flag "-p --port <port>" default="4173" help="Localhost port (default: 4173)"
#USAGE flag "-o --output <output>" help="Output HTML path (default: reports/scrape-review.html)"
#USAGE flag "--json-output <json>" help="Output JSON data path (default: reports/scrape-review.json)"
#USAGE flag "--no-refresh" help="Serve existing snapshot without querying Firestore on startup"
#USAGE flag "--open" help="Open the review page in your default browser"

set -euo pipefail

cli_args=("scrape" "serve" "$@")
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
