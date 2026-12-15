#!/usr/bin/env zsh
#MISE description="Run unit and parser tests across records"
set -eu
"${MISE_PROJECT_ROOT}/gradlew" :records:parser:test "$@"
