#!/usr/bin/env zsh
#MISE description="Trigger on-demand routine sweep on remote Cloud Run service"
#USAGE flag "--endpoint <url>" help="Override remote service endpoint URL"

set -euo pipefail

ENDPOINT="${usage_endpoint:-${REMOTE_SERVICE_URL:-}}"

if [[ -z "$ENDPOINT" ]]; then
  PROJECT="${REMOTE_GCP_PROJECT:-${TRACKER_PROJECT:-$(gcloud config get-value project 2>/dev/null || echo "job-search-fnc314-dev")}}"
  REGION="${REMOTE_GCP_REGION:-us-east1}"
  SERVICE_NAME="${REMOTE_SERVICE_NAME:-dev-fnc314-ai-job-tracker-backend}"
  ENDPOINT=$(gcloud run services describe "${SERVICE_NAME}" --platform=managed --region="${REGION}" --project="${PROJECT}" --format="value(status.url)" 2>/dev/null || true)
fi

if [[ -z "$ENDPOINT" ]]; then
  print -u2 -r -- "Error: REMOTE_SERVICE_URL is not set in environment and no --endpoint was provided." # noka: ZC1149 -- explicitly sent to stderr
  exit 1
fi

print -r -- "Triggering routine sweep on $ENDPOINT..."
RESPONSE=$(curl --fail --show-error --request POST -- "${ENDPOINT}/tasks/sweep")
jq . <<< "$RESPONSE"
