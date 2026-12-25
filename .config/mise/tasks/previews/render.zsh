#!/usr/bin/env zsh
#MISE description="List and render multi-size Compose @Preview screenshots headlessly via android CLI"
#USAGE flag "--list" help="Only list discovered @Preview and MultiPreview FQNs"
#USAGE flag "--reference <ref>" help="Gradle preview reference" default="gradle://.?:frontend:apps:android@debug"

set -euo pipefail

REF="${usage_reference:-gradle://.?:frontend:apps:android@debug}"
OUT_DIR="generated/previews"
mkdir -p "$OUT_DIR"

if [[ "${usage_list:-false}" == "true" ]]; then
  android preview list --reference "$REF" --all --format=text
  exit 0
fi

echo "Discovering @Preview functions for $REF..."
android preview list --reference "$REF" --all --format=json > "$OUT_DIR/previews-index.json"
echo "Saved preview index to $OUT_DIR/previews-index.json"
