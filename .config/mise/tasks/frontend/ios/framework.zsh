#!/usr/bin/env zsh
#MISE description="Link KMP iOS Shared framework (:apps:core:linkDebugFrameworkIosSimulatorArm64)"
#USAGE flag "--release" help="Link Release device framework (iosArm64) instead of Debug simulator framework" default="false"
#USAGE flag "--force-refresh" help="Force refresh dependencies" default="false"
#USAGE flag "--scan" help="Add --scan to the gradle command" default="false"

set -eu

release="${usage_release:-false}"
forceRefresh="${usage_force_refresh:-false}"
scan="${usage_scan:-false}"

task=":frontend:apps:core:linkDebugFrameworkIosSimulatorArm64"
if [[ "${release}" = "true" ]]; then
  task=":frontend:apps:core:linkReleaseFrameworkIosArm64"
fi

set --
if [[ "${scan}" = "true" ]]; then
  set -- "$@" "--scan"
fi

if [[ "${forceRefresh}" = "true" ]]; then
  set -- "$@" \
    "--no-build-cache" \
    "--no-configuration-cache" \
    "--refresh-dependencies"
fi

./gradlew "${task}" "$@"
