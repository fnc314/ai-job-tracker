#!/usr/bin/env zsh
#MISE description="Register and upload one or more artifact files (or a directory) to GCS"
#USAGE arg "<id>" help="Application ID"
#USAGE flag "--kind <kind>" help="Artifact type (e.g. artifact:cv)"
#USAGE flag "--path <path>" help="Local file or directory path (repeatable)"
#USAGE flag "--filename <filename>" help="Override stored filename (single-file only)"
#USAGE flag "--lazy" help="Skip files already uploaded with matching sha256"
#USAGE flag "--no-upload" help="Record the path only"
#USAGE flag "--dry-run" help="Preview without writing"

set -euo pipefail

exec "${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="artifacts add $*"
