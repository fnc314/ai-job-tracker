#!/usr/bin/env zsh
#MISE description="Generate Dokka API documentation HTML for backend"
#MISE alias="backend:docs:generate"
set -eu
"${MISE_PROJECT_ROOT}/gradlew" :backend:service:dokkaGenerateHtml "$@"
