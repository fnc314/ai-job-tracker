#!/usr/bin/env zsh
#MISE description="Ingest and correlate emails from generated/gmail-inbox.json into Firestore emails collection"
#USAGE flag "--dry-run" help="Dry run without writing to Firestore"
#USAGE flag "--local" help="Execute directly via local backend runner rather than Cloud Run"

set -euo pipefail

BACKEND_BIN="${MISE_PROJECT_ROOT}/backend/service/build/install/service/bin/service"
if [[ ! -f "${BACKEND_BIN}" ]] && [[ -f "${MISE_PROJECT_ROOT}/backend/build/install/backend/bin/backend" ]]; then
  BACKEND_BIN="${MISE_PROJECT_ROOT}/backend/build/install/backend/bin/backend"
fi

if [[ "${1:-}" = "--local" ]] || [[ -n "${TRACKER_LOCAL_BACKEND:-}" ]]; then
  shift || true
  if [[ ! -f "${BACKEND_BIN}" ]]; then
    "${MISE_PROJECT_ROOT}/gradlew" :backend:installDist
  fi
  "${BACKEND_BIN}" --emails-backfill "$@"
  exit 0
fi

SERVICE_URL=$(gcloud run services describe jobtracker-backend --platform managed --region us-central1 --format 'value(status.url)' 2>/dev/null || print -r -- "")

if [[ -n "${SERVICE_URL}" ]]; then
  TOKEN=$(gcloud auth print-identity-token 2>/dev/null || print -r -- "")
  AUTH_HEADER=""
  if [[ -n "${TOKEN}" ]]; then
    AUTH_HEADER="Authorization: Bearer ${TOKEN}"
  fi

  DRY_RUN_PARAM=""
  if [[ "${1:-}" = "--dry-run" ]]; then
    DRY_RUN_PARAM="?dryRun=true"
  fi

  print -r -- "Invoking remote Cloud Run email backfill at $SERVICE_URL..."
  CURL_ARGS=(--fail --show-error --request POST -H "Content-Type: application/json")
  if [[ -n "$AUTH_HEADER" ]]; then
    CURL_ARGS+=(-H "$AUTH_HEADER")
  fi
  curl "${CURL_ARGS[@]}" -- "${SERVICE_URL}/emails/tasks/backfill${DRY_RUN_PARAM}"
  print -r -- ""
else
  print -r -- "Cloud Run service not detected. Falling back to local backend runner..."
  if [[ ! -f "${BACKEND_BIN}" ]]; then
    "${MISE_PROJECT_ROOT}/gradlew" :backend:installDist
  fi
  "${BACKEND_BIN}" --emails-backfill "$@"
fi
