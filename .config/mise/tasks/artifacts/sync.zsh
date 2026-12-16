#!/usr/bin/env zsh
#MISE description="Sync local job-applications files into GCS and Firestore artifact subcollections"
#USAGE flag "--dry-run" help="Preview changes without writing"
#USAGE flag "--company <company>" help="Limit to a specific company directory"
#USAGE flag "--upload" help="Upload missing/updated artifacts to GCS and bind storage/remoteUrl in Firestore"
#USAGE flag "--include-untracked" help="Also upload local directories without a Firestore application doc to GCS"

set -euo pipefail

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="artifacts sync $*"
