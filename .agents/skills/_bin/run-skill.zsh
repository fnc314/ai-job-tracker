#!/usr/bin/env zsh
# Universal launcher for Kotlin skill tools across [local, auto, remote] execution modes.
# Usage: .agents/skills/_bin/run-skill.zsh <skill-id> [args...]
set -euo pipefail

SCRIPT_DIR="${0:A:h}"
REPO_ROOT="${SCRIPT_DIR:h:h:h}"

emit_error() {
  local code="$1"
  local message="$2"
  local skill_slug="${3:-}"
  local retryable="${4:-false}"
  local escaped_msg="${message//\\/\\\\}"
  escaped_msg="${escaped_msg//\"/\\\"}"
  if [[ -n "$skill_slug" ]]; then
    printf '{"error":"%s","code":"%s","skillId":"%s","retryable":%s}\n' \
      "$escaped_msg" "$code" "$skill_slug" "$retryable" >&2
  else
    printf '{"error":"%s","code":"%s","skillId":null,"retryable":%s}\n' \
      "$escaped_msg" "$code" "$retryable" >&2
  fi
}

if (( $# < 1 )); then
  emit_error "INVALID_ARGUMENT" "Usage: run-skill.zsh <skill-id> [args...]" "" "false"
  exit 1
fi

RAW_SKILL="$1"
shift

resolve_skill_mapping() {
  local raw="${1:l}"
  case "$raw" in
    ashby|ashby-search)
      SKILL_SLUG="ashby-search"
      GRADLE_PROJECT=":skills:search:ashby"
      SKILL_REL_DIR="backend/skills/search/ashby"
      ;;
    freehire|freehire-search)
      SKILL_SLUG="freehire-search"
      GRADLE_PROJECT=":skills:search:freehire"
      SKILL_REL_DIR="backend/skills/search/freehire"
      ;;
    greenhouse|greenhouse-search)
      SKILL_SLUG="greenhouse-search"
      GRADLE_PROJECT=":skills:search:greenhouse"
      SKILL_REL_DIR="backend/skills/search/greenhouse"
      ;;
    hn-hiring|hn-hiring-search|hacker-news|hackernews)
      SKILL_SLUG="hn-hiring-search"
      GRADLE_PROJECT=":skills:search:hn-hiring"
      SKILL_REL_DIR="backend/skills/search/hn-hiring"
      ;;
    icims|icims-search)
      SKILL_SLUG="icims-search"
      GRADLE_PROJECT=":skills:search:icims"
      SKILL_REL_DIR="backend/skills/search/icims"
      ;;
    lever|lever-search)
      SKILL_SLUG="lever-search"
      GRADLE_PROJECT=":skills:search:lever"
      SKILL_REL_DIR="backend/skills/search/lever"
      ;;
    linkedin|linkedin-search)
      SKILL_SLUG="linkedin-search"
      GRADLE_PROJECT=":skills:search:linkedin"
      SKILL_REL_DIR="backend/skills/search/linkedin"
      ;;
    remoteok|remoteok-search)
      SKILL_SLUG="remoteok-search"
      GRADLE_PROJECT=":skills:search:remoteok"
      SKILL_REL_DIR="backend/skills/search/remoteok"
      ;;
    smartrecruiters|smartrecruiters-search)
      SKILL_SLUG="smartrecruiters-search"
      GRADLE_PROJECT=":skills:search:smartrecruiters"
      SKILL_REL_DIR="backend/skills/search/smartrecruiters"
      ;;
    taleo|taleo-search)
      SKILL_SLUG="taleo-search"
      GRADLE_PROJECT=":skills:search:taleo"
      SKILL_REL_DIR="backend/skills/search/taleo"
      ;;
    workable|workable-search)
      SKILL_SLUG="workable-search"
      GRADLE_PROJECT=":skills:search:workable"
      SKILL_REL_DIR="backend/skills/search/workable"
      ;;
    workday|workday-search)
      SKILL_SLUG="workday-search"
      GRADLE_PROJECT=":skills:search:workday"
      SKILL_REL_DIR="backend/skills/search/workday"
      ;;
    job-scraper|upskill|job-application-assistant|interview-prep)
      SKILL_SLUG="$raw"
      GRADLE_PROJECT=":skills:workflow:${raw}"
      SKILL_REL_DIR="backend/skills/workflow/${raw}"
      ;;
    *)
      return 1
      ;;
  esac
}

if ! resolve_skill_mapping "$RAW_SKILL"; then
  emit_error "UNKNOWN_SKILL" "Unknown skill id '${RAW_SKILL}'." "" "false"
  exit 1
fi

EXEC_MODE="${SKILL_EXEC_MODE:-auto}"
FORCE_REBUILD="${SKILL_FORCE_REBUILD:-0}"
REMOTE_URL="${JOB_TRACKER_BACKEND_URL:-}"
FORWARD_ARGS=()

while (( $# > 0 )); do
  case "$1" in
    --mode)
      if (( $# < 2 )); then
        emit_error "INVALID_ARGUMENT" "Missing value for --mode (expected local, auto, or remote)." "$SKILL_SLUG" "false"
        exit 1
      fi
      EXEC_MODE="$2"
      shift 2
      ;;
    --mode=*)
      EXEC_MODE="${1#--mode=}"
      shift
      ;;
    --remote-url)
      if (( $# < 2 )); then
        emit_error "INVALID_ARGUMENT" "Missing value for --remote-url." "$SKILL_SLUG" "false"
        exit 1
      fi
      REMOTE_URL="$2"
      shift 2
      ;;
    --remote-url=*)
      REMOTE_URL="${1#--remote-url=}"
      shift
      ;;
    --rebuild)
      FORCE_REBUILD=1
      shift
      ;;
    *)
      FORWARD_ARGS+=("$1")
      shift
      ;;
  esac
