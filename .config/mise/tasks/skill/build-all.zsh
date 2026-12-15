#!/usr/bin/env zsh
#MISE description="Assemble executable fat JARs for all Kotlin skill tools"
#MISE alias="build-skills"
set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit
"${MISE_PROJECT_ROOT}/gradlew" -p "${MISE_PROJECT_ROOT}/backend" assembleAllSkillJars "$@"
