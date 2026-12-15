#!/usr/bin/env zsh
#MISE description="Run a Kotlin skill tool via local JAR, remote backend, or auto mode"
#MISE alias="run-skill"
set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit
"${MISE_PROJECT_ROOT}/.agents/skills/_bin/run-skill.zsh" "$@"
