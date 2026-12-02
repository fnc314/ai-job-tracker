#!/usr/bin/env zsh
#MISE description="Run Detekt static analysis across records, backend, internal, and frontend"
#MISE alias="detekt"
set -eu

cd "${MISE_PROJECT_ROOT}"
"${MISE_PROJECT_ROOT}/gradlew" :records:detekt :backend:detekt :internal:detekt "$@"
mise run frontend:detekt "$@"