done

EXEC_MODE="${EXEC_MODE:l}"
case "$EXEC_MODE" in
  local|auto|remote)
    ;;
  *)
    emit_error "INVALID_ARGUMENT" "Invalid execution mode '${EXEC_MODE}'. Expected one of: local, auto, remote." "$SKILL_SLUG" "false"
    exit 1
    ;;
esac

probe_remote_health() {
  local base_url="${1%/}"
  [[ -n "$base_url" ]] || return 1
  if ! command -v curl >/dev/null 2>&1; then
    return 1
  fi
  local -a headers=()
  if [[ -n "${JOB_TRACKER_API_KEY:-}" ]]; then
    headers=(-H "X-Api-Key: ${JOB_TRACKER_API_KEY}")
  fi
  curl -sf --connect-timeout 2 --max-time 3 "${headers[@]}" "${base_url}/health" >/dev/null 2>&1
}

if [[ "$EXEC_MODE" == "remote" ]]; then
  if [[ -z "${REMOTE_URL// }" ]]; then
    emit_error "REMOTE_UNAVAILABLE" "Execution mode 'remote' requires JOB_TRACKER_BACKEND_URL or --remote-url." "$SKILL_SLUG" "true"
    exit 1
  fi
  if ! probe_remote_health "$REMOTE_URL"; then
    emit_error "REMOTE_UNAVAILABLE" "Remote backend at '${REMOTE_URL}' is unreachable." "$SKILL_SLUG" "true"
    exit 1
  fi
fi

SKILL_DIR="${REPO_ROOT}/${SKILL_REL_DIR}"
if [[ ! -d "$SKILL_DIR" ]]; then
  emit_error "SKILL_NOT_FOUND" "Skill module directory '${SKILL_REL_DIR}' does not exist." "$SKILL_SLUG" "false"
  exit 1
fi

JAR_PATH="${SKILL_DIR}/build/libs/${SKILL_SLUG}-skill.jar"

needs_rebuild() {
  [[ "$FORCE_REBUILD" == "1" ]] && return 0
  [[ ! -f "$JAR_PATH" ]] && return 0

  local -a watch_paths=(
    "${SKILL_DIR}/src"
    "${SKILL_DIR}/build.gradle.kts"
    "${REPO_ROOT}/backend/skills/runtime/src"
    "${REPO_ROOT}/backend/skills/runtime/build.gradle.kts"
    "${REPO_ROOT}/backend/skills/search/core/src"
    "${REPO_ROOT}/backend/skills/search/core/build.gradle.kts"
    "${REPO_ROOT}/records/parser/src"
    "${REPO_ROOT}/records/proto/src"
  )

  local watch_path
  for watch_path in "${watch_paths[@]}"; do
    [[ -e "$watch_path" ]] || continue
    if [[ -f "$watch_path" ]]; then
      if [[ "$watch_path" -nt "$JAR_PATH" ]]; then
        return 0
      fi
    elif [[ -n "$(find "$watch_path" -type f -newer "$JAR_PATH" -print -quit 2>/dev/null)" ]]; then
      return 0
    fi
  done
  return 1
}

build_skill_jar() {
  local lock_root="${REPO_ROOT}/build/.skill-jar-locks"
  local lock_dir="${lock_root}/${SKILL_SLUG}.lock"
  mkdir -p "$lock_root"

  local attempts=0
  local max_attempts=120
  while ! mkdir "$lock_dir" 2>/dev/null; do
    attempts=$((attempts + 1))
    if (( attempts >= max_attempts )); then
      emit_error "BUILD_LOCK_TIMEOUT" "Timed out waiting for skill JAR build lock '${lock_dir}'." "$SKILL_SLUG" "true"
      exit 1
    fi
    sleep 1
  done

  cleanup_lock() {
    rmdir "$lock_dir" 2>/dev/null || true
  }
  trap cleanup_lock EXIT INT TERM

  if needs_rebuild; then
    if ! "${REPO_ROOT}/gradlew" -q -p "${REPO_ROOT}/backend" "${GRADLE_PROJECT}:skillJar" >&2; then
      emit_error "BUILD_FAILED" "Failed to compile ${GRADLE_PROJECT}:skillJar." "$SKILL_SLUG" "false"
      exit 1
    fi
  fi

  cleanup_lock
  trap - EXIT INT TERM
}

if needs_rebuild; then
  build_skill_jar
fi

if [[ ! -f "$JAR_PATH" ]]; then
  emit_error "JAR_MISSING" "Expected executable JAR was not produced at '${JAR_PATH}'." "$SKILL_SLUG" "false"
  exit 1
fi

export SKILL_EXEC_MODE="$EXEC_MODE"
if [[ -n "${REMOTE_URL// }" ]]; then
  export JOB_TRACKER_BACKEND_URL="$REMOTE_URL"
fi
exec java -jar "$JAR_PATH" "${FORWARD_ARGS[@]}"
