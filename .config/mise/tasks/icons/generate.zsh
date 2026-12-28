#!/usr/bin/env zsh
#MISE description="Build design tokens and generate all platform brand icons via Gradle"
set -eu

cd "${MISE_PROJECT_ROOT}" || exit

mise run tokens:build
./gradlew :generateBrandIcons
