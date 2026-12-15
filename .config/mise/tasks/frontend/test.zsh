#!/usr/bin/env zsh
#MISE description="Run frontend unit and architectural tests (core-data, apps-core Konsist)"
set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit
"${MISE_PROJECT_ROOT}/gradlew" :frontend:core:data:jvmTest :frontend:apps:core:jvmTest "$@"
