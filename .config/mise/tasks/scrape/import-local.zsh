#!/usr/bin/env zsh
#MISE description="Import local job-scraper/seen_jobs.json history into Firestore scrape cache"
#MISE alias="scrape:import-local"
set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit
arg_string="--import-local-scrapes"
for arg in "$@"; do
  arg_string="${arg_string} ${arg}"
done
"${MISE_PROJECT_ROOT}/gradlew" -q -p "${MISE_PROJECT_ROOT}/backend" :service:run --args="${arg_string}"
