#!/usr/bin/env zsh
#MISE description="Run the unified Kotlin job scrape pipeline"
#MISE alias="scrape"
#USAGE flag "--mode <mode>" default="auto" help="Execution mode" {
#USAGE   choices "auto" "local" "remote"
#USAGE }
#USAGE flag "-q --query <keywords>" help="Override the six configured role queries"
#USAGE flag "--focus <focus>" help="Focus category or phrase"
#USAGE flag "--portal <portal>" help="Limit search to one portal slug"
#USAGE flag "-l --location <location>" help="Location filter forwarded to portals"
#USAGE flag "--limit <limit>" default="20" help="Max results per portal"
#USAGE flag "--priority <priority>" help="Priority filter" {
#USAGE   choices "all" "high" "medium"
#USAGE }
#USAGE flag "--no-save-seen" help="Skip persisting scraped session to backend cache"
#USAGE flag "--json" help="Output results as JSON"
#USAGE flag "--health" help="Only check portal health (probe each portal)"
#USAGE flag "--no-open" help="Do not open the review page after the scrape"
#USAGE flag "-p --port <port>" default="4173" help="Local review server port"

set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit

quote_gradle_args() {
  gradle_args=()
  for arg in "$@"; do
    if [[ "$arg" == *'"'* && "$arg" == *"'"* ]]; then
      print -u2 -- "Cannot pass an argument containing both single and double quotes through Gradle --args"
      exit 2
    elif [[ "$arg" == *'"'* ]]; then
      gradle_args+=("'$arg'")
    else
      gradle_args+=("\"$arg\"")
    fi
  done
}

cli_args=(scrape run --mode "${usage_mode:-auto}" --limit "${usage_limit:-20}" --priority "${usage_priority:-all}")
if [[ -n "${usage_query:-}" ]]; then
  cli_args+=(--query "$usage_query")
fi
[[ -n "${usage_focus:-}" ]] && cli_args+=(--focus "$usage_focus")
[[ -n "${usage_portal:-}" ]] && cli_args+=(--portal "$usage_portal")
[[ -n "${usage_location:-}" ]] && cli_args+=(--location "$usage_location")
[[ "${usage_no_save_seen:-false}" == "true" ]] && cli_args+=(--no-save-seen)
[[ "${usage_json:-false}" == "true" ]] && cli_args+=(--json)
[[ "${usage_health:-false}" == "true" ]] && cli_args+=(--health)

quote_gradle_args "${cli_args[@]}"
"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="${(j: :)gradle_args}"

if [[ "${usage_no_open:-false}" == "true" || "${usage_health:-false}" == "true" || "${usage_json:-false}" == "true" ]]; then
  exit 0
fi

serve_args=(scrape serve --port "${usage_port:-4173}" --open)
quote_gradle_args "${serve_args[@]}"
"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="${(j: :)gradle_args}"
