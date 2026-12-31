#!/usr/bin/env zsh
#MISE description="Build, install, and launch iOS Debug app on iOS Simulator"
#USAGE flag "--device <device>" help="Target Simulator UDID or device name (defaults to booted or first available iPhone)"

set -eu

targetDevice="${usage_device:-}"

if [[ -z "${targetDevice}" ]]; then
  targetDevice="$(xcrun simctl list devices booted | sed -n 's/.*(\([0-9A-F-]\{36\}\)) (Booted).*/\1/p' | head -n 1)"
fi

if [[ -z "${targetDevice}" ]]; then
  targetDevice="$(xcrun simctl list devices available iPhone | sed -n 's/.*(\([0-9A-F-]\{36\}\)).*/\1/p' | head -n 1)"
fi

if [[ -z "${targetDevice}" ]]; then
  echo "No available iOS Simulator found. Run 'mise run frontend:ios:simulators --create' first." >&2
  exit 1
fi

xcrun simctl boot "${targetDevice}" 2>/dev/null || true
open -a "$(xcode-select -p)/Applications/Simulator.app" 2>/dev/null || true

xcodebuild \
  -project frontend/apps/ios/iosApp.xcodeproj \
  -scheme iosApp \
  -configuration Debug \
  -destination "platform=iOS Simulator,id=${targetDevice}" \
  -derivedDataPath frontend/apps/ios/build \
  'FRAMEWORK_SEARCH_PATHS=$(inherited) $(SRCROOT)/../core/build/bin/iosSimulatorArm64/debugFramework' \
  build

appPath="frontend/apps/ios/build/Build/Products/Debug-iphonesimulator/FNC314JobSearchTracker.app"
if [[ ! -d "${appPath}" ]]; then
  appPath="$(find frontend/apps/ios/build/Build/Products/Debug-iphonesimulator -maxdepth 1 -name '*.app' | head -n 1)"
fi

xcrun simctl bootstatus "${targetDevice}" -b
xcrun simctl install "${targetDevice}" "${appPath}"
xcrun simctl launch "${targetDevice}" "dev.fnc314.aijobtracker.frontend.apps.ios"
