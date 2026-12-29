#!/usr/bin/env zsh
#MISE description="List, create, or boot minimal iOS Simulator devices"
#USAGE flag "--create" help="Create a minimal iPhone Simulator if none exists" default="false"
#USAGE flag "--boot" help="Boot the first available iPhone Simulator" default="false"

set -eu

createSim="${usage_create:-false}"
bootSim="${usage_boot:-false}"

if [[ "${createSim}" = "true" ]]; then
  runtimeId="$(xcrun simctl list runtimes iOS | sed -n 's/.* - \(com\.apple\.CoreSimulator\.SimRuntime\.iOS-[^ ]*\).*/\1/p' | tail -n 1)"
  if [[ -z "${runtimeId}" ]]; then
    echo "No iOS Simulator runtime installed. Run 'xcodebuild -downloadPlatform iOS' first." >&2
    exit 1
  fi
  deviceType="$(xcrun simctl list devicetypes iPhone | sed -n 's/.*(\(com\.apple\.CoreSimulator\.SimDeviceType\.iPhone-[^)]*\)).*/\1/p' | head -n 1)"
  udid="$(xcrun simctl create "AIJobTracker-iPhone" "${deviceType}" "${runtimeId}")"
  echo "Created iOS Simulator: ${udid}"
fi

if [[ "${bootSim}" = "true" ]]; then
  udid="$(xcrun simctl list devices available iPhone | sed -n 's/.*(\([0-9A-F-]\{36\}\)).*/\1/p' | head -n 1)"
  if [[ -n "${udid}" ]]; then
    xcrun simctl boot "${udid}" 2>/dev/null || true
    open -a "$(xcode-select -p)/Applications/Simulator.app" 2>/dev/null || true
    echo "Booted iOS Simulator: ${udid}"
  fi
fi

xcrun simctl list runtimes iOS
echo "---"
xcrun simctl list devices available iPhone
