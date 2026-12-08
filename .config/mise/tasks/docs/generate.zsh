#!/usr/bin/env zsh
#MISE description="Generate aggregated Dokka API documentation HTML from workspace root"
#MISE alias="docs:generate"
set -eu

google_services_json="${MISE_PROJECT_ROOT}/frontend/apps/android/google-services.json"
if [[ ! -f "$google_services_json" ]]; then
  trap 'rm -f "$google_services_json"' EXIT
  cp "${google_services_json}.example" "$google_services_json"
fi

"${MISE_PROJECT_ROOT}/gradlew" :dokkaGenerateHtml --stacktrace "$@"
