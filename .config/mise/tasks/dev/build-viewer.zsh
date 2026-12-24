#!/usr/bin/env zsh
#MISE description="Collect Gradle build reports across included builds and launch the interactive gradle-build-viewer TUI"
#USAGE flag "-p --port <port>" help="Loopback HTTP server port (forwarded as -PbuildReportPort=<port>)"
#USAGE flag "--serve-only" help="Start the local loopback HTTP server (:serveBuildReport) without launching the TUI"
#USAGE flag "-r --refresh" help="Force fresh report collection across all projects (--rerun-tasks)"
#USAGE flag "--offline" help="Skip Gradle collection and open the cached workspace-report.json directly"
#USAGE flag "--summary" help="Print a non-interactive workspace summary and exit"
#USAGE flag "--project <path>" help="Initial project filter query"
#USAGE arg "[gradle_args]..." var=#true help="Additional Gradle flags or -P/-D properties forwarded after --"

set -euo pipefail

PORT=""
SERVE_ONLY=false
REFRESH=false
OFFLINE=false
SUMMARY=false
PROJECT_FILTER=""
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

if [[ "$SERVE_ONLY" == true ]]; then
  exec ./gradlew :serveBuildReport --console=plain "${GRADLE_ARGS[@]}"
fi

AIJT_BUILD_REPORT_JSON="build/reports/build-info/workspace-report.json"
AIJT_BUILD_VIEWER_BIN="frontend/apps/internal/terminal/gradle-build-viewer/build/install/gradle-build-viewer/bin/gradle-build-viewer"

if [[ "$OFFLINE" == false ]]; then
  ./gradlew :collectBuildReports :frontend:apps:internal:terminal:gradle-build-viewer:installDist --quiet "${GRADLE_ARGS[@]}"
elif [[ ! -x "$AIJT_BUILD_VIEWER_BIN" ]]; then
  ./gradlew -p frontend :apps:internal:terminal:gradle-build-viewer:installDist --quiet
fi

VIEWER_ARGS=("--file" "$AIJT_BUILD_REPORT_JSON")
if [[ "$SUMMARY" == true ]]; then
  VIEWER_ARGS+=("--summary")
fi
if [[ -n "$PROJECT_FILTER" ]]; then
  VIEWER_ARGS+=("--project" "$PROJECT_FILTER")
fi

exec "$AIJT_BUILD_VIEWER_BIN" "${VIEWER_ARGS[@]}"
