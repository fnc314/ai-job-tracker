#!/usr/bin/env zsh
#MISE description="Validate Firecrawl provider configuration and API-key setup"
set -eu

config_file="${MISE_PROJECT_ROOT}/.config/firecrawl/providers.json"

if ! command -v jq >/dev/null 2>&1; then
  print -u2 -- "Error: jq is required to validate ${config_file}."
  exit 1
fi

if ! jq -e '(.providers | length == 18) and (.providers | all(.[]; .enabled == true))' "${config_file}" >/dev/null; then
  print -u2 -- "Error: ${config_file} must define exactly 18 providers, all with enabled=true."
  exit 1
fi

if [[ -z "${FIRECRAWL_API_KEY:-}" ]]; then
  print -u2 -- "Warning: FIRECRAWL_API_KEY is not set; local config validation can still pass."
else
  print -r -- "FIRECRAWL_API_KEY is configured."
fi

print -r -- "Firecrawl provider config is valid (18 enabled providers)."