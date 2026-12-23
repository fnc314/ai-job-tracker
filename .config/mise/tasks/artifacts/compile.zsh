#!/usr/bin/env zsh
#MISE description="Compile a Typst CV or cover letter (.typ) to PDF using the workspace template root"
#USAGE arg "<source>" help="Path to the .typ source file to compile"
#USAGE arg "[output]" help="Optional destination .pdf path (defaults to <source-stem>.pdf)"

set -euo pipefail

SOURCE_FILE="${usage_source:-${1:-}}"
if [[ -z "$SOURCE_FILE" ]]; then
  echo "Usage: mise run artifacts:compile <source.typ> [output.pdf]" >&2
  exit 1
fi

OUTPUT_FILE="${usage_output:-${2:-${SOURCE_FILE%.typ}.pdf}}"
WORKSPACE_ROOT="${WORKSPACE_ROOT:-$(git rev-parse --show-toplevel)}"

exec typst compile --root "$WORKSPACE_ROOT" "$SOURCE_FILE" "$OUTPUT_FILE"
