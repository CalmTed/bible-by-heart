#!/bin/bash
# Builds the iPhone app for the App Store and uploads it to App Store Connect, on GitHub's Mac.
# A build uploaded from `staging` reaches the TestFlight internal testers;
# `production` is then submitted for review by scripts/appStoreSubmit.mjs.
#
#   scripts/iosRelease.sh <staging|production>
#
# The version is package.json's, as on Android; the build number is the build time in UTC as
# yyMMddHH plus the tens digit of the minute, as Play's version code, written to
# $GITHUB_OUTPUT (or printed) as `version` and `build`.
# Environment: ASC_KEY_ID, ASC_ISSUER_ID and ASC_KEY_PATH (the App Store Connect key, in a file
# named AuthKey_<id>.p8).
#
# The archive is built unsigned: signing it for development would make a new certificate on every
# run, and Apple allows few. The app's rights are put into it by hand, and the export signs it for
# the App Store with the certificate Apple keeps, through the key.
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
  CODE_SIGNING_ALLOWED=NO \
  BBH_SERVER="$server" \
  MARKETING_VERSION="$version" \
  CURRENT_PROJECT_VERSION="$build"

app="$work/BibleByHeart.xcarchive/Products/Applications/BibleByHeart.app"
codesign --force --sign - "$app/PlugIns/ShareExtension.appex"
codesign --force --sign - --entitlements "$repo/ios/App/BibleByHeart.entitlements" "$app"

xcodebuild -exportArchive \
  -archivePath "$work/BibleByHeart.xcarchive" \
  -exportOptionsPlist "$repo/ios/App/ExportOptions.plist" \
  -exportPath "$work/export" \
  -allowProvisioningUpdates \
  -authenticationKeyPath "$ASC_KEY_PATH" \
  -authenticationKeyID "$ASC_KEY_ID" \
  -authenticationKeyIssuerID "$ASC_ISSUER_ID"

# Without these rights the app would install and run, and only Sign in with Apple and the site's
# links would fail.
ipa="$(find "$work/export" -name '*.ipa' | head -n 1)"
unzip -q "$ipa" -d "$work/signed"
rights="$(codesign -d --entitlements - --xml "$work"/signed/Payload/*.app 2>/dev/null)"
for right in com.apple.developer.applesignin com.apple.developer.associated-domains; do
  if [[ "$rights" != *"$right"* ]]; then
    echo "The signed app lost its right $right; it was not uploaded" >&2
    exit 1
  fi
done

API_PRIVATE_KEYS_DIR="$(dirname "$ASC_KEY_PATH")" \
  xcrun altool --upload-app -f "$ipa" -t ios --api-key "$ASC_KEY_ID" --api-issuer "$ASC_ISSUER_ID"

rm -rf "$work"
if [ -n "${GITHUB_OUTPUT:-}" ]; then
  echo "version=$version" >> "$GITHUB_OUTPUT"
  echo "build=$build" >> "$GITHUB_OUTPUT"
fi
echo "Uploaded $version ($build) to App Store Connect"
