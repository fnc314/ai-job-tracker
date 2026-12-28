#!/usr/bin/env zsh
#MISE description="Install and launch Android debug APK on connected device (:apps:android:installDebug)"
#USAGE flag "--force-refresh" help="Force refresh dependencies" default="false"

set -eu

forceRefresh="${usage_force_refresh:-false}"

if [[ "${forceRefresh}" = "true" ]]; then
	./gradlew :frontend:apps:android:installDebug --no-build-cache --no-configuration-cache --refresh-dependencies
else
	./gradlew :frontend:apps:android:installDebug
fi

component="dev.fnc314.aijobtracker.frontend.apps.android/dev.fnc314.aijobtracker.frontend.apps.android.MainActivity"
if [[ -n "${ANDROID_SERIAL:-}" ]]; then
	adb -s "${ANDROID_SERIAL}" shell am start -n "${component}"
else
	for serial in "${(f)"$(adb devices | awk 'NR>1 && $2=="device" {print $1}')"}"; do
		adb -s "${serial}" shell am start -n "${component}"
	done
fi
