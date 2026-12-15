#!/usr/bin/env zsh
#MISE description="Recalculate company metrics locally and update Firestore directly"
#USAGE flag "--company-id <id>" help="Target company ID to recalculate (default: ALL)"

set -euo pipefail

COMPANY_ARG=""
if [[ -n "${usage_company_id:-}" ]]; then
  COMPANY_ARG="${usage_company_id}"
fi

TARGET_LABEL="ALL"
if [[ -n "$COMPANY_ARG" ]]; then
  TARGET_LABEL="$COMPANY_ARG"
fi

print -r -- "Recalculating company metrics locally (target: $TARGET_LABEL)..."
if [[ -n "${COMPANY_ARG}" ]]; then
  "${MISE_PROJECT_ROOT}/gradlew" :backend:service:run --args="--recalculate ${COMPANY_ARG}"
else
  "${MISE_PROJECT_ROOT}/gradlew" :backend:service:run --args="--recalculate"
fi
