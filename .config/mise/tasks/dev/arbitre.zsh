#!/usr/bin/env zsh
#MISE description="Lint GitHub Actions workflows with Arbitre (with pyflakes/shellcheck integration)"
#MISE alias="arbitre"
set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit
arbitre --profile correctness --color --debug --verbose "$@"
