#!/usr/bin/env zsh
#MISE description="Deploy Cloud Run service (supporting --local Docker build or --cloud Cloud Build)"
#USAGE flag "--local" help="Build image locally via Docker and push directly"
#USAGE flag "--cloud" help="Build image remotely using Google Cloud Build"

set -euo pipefail

REPO_ROOT="$(git rev-parse --show-toplevel)"
PROJECT="${REMOTE_GCP_PROJECT:-${TRACKER_PROJECT:-$(gcloud config get-value project 2>/dev/null || echo "job-search-fnc314-dev")}}"
REGION="${REMOTE_GCP_REGION:-us-east1}"
MODE="${REMOTE_BUILD_MODE:-local}"

if [[ "${usage_local:-false}" = "true" ]]; then
  MODE="local"
elif [[ "${usage_cloud:-false}" = "true" ]]; then
  MODE="cloud"
fi

SERVICE_NAME="${REMOTE_SERVICE_NAME:-dev-fnc314-ai-job-tracker-backend}"
IMAGE_URI="${REGION}-docker.pkg.dev/${PROJECT}/${SERVICE_NAME}/backend:latest"

print -r -- "Building and deploying ${SERVICE_NAME} to ${REGION} in project ${PROJECT} (mode: ${MODE})..."

"${MISE_PROJECT_ROOT}/gradlew" :backend:service:installDist

if [[ "$MODE" = "local" ]]; then
  docker build --no-cache -t "${IMAGE_URI}" "${MISE_PROJECT_ROOT}/backend"
  docker push "${IMAGE_URI}"
else
  gcloud builds submit --tag "${IMAGE_URI}" "${MISE_PROJECT_ROOT}/backend" --project="${PROJECT}"
fi

gcloud run deploy "${SERVICE_NAME}" \
  --image="${IMAGE_URI}" \
  --region="${REGION}" \
  --project="${PROJECT}" \
  --platform=managed \
  --allow-unauthenticated \
  --min-instances=0 \
  --max-instances=1 \
  --memory=512Mi \
  --cpu=1

print -r -- "Deployment complete."
