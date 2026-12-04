# Coding Rules

> Read every session, after `VISION.md`. Applies to all three repos. Present tense, no
> history. When a rule and existing code disagree, the rule wins for new code.

---

## 1. Principles

- **YAGNI.** Build what the current task needs, nothing "for later". No speculative
  options, layers, interfaces with one implementation, or config nobody sets.
- **Reuse before create.** Before writing a component, helper or type, search for one that
  exists. If one almost fits, extend it; never fork it. Address logic, passage-text logic,
  theme and motion values each have exactly one home.
- **Small and readable.** The simplest code that is correct. A function does one thing;
  a file holds one main thing and is named after it.
- **Stay in scope.** Work found outside the current task is reported to Fedir, not fixed
  and not added to the plan silently. He decides where it goes.
- **Ask instead of guessing.** If the task, Fedir's intent or the right behaviour is unclear,
  stop and ask (see `CLAUDE.md`). Building the wrong thing costs more than any question.
- **Check, don't assert.** A file, a command's output, a measurement outranks any sentence,
  including one in these docs. Measure before fixing a performance problem.

## 2. No numbers, no history

- No task numbers, step IDs or `§` section numbers anywhere: not in code, comments, test
  names, commit messages or docs. Tasks are deleted when done, so a reference rots.
- A comment never cites a document.
- **Comments describe the code as it is now, never the past.** No "used to", "previously",
  "was changed", "replaced", "fixed", "old", "new", dates, or stories of bugs. A reader sees
  only the current code; a note about a past they cannot see is noise that outlives its
  meaning. Where a shape exists to prevent a mistake, state the constraint ("the panel stays
  outside the row's press area"), not the mistake. History lives only in the diary and git.
- Commented-out code is deleted, not parked.

## 3. Comments

Say what the code does and why it is shaped that way, in the present tense, only where the
code cannot say it itself. English only.

## 4. Kotlin / Android (`native/`)

- **No third-party libraries at runtime.** Kotlin stdlib and the Android SDK only — no
  AndroidX, no Compose, no Material, no coroutines library. What we need, we write: storage
  layer, HTTP, JSON, navigator, UI kit, animation engine. Keep each one small and only as big
  as the app needs (YAGNI applies to our own frameworks too). JUnit is allowed in tests.
  Adding anything else needs Fedir's yes, recorded in VISION.md.
- UI from platform `View` classes, built in Kotlin code. No XML layouts, no Java.
- No `!!`, no unchecked casts, no `@Suppress` to silence a real problem — fix the type.
  Nullable only where absence is meaningful.
- Immutable data: `data class` with `val`, read-only collections. A screen's UI state is one
  immutable class; the screen renders it and sends events up.
- Storage on `android.database.sqlite` through our own thin layer. Every record has a stable
  random `id` and an `updatedAt`; history rows are only appended. A schema change ships a
  migration and a migration test in the same task.
- Never block the main thread: disk and network run on our executor, results are posted back.
- Every user-facing string lives in `values/strings.xml` **and** `values-uk/strings.xml`,
  added in the same task. No hardcoded UI text.
- **Motion:** every animation goes through our animation engine and its one set of motion
  values. Gesture-driven, interruptible, spring-settled; parts move individually with a
  reason. No animation makes the user wait.

## 4a. Speed

- Budgets: cold start to a usable home screen under 500 ms on the emulator's mid profile;
  every frame under 16 ms (no dropped frames in transitions and scrolling); no disk or
  network on the main thread.
- A task that adds a screen or an animation measures it (frame timings, start time) and
  writes the numbers in its report. A regression against the budget is a failed check.
- Benchmarks run on a release-like build, never debug: `scripts/emulator.ps1 bench` builds
  the `benchmark` build type (release, signed with the debug key) and prints the cold start
  against its budget. Frames are judged by janky (dropped) frames during gestures, against
  the Settings app measured the same way in turns: even it drops frames on the emulator, so
  the app may not drop a clearly larger share than it does.
- Visual check: after a UI task, run it on the emulator, drive it with input events and
  look at screenshots before calling it done.
- **Screenshots and windows stay inside the emulator.** The emulator runs headless
  (`-no-window`); input goes through `adb shell input`, screenshots through
  `adb exec-out screencap`, which captures only the emulated phone. Never take desktop
  screenshots, never use desktop control (computer use), never open windows on Fedir's
  desktops.
- Error counts are stored, never rendered.
- Files: `PascalCase.kt`, named after their main declaration. Packages by feature
  (`training`, `passages`, `stats`, …), plus `data`, `api`, `ui` for shared parts.
- Behaviour that is ported from `src/` is ported faithfully first and improved in a task of
  its own, so a difference is always a decision, never an accident.

## 5. API (`bbh-api`)

- Flow: route → `validateResource(zodSchema)` → thin controller → service → db. No `any`.
- Data access only through the service layer.
- Per-environment values come from the env file and are read inside the handler. The env
  files are bind-mounted: append in place, never replace the file.
- No test opens a socket; outside services are mocked.
- Provider tokens are verified (RS256 only, signature, issuer, audience, expiry) before any
  claim is read; every bad token is the same 401; log the reason, never the token.
- Every way in issues its session through `issueUserSession`.
- Served text is normalized once, at the API; characters outside the whitelist are reported
  with their book/chapter/verse.

## 6. Tests

- Touching logic means leaving tests next to it. Highest value: the migrations, the state
  and history logic, the test generators (one per level), stats.
- A test must be able to fail. If a rewrite of the code cannot break it, it tests nothing.
- Test names describe behaviour, never a task.
- Manual on-device testing is Fedir's, at milestones; the diary says what needs checking.

## 7. The machine

- Windows. PowerShell is the main shell; Git Bash is available.
- **No Python** is installed. Use Node or the shell for scripts.
- JDK 21 (Microsoft OpenJDK, portable): `%LOCALAPPDATA%\Java\jdk-21` (set `JAVA_HOME` to it).
  The JDK folder on the system PATH does not exist; never rely on it.
- `sdkmanager` / `avdmanager` are `.bat` files: from PowerShell a `;` in a package id splits
  the argument, so write ids with `/` (`platforms/android-36`) or call through `cmd /c`.
- Emulator: `emulator -avd bbh -no-window -no-audio -no-boot-anim -gpu host` (the NVIDIA
  GPU, headless; WHPX acceleration works; boot under 40 s). Stop with `adb emu kill`.
  `scripts/emulator.ps1` wraps all of it: start, install, launch, tap/swipe/type/key,
  screenshots into `native/build/screenshots/` (its header lists the commands).
- Android SDK: `%LOCALAPPDATA%\Android\Sdk` (set `ANDROID_HOME` to it) — platform
  android-36, build-tools 36.1.0, platform-tools, emulator, system image
  `android-36;google_apis;x86_64`, AVD `bbh` (Pixel-like, headless).
- Release signing: Gradle reads `BBH_UPLOAD_KEYSTORE` (path to the `.jks`, outside every
  repo), `BBH_UPLOAD_STORE_PASSWORD`, `BBH_UPLOAD_KEY_ALIAS`, `BBH_UPLOAD_KEY_PASSWORD`. None
  set: release builds come out unsigned. Some set: the build stops. Fedir sets them; the AI
  never does.
- Never edit docs with PowerShell text cmdlets (`Set-Content`, `-replace` back into a file):
  they break UTF-8. Use the file tools.
- Diff any scripted bulk edit against a copy before believing it.

## 8. Git

- **Never run `git commit` or `git push`.** A hook blocks them. The only way to commit is
  `scripts/commit-task.ps1`, which uses the top task line as the message.

## 9. Security (shared rules — Fedir and the AI both follow these)

Written in plain words on purpose: if a rule here is unclear, it is the AI's job to explain
it before relying on it.

- **Secrets never enter git.** Passwords, API keys, the ESV key, signing keystores (`*.jks`,
  `*.keystore`), Apple/Google key files (`*.p8`, service-account JSON), `.env` files. They
  live in local environment variables, the VPS env files and GitHub secrets. The commit
  script refuses files that look like secrets.
- **The AI never types a password or key into anything,** and never prints one in chat or a
  log. When something needs a secret, it asks Fedir to put it in place.
- **The AI never pushes, publishes, deploys or changes a server.** It prepares; Fedir does
  those. Anything that touches the VPS, the Play Console or a Google Cloud setting is
  proposed and done by Fedir.
- **Collect as little user data as possible.** The app works without an account. Anything
  that sends user data to the server is a decision for Fedir, written in VISION.md first.
- **Tokens on the phone are stored encrypted** (Android Keystore), never in plain settings.
- **Every server input is validated**, every bad token is the same 401, and logs never hold
  tokens, passwords or passage text of a user.
- **No runtime dependencies** (see Kotlin / Android): less code from strangers in the app,
  nothing to update for security reasons but our own. Build tools come only from official
  sources (Google, JetBrains, Gradle).
- **Anything security-sensitive is pointed out, not buried:** the AI states the risk in plain
  words in its reply and the diary, before it ships.

## 10. Known AI failure patterns

Each of these has cost a redo before. Watch for them.

1. Asserting instead of checking.
2. Fixing the suspected cause instead of the measured one.
3. A green test suite with a blind spot (files no checker reads).
4. A test that cannot fail.
5. Bulk edits that reach further than intended.
6. Answering an ambiguity instead of asking about it.
7. Long work dying mid-edit at a usage limit: land and verify the riskiest part first.
8. Scope creep dressed up as tidying.
