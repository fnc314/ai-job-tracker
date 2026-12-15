#!/usr/bin/env zsh
#MISE description="Build all composite subsystems across records, backend, and frontend"

set -eu
cd "${MISE_PROJECT_ROOT}" || exit
"${MISE_PROJECT_ROOT}/gradlew" buildAll "$@"
