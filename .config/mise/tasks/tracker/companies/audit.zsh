#!/usr/bin/env zsh
#MISE description="Audit Firestore companies collection to find and remove orphan/garbage records"
#USAGE flag "--dry-run" help="Preview orphan companies and garbage patterns without deleting"

set -euo pipefail

DRY_RUN="${usage_dry_run:-}"

if [[ -n "${DRY_RUN}" ]]; then
  print -r -- "Running company audit in DRY-RUN mode..."
  "${MISE_PROJECT_ROOT}/gradlew" :backend:service:run --args="--audit-companies --dry-run"
else
  if [[ "${TRACKER_ALLOW_WRITES:-0}" != "1" ]]; then
    print -u2 -r -- "Error: TRACKER_ALLOW_WRITES=1 is required to delete garbage companies (or pass --dry-run)." # noka: ZC1149 -- explicitly sent to stderr
    exit 1
  fi
  print -r -- "Running company audit against Firestore (will delete garbage companies)..."
  "${MISE_PROJECT_ROOT}/gradlew" :backend:service:run --args="--audit-companies"
fi
