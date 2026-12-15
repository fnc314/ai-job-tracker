#!/usr/bin/env zsh
#MISE description="Run Detekt static analysis across records, backend, internal, tests, and frontend"
#MISE alias="detekt"
#USAGE arg "[target]" help="Subsystem to check" default="all" {
#USAGE   choices "all" "records" "backend" "internal" "tests" "frontend"
#USAGE }
#USAGE flag "-f --fix" help="Auto-correct supported formatting and style violations" default="false"
set -eu

cd "${MISE_PROJECT_ROOT}" || exit

target="${usage_target:-all}"
TASKS=()
case "${target}" in
  all)
    TASKS=(:records:detekt :backend:detekt :internal:detekt :tests:detekt :frontend:detekt)
    ;;
  records|backend|internal|tests|frontend)
    TASKS=(":${target}:detekt")
    ;;
  *)
    print -r -- "Unknown detekt target: '${target}'. Expected one of: all, records, backend, internal, tests, frontend." >&2
    exit 1
    ;;
esac

GRADLE_ARGS=()
if [[ "${usage_fix:-false}" = "true" ]]; then
  GRADLE_ARGS+=("-Pdetekt.autoCorrect=true")
fi
for arg in "$@"; do
  case "$arg" in
    -f|--fix|"${target}") ;;
    *) GRADLE_ARGS+=("$arg") ;;
  esac
done

"${MISE_PROJECT_ROOT}/gradlew" "${TASKS[@]}" "${GRADLE_ARGS[@]}"
