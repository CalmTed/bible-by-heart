# iOS port — plan

> Fedir answered on 2026-12-15 (section "Answered by Fedir (2026-12-15)" at the end, which
> wins over anything above it). The queue lines are in `PLAN.md`; the first iOS task folds this
> file into `VISION.md`, `CODING_RULES.md`, `CLAUDE.md` and `FILEMAP.md`, then deletes it.

## In short

- A **native iPhone app in Swift** in `ios/`, the same app as `native/`: same method, rules,
  screens, data format, API. Same App Store record (`com.CalmTed.bibleByHeart`, team
  `78UUZH378R`, app `6751531075`): the Expo version is **updated**, not replaced, and its data
  is moved on first start, as on Android.
- Same philosophy: **Swift + Apple's own frameworks only**, UI from `UIView`s in code (our own
  kit, motion engine, navigator), our own sqlite, JSON and HTTP layers. No CocoaPods, no
  packages, no Fastlane.
- The **iMac is the build machine**, reached from this Windows PC over **SSH**:
  `scripts/mac.ps1` is the twin of `scripts/emulator.ps1` (build, tests, simulator, screenshots,
  install on the iPhone). The iMac also runs a **GitHub Actions runner**: a push to `staging`
  goes to TestFlight, a push to `production` goes to App Review, as Play does now.
- Same queue, same sessions, same commit script. About **25–30 sessions** to parity (the
  Kotlin app is ~34,000 lines), then every new feature gets an `[ios]` twin task.
- Sign-in on iPhone: email/password, **Sign in with Apple** (required by App Review once Google
  is offered) and Google, all through the one server endpoint.

## 1. What changes in the docs

- `VISION.md`: "Not goals: iOS" goes; section 1 says Android and iPhone; the Platform and
  Dependencies rows of the locked decisions name iOS; Delivery describes TestFlight and the App
  Store; Premium names StoreKit beside Play Billing.
- `CODING_RULES.md`: a Swift section beside the Kotlin one (below), and "The machine" gains the
  iMac.
- `CLAUDE.md`: the iOS commands, and End step 5 installs on the iPhone too.
- `FILEMAP.md`: the `ios/` map, package by package, the same names as `native/`.
- `PLAN.md`: the iOS lines of section 6 below, at the place Fedir chooses.

## 2. How the iOS app is built

- **Swift 6, UIKit in code.** No storyboards, no SwiftUI: the Android app draws its own
  `View`s with its own kit, motion and navigator; UIKit is the same model, so every Kotlin file
  has one Swift twin with the same name and the same tests. (SwiftUI would be less code but a
  different model, with its own animation and navigation that our engine would fight.)
- **Apple frameworks only:** UIKit, Foundation, `SQLite3` (built into iOS), Security (Keychain
  for the session token, as the Android Keystore), UserNotifications (reminders),
  AuthenticationServices (Sign in with Apple, and Google through the system web sheet with
  PKCE, so no Google SDK), StoreKit 2 (premium), UniformTypeIdentifiers (backup files). XCTest
  and XCUITest in tests. None of these is a dependency in VISION's sense.
- **Project file:** one hand-written Xcode project using folder references that pick up new
  files by themselves, so a session adds `.swift` files without touching the project file.
- **Minimum iOS 16** (iPhone 8 and newer), iPhone first; iPad later (the Expo build was
  iPhone-only).
- **Same data:** the same records, ids, `updatedAt`, tombstones and backup format. A backup made
  on Android restores on the iPhone and back; a test proves it both ways.
- **Share into the app:** a share extension (a second small target) passes text to the app,
  as the Android share intent does. Reset and confirm links: universal links, which need
  `/.well-known/apple-app-site-association` in bbh-api beside `assetlinks.json`.

### One rule, two platforms

The danger of two apps is two versions of a rule drifting apart (VISION's "fix one screen"
failure, now across platforms). So:

- **Shared fixtures:** `fixtures/` at the repo root holds JSON cases written by the Kotlin
  tests' exporter: address parsing, text normalization, test generation with a fixed seed,
  spaced gaps, streaks, durations, live tags, daily mix. The Kotlin and Swift test suites
  both read them. A rule changed on one side and not the other fails the other side's tests.
- Both sides use the same small seeded random (our own, a few lines) so generated tests match
  case for case.
- (Considered: Kotlin Multiplatform for the logic, one copy of each rule. Rejected for now: it
  brings a second toolchain onto the iMac and Swift calling Kotlin is awkward; the fixtures give
  most of the safety at a smaller cost. Fedir can choose it instead, see the questions.)

### Swift rules (new section of CODING_RULES)

- Swift + Apple frameworks only; `UIView`s in code; no storyboards, XIBs or SwiftUI.
- No `!`, no `try!`, no force casts. Value types (`struct`, `let`) for state; a screen renders
  one immutable state and sends events up.
