#!/usr/bin/env zsh
#MISE description="Lint GitHub Actions workflows with actionlint (with pyflakes/shellcheck integration)"
#MISE alias="actionlint"
set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit
actionlint -color -debug -verbose "$@"
