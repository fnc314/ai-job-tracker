#!/usr/bin/env zsh
#MISE description="Tear down Cloud Run service and Cloud Scheduler job (guarantee $0 cost)"

set -euo pipefail

PROJECT="${REMOTE_GCP_PROJECT:-${TRACKER_PROJECT:-}}"
REGION="${REMOTE_GCP_REGION:-us-east1}"
SERVICE_NAME="job-tracker-backend"
JOB_NAME="job-tracker-routine-sweep"

if [[ -z "$PROJECT" ]]; then
  print -u2 -r -- "Error: Set REMOTE_GCP_PROJECT or TRACKER_PROJECT before deleting remote resources." # noka: ZC1149 -- explicitly sent to stderr
  exit 1
fi

print -r -- "Tearing down remote deployment in $REGION ($PROJECT)..."

if gcloud scheduler jobs describe "$JOB_NAME" --location="$REGION" --project="$PROJECT" >/dev/null 2>&1; then
  gcloud scheduler jobs delete "$JOB_NAME" --location="$REGION" --project="$PROJECT"
else
  print -r -- "Cloud Scheduler job $JOB_NAME not found; skipping."
fi

if gcloud run services describe "$SERVICE_NAME" --platform=managed --region="$REGION" --project="$PROJECT" >/dev/null 2>&1; then
  gcloud run services delete "$SERVICE_NAME" --platform=managed --region="$REGION" --project="$PROJECT"
else
  print -r -- "Cloud Run service $SERVICE_NAME not found; skipping."
fi

print -r -- "Remote teardown complete."
