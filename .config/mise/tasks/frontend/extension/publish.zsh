#!/usr/bin/env zsh
#MISE description="Publish packaged MV3 browser extension to its dedicated storefront (placeholder)"
#USAGE arg "<target>" help="Browser storefront target (chromium, firefox, safari)"

set -euo pipefail

ROOT="${MISE_PROJECT_ROOT:-$(pwd)}"
TARGET="${usage_target:?target is required}"

case "${TARGET}" in
  chromium|firefox|safari)
    "${ROOT}/gradlew" -p "${ROOT}/frontend" ":apps:browser-extensions:${TARGET}:publishBrowserExtension"
    ;;
  *)
    echo "Unknown storefront target: ${TARGET} (expected: chromium, firefox, safari)" >&2
    exit 1
    ;;
esac
