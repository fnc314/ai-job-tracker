#!/usr/bin/env zsh
#MISE description="Add an event to an application's history"
#USAGE arg "<id>" help="Application ID (required)"
#USAGE arg "<event_type>" help="Event type (required)" {
#USAGE   choices "TRACKER_EVENT_TYPE_UNSPECIFIED" "APPLY" "ACKNOWLEDGE" "RECRUITER_SCREEN_EVENT" "SCHEDULE_INTERVIEW" "COMPLETE_INTERVIEW" "ASSESS" "VISIT_ONSITE" "OFFER_EVENT" "ACCEPT_OFFER" "DECLINE_OFFER" "REJECT" "GHOST" "WITHDRAW" "SEND_FOLLOW_UP" "TAILOR_DOCUMENT" "RECALCULATE_FIT" "ADD_ARTIFACT" "ADD_NOTE" "IMPORT" "CORRECT_STATUS" "RECRUITER_OUTREACH" "DISCOVER"
#USAGE }

set -euo pipefail

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="tracker event $*"
