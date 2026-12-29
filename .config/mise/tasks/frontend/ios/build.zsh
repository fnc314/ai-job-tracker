#!/usr/bin/env zsh
#MISE description="Build iOS app for Simulator (xcodebuild iosApp)"
#USAGE flag "--configuration <config>" help="Xcode build configuration (Debug or Release)" default="Debug"
#USAGE flag "--destination <dest>" help="xcodebuild destination" default="generic/platform=iOS Simulator"

set -eu

configuration="${usage_configuration:-Debug}"
destination="${usage_destination:-generic/platform=iOS Simulator}"

xcodebuild \
  -project frontend/apps/ios/iosApp.xcodeproj \
  -scheme ios.iosApp \
  -configuration "${configuration}" \
  -destination "${destination}" \
  -derivedDataPath frontend/apps/ios/build \
  build
