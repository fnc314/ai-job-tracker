#!/usr/bin/env zsh
#MISE description="Run first-time setup (validate environment, scaffold local profiles, optional agent onboarding)"
#MISE alias="setup"
#USAGE flag "--check" help="Show readiness report without writing"
#USAGE flag "--sheet" help="Sync the Google Sheet after mock injection"
#USAGE flag "--count <count>" help="Number of synthetic applications to create"
#USAGE flag "--onboard" help="Launch interactive agentic /setup onboarding after scaffolding"
#USAGE flag "--agent <agent>" help="Agent CLI to invoke for --onboard (auto, claude, gemini, opencode, codex)" default="auto"

set -euo pipefail

ROOT="${MISE_PROJECT_ROOT:-$(pwd)}"
SKILL_DIR="${ROOT}/.agents/skills/job-application-assistant"
ENV_LOCAL="${ROOT}/.env.local"

CHECK_MODE="${usage_check:-false}"
ONBOARD_MODE="${usage_onboard:-false}"
AGENT_CHOICE="${usage_agent:-auto}"

scaffold_profile() {
  local target_name="$1"
  local example_name="$2"
  local target_path="${SKILL_DIR}/${target_name}"
  local example_path="${SKILL_DIR}/${example_name}"

  if [[ -f "${target_path}" ]]; then
    echo "[setup] ${target_name}: OK (local file present)"
    return 0
  fi

  if [[ "${CHECK_MODE}" == "true" ]]; then
    echo "[setup] ${target_name}: MISSING (run 'mise run setup' to scaffold from ${example_name})"
    return 0
  fi

  if [[ ! -f "${example_path}" ]]; then
    echo "[setup] WARN: example scaffold not found at ${example_path}" >&2
    return 0
  fi

  cp "${example_path}" "${target_path}"
  echo "[setup] Scaffolded ${target_name} from ${example_name} (gitignored). Run '/setup' to personalize."
}

resolve_agent_cli() {
  local candidate=""
  if [[ "${AGENT_CHOICE}" != "auto" && -n "${AGENT_CHOICE}" ]]; then
    candidate="${AGENT_CHOICE}"
  elif [[ -n "${AI_AGENT_CLI:-}" ]]; then
    # Use existing shell/env value as-is without duplicating into .env.local
    candidate="${AI_AGENT_CLI}"
  else
    for cli in claude gemini opencode codex; do
      if command -v "${cli}" >/dev/null 2>&1; then
        candidate="${cli}"
        break
      fi
    done
  fi
  echo "${candidate}"
}

persist_env_local_if_needed() {
  local key="$1"
  local val="$2"
  [[ -z "${val}" ]] && return 0
  # Never duplicate if already set in shell environment or .env.local
  if [[ -n "${(P)key:-}" ]]; then
    return 0
  fi
  if [[ -f "${ENV_LOCAL}" ]] && grep -qE "^${key}=" "${ENV_LOCAL}"; then
    return 0
  fi
  printf '%s=%s\n' "${key}" "${val}" >> "${ENV_LOCAL}"
  echo "[setup] Saved ${key} to .env.local (gitignored)."
}

scaffold_profile "01-candidate-profile.md" "01-candidate-profile.example.md"
scaffold_profile "02-behavioral-profile.md" "02-behavioral-profile.example.md"

"${ROOT}/gradlew" -q :frontend:apps:cli:run --args="tracker check"

if [[ "${ONBOARD_MODE}" == "true" && "${CHECK_MODE}" != "true" ]]; then
  if [[ ! -t 0 || -n "${CI:-}" ]]; then
    echo "[setup] Non-interactive environment detected; run '/setup' in your AI CLI to complete onboarding."
    exit 0
  fi

  RESOLVED_AGENT="$(resolve_agent_cli)"
  if [[ -z "${RESOLVED_AGENT}" ]]; then
    echo "[setup] No supported AI CLI (claude, gemini, opencode, codex) found on PATH. Run '/setup' manually."
    exit 0
  fi

  if [[ "${AGENT_CHOICE}" != "auto" ]]; then
    persist_env_local_if_needed "AI_AGENT_CLI" "${RESOLVED_AGENT}"
  fi

  echo "[setup] Launching agentic /setup via '${RESOLVED_AGENT}'..."
  case "${RESOLVED_AGENT}" in
    claude)   exec claude "/setup" ;;
    gemini)   exec gemini "/setup" ;;
    opencode) exec opencode ;;
    codex)    exec codex ;;
    *)        exec "${RESOLVED_AGENT}" ;;
  esac
fi
