#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${RUNNER_TEMP:?}"
umask 077
key_dir=$(mktemp -d "$RUNNER_TEMP/mjplants.XXXXXXXX")
export ANDROID_KEYSTORE_PATH="$key_dir/release.p12" ANDROID_KEY_ALIAS=mjplants
trap 'rm -f "$ANDROID_KEYSTORE_PATH"; rmdir "$key_dir"' EXIT
if [[ ${1:-} == --local-test ]]; then
  [[ "$GITHUB_EVENT_NAME" == workflow_dispatch && "$GITHUB_REF" != refs/heads/main ]]
  ANDROID_KEYSTORE_PASSWORD=$(openssl rand -hex 24)
  export ANDROID_KEYSTORE_PASSWORD
  keytool -genkeypair -keystore "$ANDROID_KEYSTORE_PATH" -storetype PKCS12 \
    -storepass:env ANDROID_KEYSTORE_PASSWORD -alias "$ANDROID_KEY_ALIAS" -keyalg RSA \
    -keysize 2048 -validity 2 -dname 'CN=MJ Plants dry run'
else
  [[ "$GITHUB_REF" == refs/heads/main && "$GITHUB_REPOSITORY" == MJSasha/mj-plants ]]
  : "${ANDROID_KEYSTORE_BASE64:?Missing Android keystore}"
  : "${ANDROID_KEYSTORE_PASSWORD:?Missing Android password}"
  printf '%s' "$ANDROID_KEYSTORE_BASE64" | base64 --decode > "$ANDROID_KEYSTORE_PATH"
  unset ANDROID_KEYSTORE_BASE64
fi
export ANDROID_KEY_PASSWORD="$ANDROID_KEYSTORE_PASSWORD"
./gradlew --no-daemon --build-cache --stacktrace :app:assembleRelease
unset ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_PASSWORD
python3 scripts/package-release.py
