#!/bin/bash
# Builds the iPhone app for the App Store and uploads it to App Store Connect, on the Mac's
# GitHub runner. A build uploaded from `staging` reaches the TestFlight internal testers;
# `production` is then submitted for review by scripts/appStoreSubmit.mjs.
#
#   scripts/iosRelease.sh <staging|production>
#
# The version is package.json's, as on Android; the build number is the build time in UTC as
# yyMMddHH plus the tens digit of the minute, as Play's version code, written to
# $GITHUB_OUTPUT (or printed) as `version` and `build`.
# Environment: ASC_KEY_ID, ASC_ISSUER_ID and ASC_KEY_PATH (the App Store Connect key, which lives
# only on the Mac); Xcode signs automatically with it.
set -euo pipefail

server="${1:-}"
if [ "$server" != "staging" ] && [ "$server" != "production" ]; then
  echo "usage: scripts/iosRelease.sh <staging|production>" >&2
  exit 2
fi
for name in ASC_KEY_ID ASC_ISSUER_ID ASC_KEY_PATH; do
  if [ -z "${!name:-}" ]; then
    echo "$name is not set" >&2
    exit 1
  fi
done
if [ ! -r "$ASC_KEY_PATH" ]; then
  echo "The App Store Connect key cannot be read at ASC_KEY_PATH" >&2
  exit 1
fi

repo="$(cd "$(dirname "$0")/.." && pwd)"
version="$(node -p "require('$repo/package.json').version")"
build="$(date -u +%y%m%d%H%M | cut -c1-9)"
work="${RUNNER_TEMP:-$(mktemp -d)}/ios-release"
rm -rf "$work"
mkdir -p "$work"

echo "Building $version ($build) for $server"

(cd "$repo/ios/Core" && swift test)

xcodebuild archive \
  -project "$repo/ios/App/BibleByHeart.xcodeproj" \
  -scheme BibleByHeart \
  -configuration Release \
  -destination "generic/platform=iOS" \
  -archivePath "$work/BibleByHeart.xcarchive" \
  -allowProvisioningUpdates \
  -authenticationKeyPath "$ASC_KEY_PATH" \
  -authenticationKeyID "$ASC_KEY_ID" \
  -authenticationKeyIssuerID "$ASC_ISSUER_ID" \
  BBH_SERVER="$server" \
  MARKETING_VERSION="$version" \
  CURRENT_PROJECT_VERSION="$build"

xcodebuild -exportArchive \
  -archivePath "$work/BibleByHeart.xcarchive" \
  -exportOptionsPlist "$repo/ios/App/ExportOptions.plist" \
  -exportPath "$work/export" \
  -allowProvisioningUpdates \
  -authenticationKeyPath "$ASC_KEY_PATH" \
  -authenticationKeyID "$ASC_KEY_ID" \
  -authenticationKeyIssuerID "$ASC_ISSUER_ID"

rm -rf "$work"
if [ -n "${GITHUB_OUTPUT:-}" ]; then
  echo "version=$version" >> "$GITHUB_OUTPUT"
  echo "build=$build" >> "$GITHUB_OUTPUT"
fi
echo "Uploaded $version ($build) to App Store Connect"
