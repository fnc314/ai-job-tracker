#!/usr/bin/env zsh
#MISE description="Audit gradle/vulnerabilities.versions.toml constraints (pass --prune to remove obsolete entries)"
set -euo pipefail

if [[ " $* " == *" --prune "* ]]; then
  ./gradlew auditVulnerabilityConstraints -Pprune --quiet
else
  ./gradlew auditVulnerabilityConstraints --quiet
fi
