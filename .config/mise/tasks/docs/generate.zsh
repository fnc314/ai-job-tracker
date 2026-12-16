#!/usr/bin/env zsh
#MISE description="Generate aggregated Dokka API documentation HTML from workspace root"
#MISE alias="docs:generate"
set -eu

google_services_json="${MISE_PROJECT_ROOT}/frontend/apps/android/google-services.json"
if [[ ! -f "$google_services_json" ]]; then
  trap 'rm -f "$google_services_json"' EXIT
  cp "${google_services_json}.example" "$google_services_json"
fi

GRADLE_ARGS=()
if [[ "${CI:-false}" == "true" || "${GITHUB_ACTIONS:-false}" == "true" ]]; then
  GRADLE_ARGS+=(
    "--max-workers=2"
    "-Dorg.gradle.jvmargs=-Xmx3072M -XX:MaxMetaspaceSize=1024M -Dfile.encoding=UTF-8"
    "-Dkotlin.daemon.jvmargs=-Xmx2048M"
    "-Pdokka.isolation=process"
    "-Pdokka.worker.maxHeapSize=3g"
  )
fi

"${MISE_PROJECT_ROOT}/gradlew" :dokkaGenerateHtml --stacktrace "${GRADLE_ARGS[@]}" "$@"
