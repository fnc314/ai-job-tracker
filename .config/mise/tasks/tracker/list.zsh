#!/usr/bin/env zsh
#MISE description="List applications with optional filters"
#USAGE flag "--status <status>" help="Filter by status"
#USAGE flag "--open" help="Only open applications"
#USAGE flag "--limit <limit>" help="Max results to return"
#USAGE flag "--json" help="Output as JSON"

set -euo pipefail

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="tracker list $*"
