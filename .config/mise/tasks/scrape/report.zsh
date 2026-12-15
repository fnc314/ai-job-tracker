#!/usr/bin/env zsh
#MISE description="Run the unified scrape pipeline, refresh JSON, and open the review page"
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
exec mise run search:scrape "$@"
