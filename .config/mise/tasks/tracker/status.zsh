#!/usr/bin/env zsh
#MISE description="Update the status of an application"
#USAGE arg "<id>" help="Application ID (required)"
#USAGE arg "<status>" help="New status (required; case-insensitive)" {
#USAGE   choices "TRACKER_STATUS_UNSPECIFIED" "NO_RESPONSE" "OFFER_DECLINED" "APPLICATION_WITHDRAWN" "REJECTED" "PULLED" "DRAFTED" "SUBMITTED" "RECRUITER_SCREENED" "INTERVIEWING" "NEGOTIATING_PRE_OFFER" "OFFER" "NEGOTIATING_POST_OFFER" "HIRED" "DRAFTING" "RANKED"
#USAGE }
#USAGE flag "--note <note>" help="Optional context note"

set -euo pipefail

cli_args=("tracker" "status" "$@")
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
