#!/usr/bin/env zsh
#MISE description="Inspect or configure employer application limit policy (subcommands: get, set)"

set -euo pipefail

args_str="tracker companies policy"
for arg in "$@"; do
  escaped="${arg//\\/\\\\}"
  escaped="${escaped//\"/\\\"}"
  args_str+=" \"${escaped}\""
done

exec "${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="${args_str}"
