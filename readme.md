# Bible by Heart

An app for memorizing Bible passages: the text and its address, learned step by step in five
levels, from recognizing a passage to typing it whole. Offline first, no account needed, in
English and Ukrainian.

- Android: [Google Play](https://play.google.com/store/apps/details?id=com.CalmTed.bibleByHeart)
- iPhone: [App Store](https://apps.apple.com/app/id6751531075)

## What is here

| Folder | What |
|---|---|
| `native/` | The Android app, Kotlin, no UI framework beyond Android's own views |
| `ios/` | The iPhone app, Swift: `ios/Core` (logic, a Swift package) and `ios/App` (UIKit) |
| `src/` | The earlier React Native app, frozen; kept as the behaviour reference until it is removed (with `__tests__/`, `assets/`, `test-utils/` and the config files at the root) |
| `fixtures/` | Test data both native apps check themselves against |
| `scripts/` | Build, release and maintenance scripts (Node, PowerShell, bash) |
| `docs/store/` | Store "What's new" texts and screenshots the release workflows upload |
| `.github/workflows/` | The release workflows (see Releases) |

The server is [bbh-api](https://github.com/CalmTed/bbh-api); the request and response types
both sides share are in [bbh-shared](https://github.com/CalmTed/bbh-shared).

## Building

**Android** (JDK 21, Android SDK):

```sh
cd native
./gradlew assembleDebug
./gradlew lintDebug testDebugUnitTest
```

**iPhone** (macOS with Xcode 26):

```sh
cd ios/Core && swift test
xcodebuild -project ios/App/BibleByHeart.xcodeproj -scheme BibleByHeart -destination "generic/platform=iOS Simulator" build
```

Debug builds talk to the staging server.

## Releases

GitHub Actions build a release on a push, never on a pull request:

| Push to | Android | iPhone |
|---|---|---|
| `staging` | Play internal track | TestFlight, internal testers |
| `production` | Play production track | App Store: uploaded and submitted for review, released by hand once Apple approves |

Both build on GitHub's runners. Android builds are signed with the upload key from the repository
secrets `BBH_UPLOAD_KEYSTORE_BASE64`, `BBH_UPLOAD_STORE_PASSWORD`, `BBH_UPLOAD_KEY_ALIAS` and
`BBH_UPLOAD_KEY_PASSWORD`; `PLAY_SERVICE_ACCOUNT_JSON` uploads them. iPhone builds are signed
and uploaded with the App Store Connect key in the secrets `APP_STORE_CONNECT_KEY` and
`APP_STORE_CONNECT_ISSUER_ID`. Before a push to `production`, write the release's "What's
new" in `docs/store/whats-new/en-US.txt` and `uk.txt`.

## Contributing

This is a hobby project of one person. Issues and ideas are welcome; for anything bigger,
please open an issue before a pull request.
