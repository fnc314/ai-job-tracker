#!/usr/bin/env zsh
#MISE description="Evaluate a job posting against the candidate profile (single-job fit score)"
#MISE alias="rank"
#USAGE arg "<url_or_jd>" help="Job URL, local file path, or job description text (required)"
#USAGE flag "--json" help="Output as JSON instead of markdown"
#USAGE flag "--weights <json>" help="Custom ScoringWeights JSON"
#USAGE flag "--ignore-location" help="Override location weighting to 0% (ignore location misses)"
#USAGE flag "--offline" help="Skip Firestore auto-load and use JAR snapshot or built-in defaults"

set -euo pipefail

"${MISE_PROJECT_ROOT}/gradlew" -q :frontend:apps:cli:run --args="tracker rank $*"
