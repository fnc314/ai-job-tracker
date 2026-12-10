#!/usr/bin/env zsh
#MISE description="Single write path for the job search tracker store (subcommands: check, seed, list, get, add, edit, merge, reclassify, status, score, event, align, rank, backfill, companies)"
#MISE alias="tracker"

set -euo pipefail

args_str="tracker"
for arg in "$@"; do
  escaped="${arg//\\/\\\\}"
  escaped="${escaped//\"/\\\"}"
  args_str+=" \"${escaped}\""
done

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="${args_str}"
