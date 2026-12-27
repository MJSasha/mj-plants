#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
directory="${MJPLANTS_SIGNING_DIR:-$HOME/.android/mjplants}"
export ANDROID_KEYSTORE_PATH="$directory/release.p12"
export ANDROID_KEY_ALIAS=mjplants
ANDROID_KEYSTORE_PASSWORD="$(cat "$directory/store.pass")"
export ANDROID_KEYSTORE_PASSWORD
export ANDROID_KEY_PASSWORD="$ANDROID_KEYSTORE_PASSWORD"
./gradlew --no-daemon :app:assembleRelease
unset ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_PASSWORD
python3 scripts/package-release.py
