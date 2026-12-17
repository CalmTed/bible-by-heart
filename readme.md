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
| `src/` | The earlier React Native app, frozen; kept as the behaviour reference until it is removed |
| `fixtures/` | Test data both native apps check themselves against |
| `scripts/` | Build, release and maintenance scripts (Node, PowerShell, bash) |
| `docs/` | How the app should behave (`VISION.md`), coding rules, designs, the task queue |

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

Debug builds talk to the staging server. Releases are built by GitHub Actions on a push to
`staging` (Play internal track, TestFlight) and `production` (the stores).

## Contributing

This is a hobby project of one person. Issues and ideas are welcome; for anything bigger,
please open an issue before a pull request.
