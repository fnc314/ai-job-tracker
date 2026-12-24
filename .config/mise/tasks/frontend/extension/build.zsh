#!/usr/bin/env zsh
#MISE description="Build and package cross-browser MV3 extensions via Gradle"
#USAGE arg "[target]" help="Browser target (chromium, firefox, safari, all)" default="all"

set -euo pipefail

ROOT="${MISE_PROJECT_ROOT:-$(pwd)}"
TARGET="${usage_target:-all}"

case "${TARGET}" in
  chromium|firefox|safari)
    "${ROOT}/gradlew" -p "${ROOT}/frontend" ":browser-extensions:${TARGET}:packageBrowserExtension"
    ;;
  all)
    "${ROOT}/gradlew" -p "${ROOT}/frontend" \
      :browser-extensions:chromium:packageBrowserExtension \
      :browser-extensions:firefox:packageBrowserExtension \
      :browser-extensions:safari:packageBrowserExtension
    ;;
  *)
    echo "Unknown browser extension target: ${TARGET} (expected: chromium, firefox, safari, all)" >&2
    exit 1
    ;;
esac
