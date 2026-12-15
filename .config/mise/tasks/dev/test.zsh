#!/usr/bin/env zsh
#MISE description="Run unit test suites across tools and libraries"
#MISE alias="test"
#USAGE arg "[target]" help="Specific test module or path to run"

set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit
"${MISE_PROJECT_ROOT}/gradlew" :records:parser:test :frontend:apps:cli:test "$@"
