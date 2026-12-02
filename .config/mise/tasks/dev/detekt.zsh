#!/usr/bin/env zsh
#MISE description="Run Detekt static analysis across records, backend, internal, tests, and frontend"
#MISE alias="detekt"
set -eu

cd "${MISE_PROJECT_ROOT}"
set +e
"${MISE_PROJECT_ROOT}/gradlew" :records:detekt :backend:detekt :internal:detekt :tests:common:detekt :tests:architecture:detekt :tests:standards:detekt "$@"
subsystem_status=$?
mise run frontend:detekt "$@"
frontend_status=$?
set -e

if (( subsystem_status != 0 || frontend_status != 0 )); then
  exit 1
fi
