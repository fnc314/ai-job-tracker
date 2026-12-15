#!/usr/bin/env zsh
#MISE description="Search job portals and collect new listings (auto/local/remote offload via Kotlin skill JARs or @backend)"
#MISE alias="scrape"
#USAGE flag "--mode <mode>" default="auto" help="Execution mode" {
#USAGE   choices "auto" "local" "remote"
#USAGE }
#USAGE flag "-q --query <keywords>" help="Override query terms (defaults to 'Android')"
#USAGE flag "--limit <limit>" default="20" help="Max results per portal"
#USAGE flag "--priority <priority>" help="Priority filter" {
#USAGE   choices "all" "high" "medium"
#USAGE }
#USAGE flag "--focus <focus>" help="Focus category filter"
#USAGE flag "--no-save-seen" help="Skip persisting scraped session to backend cache"
#USAGE flag "--json" help="Output results as JSON"
#USAGE flag "--health" help="Only check portal health (probe each portal)"

set -euo pipefail

cd "${MISE_PROJECT_ROOT}" || exit

MODE="${usage_mode:-auto}"
QUERY="${usage_query:-Android}"
LIMIT="${usage_limit:-20}"
HEALTH_ONLY="${usage_health:-false}"
JSON_OUT="${usage_json:-false}"
NO_SAVE_SEEN="${usage_no_save_seen:-false}"
PERSIST_FLAG="true"
if [[ "${NO_SAVE_SEEN}" == "true" ]]; then
  PERSIST_FLAG="false"
fi

case "${MODE:l}" in
  auto|local|remote) MODE="${MODE:l}" ;;
  *)
    printf '{"error":"Invalid --mode %s (expected auto, local, or remote)","code":"INVALID_MODE"}\n' "$MODE" >&2
    exit 1
    ;;
esac

FORMAT="table"
if [[ "${JSON_OUT}" == "true" ]]; then
  FORMAT="json"
fi

BACKEND_URL="${JOB_TRACKER_BACKEND_URL:-}"
BACKEND_URL="${BACKEND_URL%/}"
RUNNER="${MISE_PROJECT_ROOT}/.agents/skills/_bin/run-skill.zsh"

run_remote_scrape() {
  local -a curl_headers=(-H "Content-Type: application/json" -H "Accept: application/json")
  if [[ -n "${JOB_TRACKER_API_KEY:-}" ]]; then
    curl_headers+=(-H "X-Api-Key: ${JOB_TRACKER_API_KEY}")
  fi

  local tmp_body
  tmp_body="$(mktemp)"
  local http_code="000"
  if [[ "${HEALTH_ONLY}" == "true" ]]; then
    http_code=$(curl -sS -o "$tmp_body" -w "%{http_code}" "${curl_headers[@]}" "${BACKEND_URL}/scrape/health" || echo "000")
  else
    local payload
    payload=$(printf '{"terms":["%s"],"limitPerPortal":%s,"persist":%s}' "${QUERY//\"/\\\"}" "${LIMIT}" "${PERSIST_FLAG}")
    http_code=$(curl -sS -o "$tmp_body" -w "%{http_code}" -X POST "${curl_headers[@]}" -d "$payload" "${BACKEND_URL}/scrape/sessions" || echo "000")
  fi

  if [[ "$http_code" -ge 200 && "$http_code" -lt 300 ]]; then
    cat "$tmp_body"
    rm -f "$tmp_body"
    return 0
  fi

  if [[ "$http_code" -ge 400 && "$http_code" -lt 500 && "$http_code" != "000" ]]; then
    cat "$tmp_body" >&2
    rm -f "$tmp_body"
    return 2
  fi

  rm -f "$tmp_body"
  return 1
}

if [[ "$MODE" == "remote" || ( "$MODE" == "auto" && -n "$BACKEND_URL" ) ]]; then
  if [[ -z "$BACKEND_URL" ]]; then
    printf '{"error":"JOB_TRACKER_BACKEND_URL is not set for --mode remote","code":"REMOTE_UNAVAILABLE"}\n' >&2
    exit 1
  fi
  if run_remote_scrape; then
    exit 0
  else
    rc=$?
    if (( rc == 2 )) || [[ "$MODE" == "remote" ]]; then
      printf '{"error":"Backend scrape offload failed at %s","code":"REMOTE_UNAVAILABLE"}\n' "$BACKEND_URL" >&2
      exit 1
    fi
    print -r -- "[search:scrape] Remote backend unreachable; falling back to local skill JARs." >&2
  fi
fi

PORTAL_SKILLS=(
  ashby-search
  freehire-search
  greenhouse-search
  hn-hiring-search
  icims-search
  lever-search
  linkedin-search
  remoteok-search
  smartrecruiters-search
  taleo-search
  workable-search
  workday-search
)

for skill in "${PORTAL_SKILLS[@]}"; do
  skill_md="${MISE_PROJECT_ROOT}/.agents/skills/${skill}/SKILL.md"
  if [[ -f "$skill_md" ]] && grep -qE '^enabled:\s*false\b' -- "$skill_md"; then
    continue
  fi
  if [[ "${HEALTH_ONLY}" == "true" ]]; then
    "$RUNNER" "$skill" --mode local health --format json || true
  else
    print -r -- "=== ${skill} ==="
    if [[ "$skill" == "linkedin-search" ]]; then
      "$RUNNER" "$skill" --mode local search -q "$QUERY" -l "Pittsburgh, PA" --limit "$LIMIT" --format "$FORMAT" || true
    else
      "$RUNNER" "$skill" --mode local search -q "$QUERY" --limit "$LIMIT" --format "$FORMAT" || true
    fi
  fi
done