- Disk and network never on the main thread; one task executor, as on Android.
- Every string in `en.lproj` **and** `uk.lproj`; the interface language chosen in settings
  wins over the phone's, as on Android.
- Lint: `swift format lint` (part of Xcode's toolchain, no install).
- One file per main type, named after it; folders by feature, the same names as `native/`.

## 3. The iMac

### One-time setup (Fedir, about an hour; a checklist file will walk through it)

1. macOS Sequoia 15.6 or newer and **Xcode 26** (App Store uploads need the current SDK; an
   iMac too old for Sequoia cannot build for the store — see the questions).
2. Xcode → Settings → Accounts: sign in with the developer Apple ID (automatic signing makes
   and renews certificates itself).
3. System Settings → General → Sharing → **Remote Login** on; the Windows PC's SSH public key
   added; an entry `bbh-mac` in `~/.ssh/config` on Windows. Sleep off while plugged in.
4. The App Store Connect key (`AuthKey_PF576JZ6Z3.p8`, now in this repo folder, ignored by
   git) moved to the iMac's `~/.appstoreconnect/private_keys/` and deleted from the PC.
5. The iPhone paired with Xcode once (cable, "Trust"), Developer Mode on; after that it is
   reached over Wi-Fi.
6. The GitHub Actions runner installed as a service in its own macOS user.

### `scripts/mac.ps1` (twin of `emulator.ps1`)

| Command | What it does on the iMac |
|---|---|
| `sync` | copies `ios/` and `fixtures/` over SSH (tar), never through git |
| `build` | `xcodebuild` debug build for the simulator |
| `test` | unit tests + `swift format lint` (what the commit script runs) |
| `uitest <class>` | one XCUITest class on the simulator: taps, typing, swipes |
| `shot <name>` | screenshot of the simulator, copied back to `ios/build/screenshots/` |
| `seed <months>` | sample data, as `emulator.ps1 seed` |
| `device` | installs the debug build on Fedir's iPhone (`xcrun devicectl`) |
| `bench` | cold start and frame times on the release build, on the oldest simulator |

The simulator runs headless (`xcrun simctl`), never a window on the iMac's screen. "A UI flow
is run on the emulator" becomes, for iOS, "run in XCUITest on the simulator and looked at in
screenshots".

### Commit script

When `ios/` or `fixtures/` changed, `commit-task.ps1` runs `mac.ps1 test`. The iMac
unreachable means the commit is refused (never skipped), but only for tasks that touch iOS:
Android tasks never need the iMac.

## 4. CI and publishing

The same flow as Play today, on the iMac's runner:

- **Push to `staging`:** build, unit tests, archive, upload to **TestFlight**; Fedir's iPhone
  gets it as an internal tester. Build numbers keep the current `yymmddhh` line.
- **Push to `production`:** the same, then `scripts/appStoreSubmit.mjs` (our own Node script,
  like `playUpload.mjs`: App Store Connect API, a JWT signed with Node's own crypto) attaches
  the build to the version, sets "What's new" in English and Ukrainian, and submits it for
  review. Recommended: Fedir presses "Release" after approval (Apple's "manual release"),
  everything before it automatic.
- Uploads use `xcodebuild -exportArchive` with the API key: Apple's own tool, no Fastlane.
- **Security:** the key and the signing certificates live only on the iMac. If the GitHub repo
  is public, the runner takes only `push` to `staging` and `production`, never pull requests
  (a fork's pull request could run code on the iMac), and runs as its own macOS user.
- Fallback if the iMac is off: GitHub's hosted macOS runners (cost minutes; free for a public
  repo).
- The AI never uploads, submits or releases; it prepares, the push does it (unchanged rule).

## 5. Accounts on iPhone (and the server)

- **One endpoint**, `POST /api/user/oauth`, with `provider: "google" | "apple"` ([shared] type
  and Kotlin and Swift mirrors). The server verifies Apple's identity token as it will
  Google's: RS256 against Apple's published keys, issuer `https://appleid.apple.com`, audience
  our bundle id, expiry, nonce; then `issueUserSession`. Failure tests for every bad token.
- Apple may give a private relay email (`…@privaterelay.appleid.com`): it is a normal email to
  us; mail to it needs our sending domain registered with Apple (Fedir, a few minutes).
- **Deleting the account** (exists: `DELETE /api/user/remove`) must also revoke the Apple
  token (App Review rule); the server keeps the Apple refresh token encrypted for that only.
- Google on iPhone: the system web sheet (`ASWebAuthenticationSession`) with PKCE gives the
  same ID token the server already verifies; an iOS OAuth client id in Google Cloud (Fedir).
- Same account on both phones: signing in with the same provider or email gives the same
  user, so sync and premium follow the person, not the phone.

## 6. The queue lines (drafted; inserted after Fedir's answers)

- iMac setup for Fedir (checklist file) — waits for Fedir
- iOS foundation: Xcode project, `mac.ps1`, commit-script check, theme, JSON, sqlite layer,
  task executor, navigator, motion engine, the first kit widgets; the fixtures exporter in
  the Kotlin tests; a home placeholder on the simulator and on the iPhone
- iOS data: records, storage parts, schema and migrations, backup export and restore
  (cross-platform backup test both ways)
- iOS address, text, translations and API client, against the shared fixtures
- iOS old data: moving the Expo app's data (its storage files and Keychain session) on first
  start, checked record by record, as `oldapp` on Android
- iOS onboarding and suggestions
- iOS passages: list, filter, editor, tags, join
- iOS training, in three tasks: plan and levels 1–2; levels 3–5 and address tests; finish,
  results, history, spaced gaps
- iOS home
- iOS stats, in two tasks: screen, records, milestones; calendar and day screen
- iOS settings, reminders, reports, share extension, universal links ([api] the
  apple-app-site-association file)
- iOS email accounts; Sign in with Apple ([api][shared] the provider in the oauth endpoint);
  Google on iOS
- iOS hardening: small and large iPhones, Dynamic Type at the largest size, VoiceOver labels,
  dark mode, benchmark on the oldest supported iPhone simulator
- App Store listing: en + uk texts and screenshots, privacy labels, privacy policy updated for
  Fedir to upload
- MILESTONE iOS 1.0.0: parity

**After parity, every feature lands on both:** a feature task stays one line for Android, and its
`[ios]` twin goes right under it. Already planned features this covers: sync (the design is
written once, for both), premium (StoreKit 2 on iPhone; the server verifies Apple's signed
transaction as it verifies Play's token; one entitlement on the user record, so a purchase on
one phone unlocks the other when signed in), Easter pictures, training-day views, automatic
level-up, level 32. Later ideas to propose when the time comes, not to build: a home-screen
widget with the streak, Apple Watch reminders.

## 7. Risks

- **Old iMac:** Xcode 26 needs macOS 15.6; an iMac that cannot run Sequoia cannot publish.
  Then the hosted macOS runners build for the store, the iMac only for daily work.
- **Size:** the UI kit and motion engine (~5,500 lines) must feel as good on iOS; the
  foundation task lands and checks them first.
- **Two apps, one person:** every feature costs about 1.6 times. The fixtures keep the rules
  equal; the look stays equal through `DESIGNS.md`, which both read.
- **App Review:** Sign in with Apple required once Google sign-in is offered; account deletion
  in the app (exists); the privacy labels must match what the app sends.
- **Fees:** Apple's Small Business Program (15%) needs enrolment in App Store Connect (Fedir).

## Answered by Fedir (2026-12-13)

- **Start:** after the release is published and one more staging update after it.
- **The cloud account** is Google sign-in (OAuth), if it works on iOS. It does; App Review then
  asks for Sign in with Apple beside it, as section 5 says.

## Answered by Fedir (2026-12-15)

- **Start now**, not after publication: the iOS tasks sit just above `STOP WAIT FOR
  PUBLICATION`, after the task on top. Goal: put the app as it is now on Android into the
  App Store soon, to give his friends with iPhones something good enough; then grow it.
- **The Mac** is a Mac mini (Intel, 2018 or later, 16 GB), on current macOS, on the home
  network. It built the Expo app this summer. It **builds and publishes** itself: a GitHub
  Actions self-hosted runner on it (it connects out to GitHub, so no public IP is needed).
  The hosted macOS runners are only a fallback.
- **Choices left to us** ("do what's best, what's native, no compromises for multiplatform;
  optimise speed, robustness, usability, maintenance"): UIKit in code as in section 2, no
  Kotlin Multiplatform, shared JSON fixtures. Release: push to `production` uploads and
  submits for review, Fedir presses "Release".
- **Swift for Windows may be installed** on the PC. Until the Mac is set up, sessions build
  and test the Foundation-only part (`ios/Core`, a Swift package: rules, models, JSON, API,
  storage behind a protocol) on Windows; the UIKit part is written but first compiled on the
  Mac. So keep logic and screen state in `Core`, and the UIKit layer thin. The commit script
  runs the Windows Swift tests for `ios/` changes and `mac.ps1 test` only when the Mac answers.
- **Sign in with Apple and Google on iPhone** (Fedir, same evening, after hearing Google needs
  Apple beside it): one task after the account screens. Google needs no package: the system
  web sheet with PKCE, as section 5 says. Until that task, email code only.
- **No iPhone of his:** tests on the Mac's simulator; then a friend through TestFlight
  (internal tester, staging builds).
- **iPhone only, iOS 16+;** layouts stretch sensibly on wider screens where it costs little.
- Same App Store record; the Expo app's data moves on first start. Certificates: Xcode's
  automatic signing with the App Store Connect key makes them, the Expo ones are not needed.
  `docs/MAC_SETUP.md` is the checklist for Fedir.
