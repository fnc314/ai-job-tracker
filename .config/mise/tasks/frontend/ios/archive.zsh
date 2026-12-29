#!/usr/bin/env zsh
#MISE description="Archive iOS Release build (.xcarchive)"
#USAGE flag "--configuration <config>" help="Xcode build configuration" default="Release"

set -eu

configuration="${usage_configuration:-Release}"

xcodebuild \
  -project frontend/apps/ios/iosApp.xcodeproj \
  -scheme ios.iosApp \
  -configuration "${configuration}" \
  -destination "generic/platform=iOS" \
  -archivePath frontend/apps/ios/build/iosApp.xcarchive \
  archive
