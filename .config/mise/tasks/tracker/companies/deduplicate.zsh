#!/usr/bin/env zsh
#MISE description="Deduplicate Firestore companies collection and align applications.companyId to canonical slugs"
#USAGE flag "--dry-run" help="Preview planned company merges and application updates without mutating Firestore"

set -euo pipefail

DRY_RUN="${usage_dry_run:-}"

if [[ -n "${DRY_RUN}" ]]; then
  print -r -- "Running companies deduplication in DRY-RUN mode..."
  "${MISE_PROJECT_ROOT}/gradlew" :backend:service:run --args="--deduplicate-companies --dry-run"
else
  if [[ "${TRACKER_ALLOW_WRITES:-0}" != "1" ]]; then
    print -u2 -r -- "Error: TRACKER_ALLOW_WRITES=1 is required to mutate Firestore (or pass --dry-run)." # noka: ZC1149 -- explicitly sent to stderr
    exit 1
  fi
  print -r -- "Running companies deduplication against Firestore..."
  "${MISE_PROJECT_ROOT}/gradlew" :backend:service:run --args="--deduplicate-companies"
fi
