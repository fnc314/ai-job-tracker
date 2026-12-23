#!/usr/bin/env zsh
#MISE description="Install curated third-party enhancement skills into ./.agents/skills"
#USAGE flag "--firecrawl" help="Install curated Firecrawl CLI skills (firecrawl, firecrawl-scrape, firecrawl-search, firecrawl-job-postings)"
#USAGE flag "--tavily" help="Install Tavily search skill (requires TAVILY_API_KEY)"
#USAGE flag "--composio" help="Install Composio CLI skill"
#USAGE flag "--firebase" help="Install Firebase skills (firebase-firestore, firestore-rules-creation, firebase-auth-basics)"
#USAGE flag "--koin" help="Install Koin DI skills (koin, koin-setup, koin-diagnose)"
#USAGE flag "--android" help="Install Android/Compose skills (adaptive, navigation-3, r8-analyzer, android-cli)"
#USAGE flag "--gradle" help="Install Gradle skills (gradle-best-practices, gradle-wrapper-upgrade)"
#USAGE flag "--all" help="Install all curated third-party enhancement skills"
#USAGE flag "--dry-run" help="Print exact skills add commands without executing"
set -euo pipefail

DRY_RUN="${usage_dry_run:-false}"

run_add() {
  local repo="$1"
  shift
  for skill in "$@"; do
    local cmd=(mise exec -- skills add "$repo" --skill "$skill" -y --no-telemetry)
    if [[ "$DRY_RUN" == "true" ]]; then
      print -r -- "[dry-run] ${cmd[*]}"
    else
      "${cmd[@]}"
    fi
  done
}

any_flag=false
if [[ "${usage_all:-false}" == "true" ]]; then
  usage_firecrawl=true
  usage_tavily=true
  usage_composio=true
  usage_firebase=true
  usage_koin=true
  usage_android=true
  usage_gradle=true
fi

if [[ "${usage_firecrawl:-false}" == "true" ]]; then
  any_flag=true
  run_add "firecrawl/cli" firecrawl firecrawl-scrape firecrawl-search
  run_add "firecrawl/skills" firecrawl-job-postings
fi

if [[ "${usage_tavily:-false}" == "true" ]]; then
  any_flag=true
  if [[ -z "${TAVILY_API_KEY:-}" && "$DRY_RUN" != "true" ]]; then
    print -u2 -- "Warning: TAVILY_API_KEY is not set; tavily-search skill will require it at runtime."
  fi
  run_add "tavily-ai/tavily-skills" tavily-search
fi

if [[ "${usage_composio:-false}" == "true" ]]; then
  any_flag=true
  run_add "composio-community/opencode-skills" composio-cli
fi

if [[ "${usage_firebase:-false}" == "true" ]]; then
  any_flag=true
  run_add "firebase/agent-skills" firebase-firestore firestore-rules-creation firebase-auth-basics
fi

if [[ "${usage_koin:-false}" == "true" ]]; then
  any_flag=true
  run_add "InsertKoinIO/koin-skills" koin koin-setup koin-diagnose
fi

if [[ "${usage_android:-false}" == "true" ]]; then
  any_flag=true
  run_add "android/skills" adaptive navigation-3 r8-analyzer android-cli
fi

if [[ "${usage_gradle:-false}" == "true" ]]; then
  any_flag=true
  run_add "gradle/gradle-skills" gradle-best-practices gradle-wrapper-upgrade
fi

if [[ "$any_flag" == "false" ]]; then
  print -r -- "No third-party tool flags specified. Run 'mise run skills:install --help' to see available flags."
fi
