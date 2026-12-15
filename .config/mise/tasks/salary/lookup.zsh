#!/usr/bin/env zsh
#MISE description="Look up salary benchmark data"
#MISE alias="salary"
#USAGE arg "[company]" help="Company name to search for"
#USAGE flag "--city <city>" help="Filter by city name"
#USAGE flag "--json" help="Output as JSON"
#USAGE flag "--list-all" help="List all companies"
#USAGE flag "--validate" help="Validate salary data file and print a report, then exit"

set -euo pipefail

cli_args=("salary" "$@")
gradle_args=()
for arg in "${cli_args[@]}"; do
  if [[ "$arg" == *'"'* && "$arg" == *"'"* ]]; then
    print -ru2 -- "Cannot pass an argument containing both single and double quotes through Gradle --args"
    exit 2
  elif [[ "$arg" == *'"'* ]]; then
    gradle_args+=("'$arg'")
  else
    gradle_args+=("\"$arg\"")
  fi
done

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="${(j: :)gradle_args}"
