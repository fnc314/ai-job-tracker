#!/usr/bin/env zsh
#MISE description="Migrate zero-application companies to potentials collection"
#USAGE flag "--dry-run" help="Report only; do not modify Firestore" default="false"
#
# Without TRACKER_ALLOW_WRITES=1, runs in dry-run mode (report only).
# With TRACKER_ALLOW_WRITES=1, actually deletes garbage and migrates to potentials.

set -euo pipefail

DRY_RUN_FLAG=""
for arg in "$@"; do
  if [[ "$arg" = "--dry-run" ]]; then
    DRY_RUN_FLAG="--dry-run"
  fi
done

if [[ "${TRACKER_ALLOW_WRITES:-0}" != "1" ]] && [[ -z "$DRY_RUN_FLAG" ]]; then
  print -r -- "Running migration in DRY-RUN mode (set TRACKER_ALLOW_WRITES=1 to execute)..."
  DRY_RUN_FLAG="--dry-run"
fi

if [[ -n "$DRY_RUN_FLAG" ]]; then
  print -r -- "Running migration in DRY-RUN mode..."
else
  print -r -- "⚠️  Executing migration with WRITE access. This will:"
  print -r -- "  - Delete garbage companies from Firestore"
  print -r -- "  - Move zero-app companies to the 'potentials' collection"
  print -r -- "  - Keep motorola and motorola-solutions in companies"
fi

"${MISE_PROJECT_ROOT}/gradlew" :backend:service:run --args="--migrate-potentials ${DRY_RUN_FLAG}"
