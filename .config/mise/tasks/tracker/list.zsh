#!/usr/bin/env zsh
#MISE description="List applications with optional filters"
#USAGE flag "--status <status>" help="Filter by status (repeatable)" {
#USAGE   choices "TRACKER_STATUS_UNSPECIFIED" "NO_RESPONSE" "OFFER_DECLINED" "APPLICATION_WITHDRAWN" "REJECTED" "PULLED" "DRAFTED" "SUBMITTED" "RECRUITER_SCREENED" "INTERVIEWING" "NEGOTIATING_PRE_OFFER" "OFFER" "NEGOTIATING_POST_OFFER" "HIRED" "DRAFTING" "RANKED"
#USAGE }
#USAGE flag "--open" help="Only open applications"
#USAGE flag "--limit <limit>" help="Max results to return"
#USAGE flag "--json" help="Output as JSON"

set -euo pipefail

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="tracker list $*"
