# Coding Rules

> Read every session, after `VISION.md`. All three repos. Present tense, no history. When a
> rule and existing code disagree, the rule wins for new code.

---

## 1. Principles

- **YAGNI.** Build what the task needs, nothing "for later": no speculative options, layers,
  one-implementation interfaces or config nobody sets. Our own frameworks too.
- **Reuse before create.** Search for an existing component, helper or type first; extend it,
  never fork it.
- **One rule, one function.** When something is decided about a concept (which tags show, which
  passages a mode counts), one function holds it and every place asks it. Before changing
  behaviour, grep every place the concept is listed, read, counted or offered.
- **Small and readable.** A function does one thing; a file holds one main thing, named after it.
- **Scope:** the task is the rule behind what Fedir reported, in every place it applies.
  Anything else found is reported to Fedir, not fixed and not added to the plan silently.
- **Check, don't assert.** A file, a command's output, a measurement outranks any sentence,
  these docs included.

## 2. No numbers, no history

- No task numbers, step IDs or `§` numbers in code, comments, tests, commits or docs.
- A comment never cites a document.
- Comments describe the code as it is now: no "used to", "fixed", "old", "new", dates, bug
  stories. State a constraint, not the mistake it prevents. History lives in the diary and git.
- Commented-out code is deleted.
- Comments say what and why, only where the code cannot; English only.

## 3. Kotlin / Android (`native/`)

- No runtime libraries: Kotlin stdlib and the Android SDK only (the two exceptions VISION names,
  each behind one small class). UI from platform `View`s in
  Kotlin code; no XML layouts, no Java.
- No `!!`, no unchecked casts, no `@Suppress` over a real problem. Nullable only where absence
  means something.
- Immutable data (`data class`, `val`, read-only collections). A screen renders one immutable
  state and sends events up.
- Storage through our own sqlite layer; a schema change ships a migration and its test.
- Disk and network never on the main thread.
- Every user-facing string in `values/strings.xml` **and** `values-uk/strings.xml`.
- Every animation through our engine and its one set of motion values.
- Files `PascalCase.kt` named after their main declaration; packages by feature plus `data`,
  `api`, `ui`.
- Behaviour ported from `src/` is ported faithfully first; changing it is a task of its own.

## 3a. Swift / iOS (`ios/`)

- Swift 6 and Apple's own frameworks only; `UIView`s in code; no storyboards, XIBs, SwiftUI
  or packages.
