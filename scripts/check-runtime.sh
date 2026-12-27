#!/usr/bin/env bash
set -euo pipefail
: "${RUNNER_TEMP:?}"
adb get-state | grep -qx device
touch "$RUNNER_TEMP/mjplants-started"
if ! ./gradlew :app:connectedDebugAndroidTest --build-cache --stacktrace; then
  adb get-state | grep -qx device || touch "$RUNNER_TEMP/mjplants-device-lost"
  exit 1
fi
