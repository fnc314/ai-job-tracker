#!/usr/bin/env zsh
#MISE description="Open the interactive roadmap manager (Kotlin TUI). Use ↑/↓ to navigate, Enter to inspect."
#USAGE arg "[subcommand]" help="i or e to jump to a specific item" {
#USAGE   choices "i" "e"
#USAGE }
#USAGE arg "[item-id]" help="Roadmap item ID (e.g., RM-001)"

set -euo pipefail

AIJT_ROADMAP_TUI_BIN="${MISE_PROJECT_ROOT}/frontend/apps/internal/terminal/roadmap/build/install/roadmap/bin/roadmap"

if [[ ! -f "${AIJT_ROADMAP_TUI_BIN}" ]]; then
  "${MISE_PROJECT_ROOT}/gradlew" -p "${MISE_PROJECT_ROOT}/frontend" :apps:internal:terminal:roadmap:installDist
fi

ARGS=()
[[ -n "${usage_subcommand:-}" ]] && ARGS+=("$usage_subcommand")
[[ -n "${usage_item_id:-}" ]] && ARGS+=("$usage_item_id")
export ROADMAP_OPTS="--enable-native-access=ALL-UNNAMED"
"${AIJT_ROADMAP_TUI_BIN}" "${ARGS[@]}"
