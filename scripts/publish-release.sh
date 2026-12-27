#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${GITHUB_REPOSITORY:?}" "${GITHUB_SHA:?}" "${RUNNER_TEMP:?}" "${ANDROID_HOME:?}"
if [[ ! -x "$ANDROID_HOME/build-tools/35.0.0/apksigner" ]]; then
  "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'build-tools;35.0.0'
fi
python3 scripts/package-release.py --verify
if [[ ${1:-} == --dry-run ]]; then
  echo "Verified MJ Plants $GITHUB_SHA without publishing"
  exit 0
fi
[[ "$GITHUB_REPOSITORY" == MJSasha/mj-plants && "$GITHUB_REF" == refs/heads/main && "$GITHUB_EVENT_NAME" == push ]]
export GH_REPO="$GITHUB_REPOSITORY"
cd dist/release
version=$(jq -er .versionName update.json)
tag="v$version"
if [[ $(gh api "repos/$GH_REPO/commits/main" --jq .sha) != "$GITHUB_SHA" ]]; then
  echo 'Newer commit on main, skipping publication'
  exit 0
fi
refs=$(gh api "repos/$GH_REPO/git/matching-refs/tags/$tag")
if jq -e --arg ref "refs/tags/$tag" 'any(.[]; .ref == $ref)' <<< "$refs" >/dev/null; then
  echo "$tag already exists, leaving it unchanged"
  exit 0
fi
latest=$(gh release list --exclude-drafts --exclude-pre-releases --json tagName,isLatest --jq '.[] | select(.isLatest) | .tagName')
if [[ -n "$latest" ]]; then
  gh release download "$latest" --pattern update.json --output "$RUNNER_TEMP/previous.json"
  jq -e --slurpfile old "$RUNNER_TEMP/previous.json" '
    def version: .versionName | split(".") | map(tonumber);
    .versionCode > $old[0].versionCode and (version > ($old[0] | version))
  ' update.json
fi
gh release create "$tag" MJPlants.apk update.json SHA256SUMS.txt \
  --target "$GITHUB_SHA" --latest --title "MJ Plants $version" --notes-file NOTES.md
