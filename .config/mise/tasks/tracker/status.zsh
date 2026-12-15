#!/usr/bin/env zsh
#MISE description="Update the status of an application"
#USAGE arg "<id>" help="Application ID (required)"
#USAGE arg "<status>" help="New status (required; case-insensitive)" {
#USAGE   choices "TRACKER_STATUS_UNSPECIFIED" "NO_RESPONSE" "OFFER_DECLINED" "APPLICATION_WITHDRAWN" "REJECTED" "PULLED" "DRAFTED" "SUBMITTED" "RECRUITER_SCREENED" "INTERVIEWING" "NEGOTIATING_PRE_OFFER" "OFFER" "NEGOTIATING_POST_OFFER" "HIRED" "DRAFTING" "RANKED"
#USAGE }
#USAGE flag "--note <note>" help="Optional context note"

set -euo pipefail

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="tracker status $*"
