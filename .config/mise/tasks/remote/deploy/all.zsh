#!/usr/bin/env zsh
#MISE description="Deploy Cloud Run service and Cloud Scheduler CRON job in sequence"
#USAGE flag "--local" help="Build image locally via Docker"
#USAGE flag "--cloud" help="Build image remotely using Cloud Build"

set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"

if [[ "${usage_local:-false}" = "true" ]]; then
  "${DIR}/service.zsh" --local
elif [[ "${usage_cloud:-false}" = "true" ]]; then
  "${DIR}/service.zsh" --cloud
else
  "${DIR}/service.zsh"
fi

"${DIR}/scheduler.zsh"

print -r -- "Complete remote pipeline deployed."