- `ios/Core` imports Foundation only (no UIKit), so it builds and tests on Windows: rules,
  models, JSON, API client, storage behind a protocol (sqlite: Apple's own on iOS and the Mac,
  Windows' own `winsqlite3` in the Windows tests) and every screen's state and events. `ios/App` only draws that state and sends
  events; anything worth a test lives in `Core`.
- Ported from `native/`, not from `src/`: the same text, colors, shapes and motion values
  (`DESIGNS.md`), one Swift file per Kotlin file with the same name and the same tests.
- No `!`, no `try!`, no force casts. Value types (`struct`, `let`) for state; a screen renders
  one immutable state and sends events up.
- Disk and network never on the main thread; one task executor, as on Android.
- Every user-facing string in `en.lproj` **and** `uk.lproj`; the language chosen in settings
  wins over the phone's.
- Every animation through our motion engine and its one set of motion values.
- Rules shared with Android are tested against `fixtures/` (written by the Kotlin exporter,
  never by hand); a Swift test of a shared rule reads its fixture. Backups go both ways: each
  side writes one of a shared sample and restores the other's.
- Format and lint by `ios/.swift-format` (4-space indent, 140 columns): `scripts/mac.ps1 format`
  formats on the Mac and brings the files back; `swift format lint` is part of `mac.ps1 test`.

## 4. Speed

- Budgets: cold start to a usable home under 500 ms on the emulator's mid profile; frames under
  16 ms; nothing on the main thread that touches disk or network.
- A task that adds a screen or animation measures it and reports the numbers.
- Benchmarks on the `benchmark` build (`scripts/emulator.ps1 bench`), never debug.

## 5. Tests and checks

- Logic changed means tests next to it. A test must be able to fail; names describe behaviour.
- A bug Fedir reported gets a test that fails without the fix.
- A UI change is run on the emulator, driven with input events, and looked at in screenshots
  before it is called done. "Checked by reading only" is not done.
- The emulator runs headless; input through `adb shell input`, screenshots through
  `adb exec-out screencap`. Never desktop screenshots, desktop control or windows on Fedir's
  desktop.
- iOS: `ios/Core` tests run on Windows (`swift test` in `ios/Core`) and on the Mac; a UIKit
  flow is run in XCUITest on the Mac's simulator (`scripts/mac.ps1 uitest`) and looked at in
  screenshots (`scripts/mac.ps1 shot`). Code not yet compiled anywhere is named in the diary.
- A screen that shows history is checked with sample data: `scripts/emulator.ps1 seed <months>`
  replaces the debug app's data on the emulator with suggested passages and their history up to
  now (`data.SampleSeed`, in the device tests only). One device test class runs with
  `scripts/emulator.ps1 devicetest <full class name>`.

## 6. API (`bbh-api`)

- route → `validateResource(zodSchema)` → thin controller → service → db. No `any`. Data access
  only through services.
- Env values read inside the handler; env files are bind-mounted: append in place.
- No test opens a socket; outside services are mocked.
- Provider tokens verified (RS256, signature, issuer, audience, expiry) before any claim is
  read; every bad token the same 401; log the reason, never the token.
- Every way in issues its session through `issueUserSession`.
- Served text is normalized once, at the API.

## 7. The machine

- Windows; PowerShell main, Git Bash available. **No Python**: use Node or the shell.
- `JAVA_HOME` must be `%LOCALAPPDATA%\Java\jdk-21` (set it in every shell; it is not on PATH).
- Android SDK `%LOCALAPPDATA%\Android\Sdk` (`ANDROID_HOME`). Emulator AVD `bbh`, headless;
  `scripts/emulator.ps1` starts, installs, drives and screenshots it (its header lists the
  commands). `sdkmanager` ids use `/` from PowerShell.
- Release signing reads `BBH_UPLOAD_*` env vars that only Fedir sets.
- Swift for Windows (with Visual Studio Build Tools) builds and tests `ios/Core`; `swift` on
  PATH, or under `%LOCALAPPDATA%\Programs\Swift`.
- The Mac mini (Intel, current macOS, Xcode) builds the iPhone app. Reached only through
  `scripts/mac.ps1` over SSH as host `bbh-mac` (its header lists the commands); it copies
  `ios/` and `fixtures/` over, never through git. Its simulator runs headless, never a window
  on its screen. Setup: `docs/MAC_SETUP.md` (Fedir). Signing keys stay on the Mac.
- Never edit docs with PowerShell text cmdlets (they break UTF-8); use the file tools. Some
  files have CRLF line ends, so a script matching `\n` may miss.
- Diff a scripted bulk edit against a copy before believing it.

## 8. Git

- Never run `git commit` or `git push` (a hook blocks them). Only `scripts/commit-task.ps1`
  commits.

## 9. Security (Fedir and the AI both follow these)

- **Secrets never enter git** (keys, passwords, keystores, `.env`, service-account JSON). The
  commit script refuses files that look like secrets.
- **The AI never types or prints a password or key**; it asks Fedir to put it in place.
- **The AI never pushes, publishes, deploys or changes a server**, the Mac's setup, App Store Connect, the Play Console or Google
  Cloud. It prepares; Fedir does.
- **Least user data.** Anything that sends user data to the server is Fedir's decision, written
  in VISION.md first.
- **Tokens on the phone are encrypted** (Android Keystore).
- **Every server input is validated**; logs never hold tokens, passwords or a user's passage
  text.
- **Anything security-sensitive is said plainly** in the reply and the diary before it ships.

## 10. Known AI failure patterns

Each has cost a redo. Watch for them.

1. Fixing the screen Fedir named instead of the rule behind it, so the same bug stays on
   other screens.
2. Asserting instead of checking; "done by reading only".
3. Fixing the suspected cause instead of the measured one.
4. A test that cannot fail, or a suite with a blind spot.
5. Bulk edits that reach further than intended.
6. Answering an ambiguity instead of asking; or asking in a long text Fedir will not read.
7. Long work dying at a usage limit: land and verify the riskiest part first.
8. Scope creep dressed up as tidying.
