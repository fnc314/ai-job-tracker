#!/usr/bin/env zsh
#MISE description="Collect Gradle build reports across included builds and launch the interactive gradle-build-viewer TUI"
#USAGE flag "-p --port <port>" help="Loopback HTTP server port (forwarded as -PbuildReportPort=<port>)"
#USAGE flag "--serve-only" help="Start the local loopback HTTP server (:serveBuildReport) without launching the TUI"
#USAGE flag "-r --refresh" help="Force fresh report collection across all projects (--rerun-tasks)"
#USAGE flag "--offline" help="Skip Gradle collection and open the cached workspace-report.json directly"
#USAGE flag "--summary" help="Print a non-interactive workspace summary and exit"
#USAGE flag "--project <path>" help="Initial project filter query"
#USAGE flag "--root <dir>" help="Build-viewer root directory (default: current directory or repo root; also AIJT_BUILD_VIEWER_ROOT)"
#USAGE arg "[gradle_args]..." var=#true help="Additional Gradle flags or -P/-D properties forwarded after --"

set -euo pipefail

AIJT_REPO_ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"
PORT=""
SERVE_ONLY=false
REFRESH=false
OFFLINE=false
SUMMARY=false
PROJECT_FILTER=""
ROOT_ARG=""
GRADLE_ARGS=()

while [[ $# -gt 0 ]]; do
  case "$1" in
    -p|--port)
      PORT="$2"
      shift 2
      ;;
    --serve-only)
      SERVE_ONLY=true
      shift
      ;;
    -r|--refresh)
      REFRESH=true
      shift
      ;;
    --offline)
      OFFLINE=true
      shift
      ;;
    --summary)
      SUMMARY=true
      shift
      ;;
    --project)
      PROJECT_FILTER="$2"
      shift 2
      ;;
    --root)
      ROOT_ARG="$2"
      shift 2
      ;;
    --)
      shift
      GRADLE_ARGS+=("$@")
      break
      ;;
    *)
      GRADLE_ARGS+=("$1")
      shift
      ;;
  esac
done

if [[ -n "$PORT" ]]; then
  GRADLE_ARGS+=("-PbuildReportPort=${PORT}")
fi
if [[ "$REFRESH" == true ]]; then
  GRADLE_ARGS+=("--rerun-tasks")
fi

AIJT_BUILD_VIEWER_ROOT_RESOLVED=""
if [[ -n "$ROOT_ARG" ]]; then
  AIJT_BUILD_VIEWER_ROOT_RESOLVED="$(cd "$ROOT_ARG" 2>/dev/null && pwd || echo "$AIJT_REPO_ROOT/$ROOT_ARG")"
elif [[ -n "${AIJT_BUILD_VIEWER_ROOT:-}" ]]; then
  AIJT_BUILD_VIEWER_ROOT_RESOLVED="$(cd "$AIJT_BUILD_VIEWER_ROOT" 2>/dev/null && pwd || echo "$AIJT_REPO_ROOT/$AIJT_BUILD_VIEWER_ROOT")"
elif [[ "$PWD" == "$AIJT_REPO_ROOT"/* ]]; then
  AIJT_BUILD_VIEWER_ROOT_RESOLVED="$PWD"
else
  AIJT_BUILD_VIEWER_ROOT_RESOLVED="$AIJT_REPO_ROOT"
fi

AIJT_BUILD_VIEWER_ROOT_REL="${AIJT_BUILD_VIEWER_ROOT_RESOLVED#"$AIJT_REPO_ROOT"}"
AIJT_BUILD_VIEWER_ROOT_REL="${AIJT_BUILD_VIEWER_ROOT_REL#/}"

cd "$AIJT_REPO_ROOT"

if [[ "$SERVE_ONLY" == true ]]; then
  exec ./gradlew :serveBuildReport --console=plain "${GRADLE_ARGS[@]}"
fi

AIJT_BUILD_REPORT_JSON="build/reports/build-info/workspace-report.json"
AIJT_BUILD_VIEWER_BIN="frontend/apps/internal/terminal/gradle-build-viewer/build/install/gradle-build-viewer/bin/gradle-build-viewer"

if [[ "$OFFLINE" == false ]]; then
  if [[ -n "$AIJT_BUILD_VIEWER_ROOT_REL" ]]; then
    GRADLE_ARGS+=("-PbuildReportRoot=${AIJT_BUILD_VIEWER_ROOT_REL}")
  fi
  ./gradlew :collectBuildReports :frontend:apps:internal:terminal:gradle-build-viewer:installDist --quiet "${GRADLE_ARGS[@]}"
elif [[ ! -x "$AIJT_BUILD_VIEWER_BIN" ]]; then
  ./gradlew -p frontend :apps:internal:terminal:gradle-build-viewer:installDist --quiet
fi

VIEWER_ARGS=("--file" "$AIJT_BUILD_REPORT_JSON")
if [[ -n "$AIJT_BUILD_VIEWER_ROOT_REL" ]]; then
  VIEWER_ARGS+=("--root" "$AIJT_BUILD_VIEWER_ROOT_REL")
fi
if [[ "$SUMMARY" == true ]]; then
  VIEWER_ARGS+=("--summary")
fi
if [[ -n "$PROJECT_FILTER" ]]; then
  VIEWER_ARGS+=("--project" "$PROJECT_FILTER")
fi

exec "$AIJT_BUILD_VIEWER_BIN" "${VIEWER_ARGS[@]}"
