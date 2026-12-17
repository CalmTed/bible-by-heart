# File Map — bible-by-heart + bbh-api + bbh-shared

> **Reference only — not read at session start.** Where each concept lives: the native app's
> packages first, then the frozen React Native app (the behaviour reference while porting),
> bbh-api and bbh-shared. The React Native part goes with the React Native app.

---

## Native app: `native/app/src/main/kotlin/com/calmted/biblebyheart/`

One package per feature, plus `data`, `api`, `ui`. Tests mirror it: `src/test` (JVM) and
`src/androidTest` (device, run by `scripts/emulator.ps1 devicetest`).

| Package | What lives there |
|---|---|
| (root) | `MainActivity` (lifecycle, look, back gesture, incoming share and reset links, permission and file pickers), `AppScreens` (builds each screen from its saved state), `StartRoute` (first screen at start: welcome, old-data notes, home) |
| `data` | `AppData` (every disk or network call a screen asks for, on a worker, and the process's API client and text requests), sqlite layer (`Database`, `Schema`, `AppSchema` with every migration), `Storage` and its `Parts` (one store per part: passages, tags, train modes, settings, history, device, log, reports), records (`Passage`, `Tag`, `TrainMode`, `HistoryEntry`, `Settings`), `LiveTags`, `TaskExecutor` |
| `training` | the session plan (`TrainingPlan`), one generator per test level (`Level10Generator` … `Level50Generator`), the training screen and its parts, results and level changes, the finish screen and `FinishSummary` |
| `stats` | stats screen, calendar and day screen, and the pure rules behind them: streak, heatmap, records, milestones, durations (`Duration`), totals |
| `home` | home screen: picture of the season, week bars, summary line, celebration, toolbar, train-mode sheet |
| `passages` | passage list, filter, orders, passage editor, tag choice, joining two passages (`PassageJoin`, `JoinSheet`) |
| `address` | `Address`, book names and aliases, numbering tables, the address picker |
| `onboarding` | welcome, the suggestions picker, remembered parts |
| `suggestions` | the dataset bbh-api serves, or the bundled one (`assets/suggestions.json`) with no answer (`SuggestionList`), its order and topics; their text and remembered part fetched from bbh-api (`SuggestionTexts`) |
| `translations` | shipped translations, text requests and cache, the ESV allowance, named translations |
| `text` | passage text rules: typeable characters, words and sentences |
| `settings` | the settings page and its sub-screens: train modes, tags, translation default, log, developer, account user screen |
| `account` | sign-in by a code sent to the email (`SignInScreen`, `EmailCodeScreen`), Google's sheet (`GoogleSignIn`, the only class on Credential Manager), session kept sealed by the Android Keystore |
| `api` | HTTP client over our own JSON, endpoints and wire models (mirror of bbh-shared) |
| `json` | our own JSON reader and writer |
| `backup` | backup export through the share sheet and restore |
| `oldapp` | moving the React Native app's data on first start, old backup import |
| `reminders` | reminder plan, alarm, notification, boot re-arm, time dialog |
| `share` | text shared into the app: parsing a passage out of it |
| `feedback` | report screen, offline queue and sender |
| `ui` | `kit` (our own widgets), `art` (vector pictures and icons as path data), `motion` (springs, frame clock, drag, the sideways turn between days or months), `nav` (navigator, saved stack), `theme` (palette, text styles, metrics, motion values) |

`scripts/`: `commit-task.ps1` (the only commit), `emulator.ps1` (emulator, screenshots, device
tests, sample data, benchmark), `bundleSuggestionTexts.mjs` (the suggestion texts bbh-api serves; rerun when the dataset
or a translation changes), `showSuggestions.mjs` (checks the dataset's addresses across
numberings), `playUpload.mjs` (CI upload to Play),
`storeScreenshots.mjs` (the Play listing's pictures in `docs/store`, from screens captured on the emulator),
`mac.ps1` (the Mac over SSH: copy, build, tests, simulator, screenshots, sample data),
`iosRelease.sh` (on the Mac's runner: Core tests, archive, upload to App Store Connect),
`appStoreSubmit.mjs` (submits an uploaded build for review with `docs/store/whats-new`).

---

## iPhone app: `ios/`

The twin of `native/`, package for package and file for file (same names; a Kotlin `Foo.kt`
becomes `Foo.swift`). `ios/Core` holds `json`, `data/TaskExecutor`, `data/SeededRandom`,
`data/Settings`, the records of `data` (passage, tag, train mode,
history entry with `HistoryJson`, levels, filter, log, `IdList`, `TagNames`, `LiveTags`), its
schema (`Schema`, `AppSchema`, held to Android's by `fixtures/schema.json`), `SqlDatabase` (the
protocol the stores use; `SqliteDatabase` over Apple's sqlite, and over Windows' own
`winsqlite3` through the `WinSQLite3` system module in the Windows tests; the migration runner's
tests use a file twin) and `Database` (the migration runner), the stores (`PartStore` with
`PartRowShapes`, `SettingsStore`, `DeviceStore`, `HistoryStore`, `PassageTextStore`,
`ReportStore`, `LogStore`), `Storage` (the lock, the executor, restore, wipe and the resets),
`SerialQueue` and `AppData` (only the calls of the features ported so far, the network ones too), `time` (`LocalDate`,
`LocalTime`: Android's `java.time` values the app stores), `feedback/Report`,
`reminders/ReminderTimes` (only the fallback time), `ui/AppLanguage`, `address` (`Address` with
`parse`, `Verse` for Kotlin's chapter-verse pair, `ParsedAddress`, `Numbering` and
`NumberingTables`, `BookTitles` and `BookAliases` with their tables generated from the Kotlin ones
into `BookTitleTables` and `BookAliasTables`, `AddressPick`, `PickerTranslations`; held to Android's by
`fixtures/addresses.json` and `book-titles.json`), `text` (`PassageText`, `Typeable`,
`textToLearn` in `QuoteMarks`, and `Utf16` and `Pattern`, which count UTF-16 units as Kotlin does,
held by `fixtures/passage-text.json`), `translations` (`ShippedTranslations`, `OwnText`, `TranslationNames`, `EsvAllowance`, `TranslationText`, `Requests` and `TextRequests`, `PassageTextCache`; held to Android's by `fixtures/translations.json` and `esv-allowance.json`), `api` (`ApiClient` over `HttpSend`, whose `HttpsSend` is URLSession and the tests' `FakeServer` a stand-in, `ApiEndpoint`, `ApiHost`, `ApiResult`, `ApiVersion`, `AuthModels` for the email code only), `stats` (`Duration`,
`HistoryDays`, `TestDay`, `TestTime`) and `ui`: `motion` (`Spring`,
`VelocityEstimator`, `FrameClock`, `AnimatedValue`), `theme` (`Palette`, `Metrics`,
`TextStyle`, `Motion`, `Blend`, `Appearance` in `Theme.swift`) and `nav` (`Navigator`, `Stage`,
`ScreenSlide`, generic over the app's screen type; `SavedStack`, the stack as JSON text;
`BackSwipe`, the edge swipe's share and go-back decision, which Android's system makes) and
`kit` (`Button` with `ButtonKind` and `ButtonColors`, `PressScale` with its spring, `PageTurn`, the
pages' drag and settle, which Android keeps in `Pages`) and `art`
(`Artwork`, `PathData`, `Sword` without its tap effect, `CheckIcon`, `CloseIcon`, `PlusIcon`, `MinusIcon`, `BugIcon`),
and `onboarding/WelcomeOpening` (the opening's times, which Android keeps in `WelcomeScreen`), so far.
`ios/App` holds `BibleByHeart.xcodeproj` (targets `BibleByHeart` and `BibleByHeartUITests`,
buildable folders, `Core` as a local package), `Info.plist` (the scene, the restoration
activity type, `BBHServer` from the `BBH_SERVER` build setting, staging in the project), and in `BibleByHeart/` the app and scene delegates (`SceneDelegate.swift` also
holds `RootViewController`: navigator, back swipe, the saved stack through the scene's
restoration activity), `api/AppServer.swift` (the build's server and the one `ApiClient`), `data/PickerSources.swift` (the process's suggestion list and text queues, which Android keeps in `AppData`), `ui/theme/Theme.swift` (UIKit colors, fonts, text, layers),
`ui/motion/FrameClock.swift` (the display link clock), `ui/nav` (`Screen`, `NavigatorView`,
`BackSwipeGesture`, `ViewState` for views with a restoration id) and `ui/kit` (`PressControl`,
the base of the buttons; `Label`, `Button`, `Card`, `IconButton`, `RoundButton`, `Entrance`,
`Chip`, `TextLink`, `Input`, `TextArea` (Android's `Input` in its many-line mode), `Pages`, `PageSwitch`, `BottomBackdrop`, `Toast` (Android's system toast),
`TopInset` and `BottomInset` with their gaps over the safe area), `ui/art` (`ArtworkPainter`,
`ArtworkView`), `ui/Strings.swift` (the words in the interface language, from its `.lproj`, with
plurals), `ui/Action.swift`, `ui/Later.swift` (Android's `postDelayed`), `ui/OnMain.swift` (a main-thread
value carried through a worker's callback), `feedback/ReportButton.swift` (with the title row), `AppScreens.swift`
(the screens and the ways between them; the app opens on the welcome) and
`onboarding` (`WelcomeScreen`, `OnboardingScreen`, the passage picker, `SuggestionCard`), `passages` (the list, its filters, `JoinSheet`, `PassageEditorScreen`) and `stats` (`DayLabel`, and `Duration.swift` with the words of a duration), so far. `en.lproj` and `uk.lproj` hold `Localizable.strings`
(a plural's forms as `<name>.one` … `<name>.other`, picked and filled by Core's `TextFormat`), written from Android's `strings.xml` by `scripts/iosStrings.mjs` (never by
hand; `scripts/iosStrings.test.mjs` fails while they differ, run by the commit script).

| Path | What lives there |
|---|---|
| `ios/Core/` | Swift package, Foundation only, built and tested on Windows and the Mac: `Sources/Core/<package>/` with the same package names as `native/` (`data`, `time` (Android's `java.time` values, no Kotlin twin), `training`, `stats`, `home`, `passages`, `address`, `onboarding`, `suggestions`, `translations`, `text`, `settings`, `account`, `api`, `json`, `backup`, `oldapp`, `reminders`, `share`, `feedback`) holding rules, records, storage behind a protocol and each screen's state and events; `Tests/CoreTests/` the same tests, reading `fixtures/` |
| `ios/App/` | Xcode project (folder references), the UIKit layer: one view per screen drawing `Core`'s state, `ui/kit`, `ui/art`, `ui/motion`, `ui/nav`, `ui/theme` as on Android; sqlite, Keychain, notifications, sign-in sheets; `en.lproj` and `uk.lproj`; `assets/suggestions.json`, Android's dataset copied by `bundleSuggestionTexts.mjs` (a Core test fails when they differ); the share extension target (`ShareExtension/`, `ShareExtension.plist`), which opens the app with the shared text through Core's `share/SharedLink` (`bbh://share`); XCUITest flows |
| `fixtures/` (repo root) | JSON cases, one a line, written by the Kotlin test `fixtures/SharedFixturesTest` (a stale file is rewritten and the test fails once; add a rule's cases there); read by `Tests/CoreTests/Fixtures.swift`. `random.json` is Kotlin's `Random(seed)` call by call, which `SeededRandom.swift` repeats. Two backups of one sample (`backup/BackupSample` on both sides): `backup-android.db`, written by `scripts/emulator.ps1 fixtures`, restored by the Swift tests; `backup-ios.db`, written by the Swift test `BackupAcrossPlatformsTest` when missing or older than the schema, restored by the Android device tests (the folder is their assets) |

---

## Repo 1: `c:/Code/bible-by-heart` — mobile app (Expo / React Native / TS)

**Deleting the React Native app** (a plan task, when Fedir says so) removes: `src/`,
`__tests__/`, `test-utils/`, `assets/` (the native apps have their own icons), `App.tsx`,
`index.js`, `app.config.js`, `eas.json`, `babel.config.js`, `metro.config.js`,
`jest.setup.js`, `eslint.config.js`, `tsconfig.json`, `.npmrc`, `.prettierrc`, the React
Native part of `.gitignore`, this section of the map, the "frozen app" lines of `CLAUDE.md`,
the two `react native:` checks in `scripts/commit-task.ps1`, and every dependency and the jest
block of `package.json` with `package-lock.json`. It keeps `package.json` itself (its
`version` is read by `native/app/build.gradle.kts` and `scripts/iosRelease.sh`; the scripts
use Node's built-ins only), `docs/old-app-data.md` and `fixtures/` (the native apps still move
the old app's data and test it), and `projectdiary.md`.

### Root

| File | Description |
|---|---|
| `App.tsx` | entry: loads state once through `bootBackup.loadStoredState` (a failed read writes nothing and shows `EmergencyScreen`), converts it forward when the version differs, offers a backup file of the raw pre-conversion state, wires navigator + splash, wraps the tree in `ErrorBoundary`, and routes Android share-intent text into the add-passage flow |
| `index.js` | RN registry entry point |
| `app.config.js` | Expo config (name, icons, staging/prod variants, `extra.HOST`; **no text-source key** — the server holds it). Android App-Links VIEW filter, both hosts the site answers on (bare and `www.`), + the `.bbhbackup` MIME filter. Plugins: `expo-build-properties` (compile/target SDK 36, min 24 — the only place the Android SDK level is declared), `expo-share-intent` (Android only, `text/*`), `expo-localization`, `expo-secure-store`, `expo-notifications`, `expo-splash-screen` + `expo-status-bar` (listed bare — the splash still comes from the top-level `splash` block, which the plugin reads as its fallback) |
| `eas.json` | EAS build + submit profiles (staging, production) |
| `babel.config.js` / `metro.config.js` | build toolchain. **Deliberately bare**: `babel-preset-expo` applies `react-native-worklets/plugin` itself, and a manual entry double-applies it |
| `eslint.config.js` / `tsconfig.json` | lint + TS config. `include` does **not** cover `__tests__/`, so tests are typechecked by nothing |
| `jest.setup.js` / `package.json` (jest block) | jest mocks + config (preset jest-expo, `testPathIgnorePatterns` for the fixtures, and `resolver: react-native-worklets/jest/resolver` — without it every suite that reaches reanimated dies looking for a native module jest has not got) |
| `package.json` / `package-lock.json` | scripts (dev, lint, test, build-dev/-prod) + the committed lockfile CI runs `npm ci` against |
| `.npmrc` | `legacy-peer-deps=true` — required to install |
| `.github/workflows/submitStagingToPlayMarket.yml` · `submitProductionToPlayMarket.yml` | CI for the **native** app: JDK 21, lint and unit tests, the upload script's tests, a signed bundle, then `scripts/playUpload.mjs` to the internal (staging) or production track |
| `.github/workflows/submitStagingToTestFlight.yml` · `submitProductionToAppStore.yml` | CI for the **iPhone** app on the Mac's self-hosted runner (`bbh-mac`): `scripts/iosRelease.sh` to TestFlight (staging), then `scripts/appStoreSubmit.mjs` for review (production); listing draft in `docs/store/APP_STORE.md` |
| `projectdiary.md` | **Fedir's personal diary — never edit** |
| `readme.md` | public description + roadmap |
| `test-utils/renderWithContext.tsx` | renders a component under an `AppContext.Provider` with a synthetic value and no side effects. Lives outside `__tests__/`, where jest would collect it as a suite. Every test that renders app UI goes through it. Its `langCode` option moves the state's own setting as well as `t`, because the app builds one from the other and a component that reads the interface language off the state would otherwise be tested against a pairing that cannot happen |
| `assets/` | icons, splash, notification images (prod + dev variants) |

### `docs/`

| File | Description |
|---|---|
| `VISION.md` | what the app is, its philosophy, the rules that hold everywhere, locked decisions (read every session) |
| `CODING_RULES.md` | how code is written in all three repos (read every session) |
| `PLAN.md` | the task queue; a finished task is deleted by the commit script |
| `DESIGNS.md` | what Fedir approved per screen, colors and motion values |
| `DIARY.md` · `diary-archive/` | one entry per session, the only file that carries history; older weeks archived into `diary-archive/`, kept on this PC only (ignored by git) |
| `FILEMAP.md` | this file |
| `old-app-data.md` | where and how the React Native app keeps its data, for the move on first start |
| `MAC_SETUP.md` | Fedir's one-time checklist for the Mac mini: SSH, Xcode, the App Store Connect key, the GitHub runner |
| `seed-passages.md` | Fedir's own passage list, the seed of the bundled suggestions |

### `src/` — core

| File | Description |
|---|---|
| `models.ts` | every data model type: AppState, Passage, Address, history, settings, actions (`TranslationModel.sourceId` is the id the API knows a translation by, `null` for the user's own). Also the navigation types — `RootStackParamList`, `ScreenPropsModel<T>`, per-screen param models — which live here rather than in `navigator.tsx`, which imports every screen. And `LevelComponentModel`, the four props every level takes, and `GradientColors` — the two-stop tuple expo-linear-gradient wants, which is what a ternary over theme colors will not infer on its own |
| `initials.ts` | default values for every state version; `createAppState010` is the live one. `getDefaultTranslations` is built from `BUNDLED_TRANSLATION_SOURCES`, and `SHIPPED_TRANSLATION_IDS` fixes their local ids forever — every passage stores one in `verseTranslation`. `getInitialLangCode` picks the interface language a fresh install opens in: Ukrainian for a Ukrainian **or Russian** phone (there is no Russian interface and never will be, but Ukrainian serves that reader better than English), English for everything else |
| `constants.ts` | `VERSION` (state model) + `alowedStateVersions`; `LANGCODE` (the interface languages, the only thing `createT` and the interface picker are built from) and `ADDRESSLANG`/`ADDRESS_LANGS` (the wider set an address may be *written* in, Russian included); `APP_VERSION` (the real app version, read back from `expoConfig`); `API_VERSION` + the `API_LINK` endpoint enum; `BUNDLED_TRANSLATION_SOURCES` (the shipped copy of the API catalogue, in the order every list of translations is offered in); storage keys; training tuning (`PERFECT_TESTS_TO_PROCEED`, `MIN_TEST_OPTIONS`, `STUDY_ONE_REPEATS`, `ERRORS_TO_DOWNGRADE`, `MAX_L50_TRIES`); the enums; `VIBRATION_PATTERNS`; `ANIMATION` (the whole motion vocabulary — durations, spring, rise/press/header distances, stagger, gesture geometry); `LAYOUT` (`maxContentWidth`, `headerHeight`, `scrollBottomGap`); `STATE_PERSIST_DEBOUNCE`; the `COLOR_*`/`THEME_*` palettes |
| `bibleReference.ts` | Bible structure: 66 books as `{titleShort, longTitle}` l10n keys + the KJV verse table, generated from the public-domain ASV. The **fallback** numbering, for ESV and for anything no translation can answer; the verse number is the chapter's highest, not its count |
| `translationNumbering.ts` | what each shipped translation says about its own chapters and verses, generated from the files the API serves: `chapters[bookIndex][chapterNum]` is the highest verse number that chapter carries, zero-based like an address. Every chapter in it is one an address may name, because the files carry the canon and nothing else. Also what reads it: `getTranslationNumbering` (the KJV table when nothing else can answer), `getChapterNumbers` (the chapters of a book, as numbers rather than a count) and `getChapterVerses` (the highest verse, and 0 for a chapter this translation does not have — which is what makes the picker draw no button and the parser refuse the reference out of one answer) |
| `addressLanguage.ts` | book names in an address language the interface does not speak — today the Синодальний's Russian, taken from the file the API serves, which already keys its books by the app's own l10n WORD keys. `createAddressT` is the `t` an address is formatted with; `getBookSpellings` is what the parser registers, and a language with no title of its own for a book contributes none rather than borrowing English's. Two Russian abbreviations are deliberately absent: "1 Цар"/"2 Цар" are 1-2 Samuel there and 1-2 Kings in Ukrainian |
| `navigator.tsx` | the react-navigation stack, typed by `RootStackParamList`: every screen, `headerShown: false`, `freezeOnBlur`, and `animation: "none"` + `gestureEnabled: false` across the whole navigator — a push is a swap, so no card can be left resting half-open. The four screens home reaches carry `detachPreviousScreen: false`, so a pop has nothing left to render. Also `linking` for `bbh://` / `https://biblebyheart.app` (www included, the way the intent filter names both hosts), and the background-notification task. Exports `navigationRef` |
| `storage.ts` | the single `react-native-storage` instance over AsyncStorage (`defaultExpires: null`); every load/persist goes through it |
| `context/AppContext.tsx` | the one source of `state`/`dispatch`, and where `t` and `theme` come from. Persists the state (coalesced to one write per `STATE_PERSIST_DEBOUNCE`, flushed when the app backgrounds), takes the rolling daily backup, handles notification taps. Exports `AppProvider`, `useAppContext`, `AppContext` |

### `src/screens/`

| File | Description |
|---|---|
| `HomeScreen.tsx` | stroke, week activity, and the way into practice/list/stats. One `space-between` column capped at `LAYOUT.maxContentWidth`, the logo sized as a share of the window; wrapped in `HomeSwipe`, whose four directions reach the same four destinations the buttons do |
| `ListScreen.tsx` | the passage list: search, filter and sort entry points, swipeable rows, editor entry. Owns the add flow as one `AddFlowStep` (translation → address → editor), the translation step skipped when there is nothing to ask. Rows are `ReanimatedSwipeable` with a module-level `SwipeActionPanel`; the filter and the sorted data are memoized |
| `FiltersScreen.tsx` | passage-list filters (level, max level, tags, translations); dispatches `toggleFilter` and hands nothing back, because filters live in app state |
| `TestsScreen.tsx` | the training session: the dot bar (`TestNavBar`), the level lookup through a `Record<TESTLEVEL, FC<LevelComponentModel>>`, the session body in an `Entrance` keyed on the test id, and the one way out (a `ConfirmModal` behind the header cross). It also says which test is being asked (`startTestTry`) and what picking another level means here — that one test, re-asked — but it times nothing itself |
| `FinishScreen.tsx` | end of a session: bare `Header` over a scrolling body over a Continue button that stays put — the shell the session summary will fill |
| `StatsScreen.tsx` | global + per-passage statistics |
| `CalendarScreen.tsx` | month/day activity calendar |
| `SettingsScreen.tsx` | settings hub: language/theme + rows into the sub-screens. The account row is gated on `isAutorized` |
| `PassageScreen.tsx` | add/edit a passage; the draft is committed on Save. Saving a **new** passage that has text offers a single-passage drill |
| `ListSettingsScreen.tsx` | list settings: left-swipe tag, translations link, passage import/export, whole-state backup export and restore-from-file |
| `TranslationsSettingsScreen.tsx` · `TrainModesSettingsScreen.tsx` · `RemindersSettingsScreen.tsx` | editable lists over `SettingsListWrapper` |
| `TestsSettingsScreen.tsx` · `NotificationsSettingsScreen.tsx` · `StatsSettingsScreen.tsx` | sub-menus (haptics/auto-level, reminders, weekly metric) |
| `AboutSettingsScreen.tsx` | about, legal and dev mode; its inner about/legal/dev-password dialogs stay `MiniModal`s, and its dev state export/import goes through `utils/backupFile` |
| `UserSettingsScreen.tsx` | account settings and deletion (a dialog, sized to its text) |
| `LogSettingsScreen.tsx` | dev-mode log viewer (list, export, clear); reads on mount and after a clear |
| `LoginScreen.tsx` / `RegisterScreen.tsx` | email-or-username login and registration against the API |

### `src/components/`

Descriptions live in the component library table in `CODING_RULES.md`:
`AddressPicker` `BackupFileOpener` `BackupOfferModal` `BackupRestoreModal` `Button`
`Checkbox` `ConfirmModal` `DotIndicator` `EmergencyScreen` `Entrance` `ErrorBoundary`
`Header` `HomeSwipe` `Icon` + `iconData.ts` `Input` `LevelPicker` `MiniModal`
`PassageEditor` `Select` `SelectModal` `SettingsListWrapper` `SettingsMenuItem`
`SettingsSubScreen` `TagItem` `TestNavDot` `Text` `WeekActivity`.

No component takes `theme` or `t` as a prop; every one reads them from `useAppContext()`,
so every rendering test needs `renderWithContext`. The single exception is
`EmergencyScreen.tsx`, which renders outside the provider by design and therefore uses raw
`react-native` primitives and hardcoded bilingual strings.

| Subdir | Description |
|---|---|
| `levels/L10..L50.tsx` | one file per test level, each named after its only export. They render one test type each and read passage text only through `Passage`. None answers a test from its render body: a test whose passage is gone renders an empty `View` and lets `TestsScreen` leave the session |
| `levels/levelLayout.ts` | the arrangement all seven levels fill — **prompt** (content-sized, scrolls when long), **answer** (takes the rest), **action** (pinned to the bottom, stretched to the column) — plus the column's one side gutter. A stylesheet, not a wrapper |
| `levels/SentenceContext.tsx` | the sentences either side of the range being typed (L40, L50), over `Passage.getContextBefore`/`getContextAfter` |
| `levels/NoOptions.tsx` | what L10/L11 render when the generator handed them no options. Deliberately no skip button |

### `src/services/`

| File | Description |
|---|---|
| `fetch.ts` | API client: auth endpoints, a mandatory `t` (the version-mismatch alert is the one piece of UI down here), token refresh through `isTokenExpired`, the API-version check (the shared `isApiVersionCompatible` decides, so a compatible older app is not locked out), error handling. Its forced logout resets through a functional `setState` updater — never a captured snapshot, which would roll the app back a step |
| `fetchPassageText.ts` | the app's only text source: `fetchPassageText(address, sourceId)` and `fetchTranslationCatalogue()`, which falls back to `BUNDLED_TRANSLATION_SOURCES`. The request carries **no authorization of its own** — the key lives on the server |

### `src/l10n/`

| File | Description |
|---|---|
| `index.ts` | `createT(langCode)` → `t(word)`; exports `WORD = keyof typeof en`, so a key missing from `en.ts` is a type error |
| `en.ts` / `ua.ts` | English / Ukrainian UI strings, flat key→string maps, ~470 keys each. Always update both |

### `src/utils/`

| File | Description |
|---|---|
| `reduce.ts` | THE reducer: every state change goes through it, the training session's clock included — `startTestTry` opens one try per attempt, an answer closes it, `finishTesting` closes whatever is left, and `restartTestAtLevel` re-asks a single test at another level without filing an error. The finalization block self-heals a dangling `settings.leftSwipeTag` and the dev-mode expiry, copy-on-write, so untouched parts of the state come back by identity |
| `stateVersionConvert.ts` | chained state migrations: `versionsConvertionTable` + recursive `convertState`. Newest hop `to011` gives every translation a `sourceId` and merges in the bundled catalogue |
| `backupFile.ts` | the user-owned half of the safety net. Pure: `serializeBackup` / `parseBackup` / `parseBackupEnvelope` (envelope **or** bare state, version-tolerant) / `createBackupFileName` / `readStateVersion`. IO: `exportBackupFile` / `importBackupFile` / `readBackupFromUri`, all total. A backup is the app's own file type (`.bbhbackup`, `BACKUP_FILE_MIME`), with `BACKUP_LEGACY_MIMES` keeping older `.json` copies pickable |
| `bootBackup.ts` | the boot path's safety net: `loadStoredState` → `found`/`empty`/`failed` (keyed on the `NotFoundError` name), `savePreConvertSnapshot` (write-once), `restoreStateFromBackup` (accepts an older snapshot and converts it forward), `loadRestorableBackup`. All total — they log and resolve |
| `address.ts` | everything an address can do, as one namespace over plain data: `Address.format`, `.parse` (finds a reference anywhere in a text, most specific book wins, spellings from every address language, an abbreviation with or without the dot it is written with, regexes built once on the first parse; validated against the translation's own numbering when the caller names one, the KJV table when it cannot), `.equals` (pure; an open end is `null` or `NaN`), `.isComplete` (does it name a verse at all — what "can this passage's text be asked for" comes down to), `.distance`, `.order`, `.versesCount` (how many verses a span covers, counted in the numbering of the translation it is written in — it takes the `sourceId` for the same reason `.parse` does, and a span crossing a chapter boundary is a different number in each of them) |
| `passage.ts` | everything the app knows about a passage's text: `getSentences` (punctuation kept, so pieces rejoin), `getRangeText` / `getRangeDisplayText`, `getContextBefore` / `getContextAfter`, `getWords` (whitespace collapsed, so an index means one word to generator and renderer), `sameWord`, `getFirstWords`, `getVersesCount`, `countEnglishVerses`, and the typing tolerance `foldTypeable` / `typedEquals` / `typedPrefixLength` / `typedStartsWith` (the last for a level grading an answer while it is still being written) |
| `bookAliases.ts` | abbreviations and spelling variants per book, per address language (313 of them), consumed by `Address.parse`. A shipped constant — resolving a reference never needs the network. Its test generates one case per spelling and holds two rules: no spelling names two books, no entry repeats a shipped title |
| `translation.ts` | catalogue logic, pure: `isFetchableTranslation`, `sortTranslations` (the order every screen offers the list in — the shipped sources in catalogue order, anything else after them in the order it had; the same array back when nothing moves), `mergeCatalogueIntoTranslations` (appends only what the app has never seen, never on an id in use), plus the share stamp — `TRANSLATION_ALIASES`, `FOREIGN_TRANSLATION_CODES` and `takeSharedTranslation`, which only takes names the app knows and only where a stamp goes |
| `sanitizeSharedText.ts` | pure cleaner for share-sheet text: folds untypeable characters, strips URLs, wrapping quotes and dangling separators (a dash among them, but only where it stands apart from a word), bracketed verse numbers (digits only) and a leading translation code that stands apart from the verse |
| `parseSharedPassage.ts` | a share payload → `{address, passageText, translationId}`. The order is the design: take the stamp off the RAW text, sanitize, parse the address, cut it out, sanitize again |
| `getTranslationChoice.ts` | `{needsChoice, translationId}` — whether the add flow must ask, and what it preselects |
| `generateTests/` | the test generators: `index.ts` (`generateTests`, `generateStudyOneTests`, `generateATest`, `getPassagesByTrainMode`, `getLastTestedByPassage`, `canOfferPassageOptions`) plus one `createLxxTest` per level, `getErrorGradedSentences` and `getWordsFromErrors`. `createL10Test` stamps its own level, because it is also L11's fallback |
| `getStats.ts` | `getStroke` / `getMaxStroke` (current and longest day streak, linear, sharing one `testDayKey` and counting in whole local days rather than in milliseconds, so a 23- or 25-hour day is still one day and an evening west of Greenwich is still today), `getWeeklyStats`, `getPassageStats`, `getAppStats`, `getTimeBoundStats`. Callers memoize these — they walk the whole history |
| `getPerfectTests.ts` | `getPerfectTestsNumber(history, passage)`, the newest unbroken run of error-free tests at or above `maxLevel`, and `getPerfectTestsNumbers(history, passages)`, the same answer for every passage in one pass |
| `feedback.ts` | the one place that decides whether the phone may buzz: `feedback(settings, patternName)` reads `hapticsEnabled` itself. Sound will be wired here and nowhere else |
| `getThemeFromScheme.ts` | `(themeType, colorScheme)` → `{theme, colors}`; never calls `useColorScheme` itself |
| `notifications.ts` | reminders: `schedulePushNotification`, `getAutoTimeTrigger`, `checkSchedule`, `registerForPushNotificationsAsync` (permissions + the localized Android channel) |
| `fileManager.ts` | `writeFile` / `readFile` through the document picker, plus `readFileAtUri` for a file the app was handed by an intent. A file whose provider reports no MIME type is accepted — the content decides |
| `handlePassageExport.ts` | passage export/import serialization (`passagesToLSV` / `arrayToLSV` / `LSVToArray` / `arrayToPassages`) + dedupe |
| `logger.ts` | `write` / `error` / `readAll` / `clearAll` over a capped ring buffer. Never `console.log` |
| `isTokenExpired.ts` | `decodeJwtPayload` + `isTokenExpired` (malformed or missing = expired) |
| `getSimularity.ts` / `levelsConvertion.ts` / `randomizers.ts` / `toastShow.ts` | string similarity; passageLevel ↔ testLevel; `randomRange`/`randomItem`/`randomListRange`; toasts |
| `formatDateTime.ts` / `secondsToString.ts` / `addZero.ts` | formatting helpers |

### `src/svg/`

`daggetLogo.tsx` (the app mark), `finishCup.tsx` (finish-screen trophy), `manger.tsx`
(December variant of the mark). The two mark files take a `height` and derive the width
from the artwork's own ratio.

### `__tests__/`

| Area | Files |
|---|---|
| smoke | `App.test.tsx` |
| components | AddressPicker, BackupRestoreModal, Button, Checkbox, ConfirmModal, Entrance, ErrorBoundary, Header, HomeSwipe, Icon, Input, MiniModal, PassageEditor (when the editor may reach for text and when it must not), Select, SettingsMenuItem, TestNavDot, Text (+ snapshots) |
| levels | `levels/L10..L50.test.tsx` (+ snapshots) and `levels/levelLayout.test.tsx`, which holds the three-block arrangement structurally |
| context | `context/AppContext.test.tsx` — the coalesced persist |
| screens | FiltersScreen, FinishScreen, HomeScreen, ListScreen, PassageScreen, TestsScreen — driven over a real stateful context where the assertion is about what the reducer did |
| services | `fetchLogout.test.ts` (the forced logout writes through an updater), `fetchPassageText.test.ts` (no headers, the catalogue's fallback) |
| utils | address, backupFile, bookAliases, bootBackup, createL11Tests, feedback, generateATest, generateStudyOneTests, getStats, getTranslationChoice, handlePassageExport, historyScans (the shipped scans held against the naive ones on a 5 000-record history), isTokenExpired, notifications, parseSharedPassage, passage, reduce, sanitizeSharedText, stateVersionConvert, translation |
| e2e | `e2e/flow.test.tsx` — create state → add passages → generate → answer with errors → finish → stats, purely through the reducer and generators, and the guard that no error count is ever rendered |
| shipped tables | `addressLanguage.test.ts` (the two language sets held apart, the Russian titles, and the cross-language rule that no spelling names two books), `bibleReference.test.ts` (the KJV table against its three published totals, and the six books the hand-typed one got wrong), `translationNumbering.test.ts` (a map for every offline source, the chapter counts its file has, the canon every one of them is held to, and the disagreements that are the reason it exists), `initialLangCode.test.ts` (the interface language a fresh install opens in, per phone locale) |
| fixtures | `levelPassages.ts` (the passage every level suite renders), `state006.ts` / `state007.ts` (realistic legacy states for the converter chain). Excluded from `testMatch` |

---

## Repo 2: `c:/Code/bbh-api` — API server (Express / TS / sqlite)

### Root

| File | Description |
|---|---|
| `Dockerfile` / `docker-compose.yml` | three compose services: `local` (source bind-mounted, keeps `nodemon`), `staging` and `production`, which run plain `node ./dist/app.js` under Docker's restart policy. The env files are **single-file bind mounts**, so they must be appended to in place, never replaced |
| `.github/workflows/deploy-staging.yml` / `deploy-production.yml` | CI deploy to the VPS (`git reset --hard` + rebuild) |
| `.staging.env` / `.production.env` / `.test.env` / `.env` | per-environment secrets. All but `.test.env` are gitignored and have never been tracked, which is what makes the deploy's hard reset safe |
| `jest.setup.ts` | `setupFilesAfterEnv`: mocks nodemailer and replaces `global.fetch` with one that throws, so **no suite can open a socket** |
| `babel.config.json` / `tsconfig.json` / `jest.config.ts` / `.eslintrc.json` / `.prettierrc` | toolchain. Jest runs on **one worker**: every db-touching suite opens the same sqlite file and the user routes create and drop the users table, so two suites in flight is one deleting the table the other is using |
| `package.json` | scripts: dev, build, test, docker, genKey |
| `codingdiary.md` | **Fedir's personal diary — never edit** |
| `README.md` | Fedir's own architecture checklist + setup commands. Not an endpoint reference |
| `data/test.db` | sqlite test database — a build artifact, not a fixture: the suite creates and drops its own schema |
| `static/` | the landing page (`index.html`, plain HTML + inline CSS/SVG, en+uk in its own markup), privacy policy, ToS, account-deletion pages, favicon, logo, `robots.txt` |

### `src/`

| File | Description |
|---|---|
| `app.ts` | Express bootstrap: middleware, `recordRequest`, routes, static, listen. On startup: `ensureUsersTableColumns` → `ensureLoginTypesAreJson` → `ensureTestUser` → `verifyMailer` |
| `routes.ts` | every route → its controller, plus `/static`, `GET /stats` and `GET /.well-known/assetlinks.json`, which reads its fingerprints from the env **inside the handler**. The three translation routes are public, because the add-a-passage flow may not require an account; so is `POST /api/user/oauth`, which is itself a way of logging in |
| `constants.ts` | email-code limits, token lifetimes, `TEST_USER_*` for the store-review account (env-overridable; it signs in by `REVIEW_SIGN_IN_CODE`), `ANDROID_PACKAGE_NAME`, `MAX_PASSAGE_VERSES`, and the Google provider's key-set url and issuers (its client ids are per-environment and come from the env file) |
| `models.ts` | server-side types (`AppAddressType` is an alias of the shared `AddressType`). `APIUserModel.oauthSubjects` is the JSON map of provider id → that provider's own id for the account, null on every row written before a provider existed |
| `bibleBooks.ts` | the 66 books in the app's own order — a `bookIndex` is an index into that order on both sides of the wire — each with the code a translation file uses |
| `translations/*.json` | the five bundled translations — four Ukrainian (`ukr-hom`, `ukr-kul`, `ukr-ogi`, `ukr-turk`) and the Russian Синодальний (`rus-syn`, CrossWire's public-domain `RusSynodal` 1.9.1 as getBible JSON) — ~7 MB each: `meta` + `books` + `verses[book][chapter][verse]`. Every file carries the 66 canonical books and their canonical chapters and nothing else — the deuterocanonical books, Ps 151, Esth 11, Dan 13–14 and the Prayer of Manasseh were deleted from the files rather than kept and filtered, so nothing that reads one needs its own idea of the canon. Each file is still **its own numbering**, and they disagree on purpose: `ukr-turk` orders Jeremiah the Greek way (ch29 has 7 verses, not 32) and ends Malachi at 3, `ukr-kul` ends Joel at 3 where the others split a fourth, `rus-syn` runs Dan 3 to 100 verses |
| `controller/user.controller.ts` | get, refresh, edit, edit rights, logout, delete, email confirm. No password: accounts sign in by email code (`controller/emailCode.controller.ts`) or a provider, both through `issueUserSession`, the one place a session is minted. The demo account is blocked from edit/delete |
| `controller/translation.controller.ts` | the catalogue (ESV appears only where a key is configured), the passage endpoint, and the numbering endpoint — one translation's own chapter/verse table, beside the catalogue rather than inside it, and only ever from a bundled file |
| `controller/oauth.controller.ts` | the one provider-agnostic way in: verify the ID token, find the account by the provider's subject, else link the one made with the same email, else create — and answer with the same token pair a code sign-in does |
| `middleware/requireUser.ts` / `validateResource.ts` | JWT guard; zod request validation |
| `schema/user.schema.ts` / `translation.schema.ts` / `oauth.schema.ts` | zod schemas. `getPassageSchema` is an `AddressType` flattened onto the query string, zero-based like the app's own model; `getNumberingSchema` takes the translation id and nothing else; `oauthLoginSchema` builds its provider list out of the registry, so a provider that exists is accepted and one that does not is a 400 before anything is verified |
| `services/base.service.ts` | generic sqlite CRUD (the storage-agnostic layer), `createUsersTable`, `dropDB`, `ensureTestUser`, and the two idempotent startup steps: `ensureUsersTableColumns` adds what the live table lacks and drops the password columns (`usersTableColumnsGone`) it still has (a rename still needs an explicit migration) |
| `services/user.service.ts` | the `users` table as a service: find by email (NOCASE) or by a provider subject, issue a session, link a provider onto an existing account, create one for a provider or email-code user. No password is kept for any account |
| `services/oauth.service.ts` | the provider registry: id → `isConfigured` + `verify`, turning verified claims into `{ provider, subject, email, profileName }`. Google is the only entry today; its client ids are read from the env at request time, and an email the provider has not verified is refused, because an account is linked by email |
| `services/translation.service.ts` | the bundled translations as a served resource. The loading policy is written at the top of the file: nothing at boot, `meta` + `books` + the generated numbering kept once opened, `verses` in a single hot slot. The catalogue's `chapterCount` and every numbering are counted from the verses rather than read from the meta, which can go stale; the files carry the canon and nothing else, so a numbering has no chapter to leave out |
| `services/suggestion.service.ts` | the suggested passages' text and remembered parts, from `src/suggestions/suggestion-texts.json` (written by the app repo's `bundleSuggestionTexts.mjs`) and `suggestion-parts.json` (by hand), served by `/api/suggestions/getTexts` |
| `services/suggestionList.service.ts` | the list of suggested passages: `src/suggestions/suggestions.json` (copied from the app by the same script) until it is changed on the admin page, then the newest row of `suggestion_lists`; adding (checked in every translation), removing, moving, undoing. Served by `/api/suggestions/getList`; a passage with no bundled text has it read from the translation |
| `controller/admin.controller.ts` / `adminSuggestion.controller.ts` | `/admin` behind a password and a TOTP code (off, 404, without `ADMIN_PASSWORD` and `ADMIN_TOTP_SECRET` in the env file): the reports, the suggestions with their forms, the last sign-ins and refused tries (`services/adminSignIn.service.ts`) with sign out everywhere, the blocked addresses (`controller/adminBlocked.controller.ts`, `services/blockedAddress.service.ts`, refused first of all by `middleware/refuseBlocked.ts`; who an address stands for is `utils/networkAddress.ts`); the menu and pages in `utils/adminPage.ts` and `utils/adminSuggestionsPage.ts`, the look in `utils/adminStyle.ts`, no script in them |
| `controller/adminServer.controller.ts` | `/admin/server`: disk, memory, load, last backup, versions (`utils/serverState.ts`), requests by hour and address (`services/requestStats.service.ts`, counted in `utils/stats.ts`), the API and Caddy logs (`utils/logLines.ts`); pages in `utils/adminServerPage.ts`. Where it looks is set in `docker-compose.yml`; Caddy's side is `server/caddy-logging.Caddyfile`. Beside it, also copied to the VPS by Fedir: `server/caddy-limits.Caddyfile` and `server/fail2ban/` (the filter is tested in `__tests__/utils/fail2ban.test.ts`) |
| `utils/logger.ts` | every log line, cleaned by `utils/withoutSecrets.ts`, to the console and to `API_LOG_FILE` (`utils/logFile.ts`) |
| `services/esv.service.ts` | ESV as one more catalogue id — a proxy that reads the key at request time and stores nothing. No memo map, deliberately |
| `utils/normalizeVerseText.ts` | what makes served text typeable: fold → strip apparatus → per-language whitelist, a leftover reported with book/chapter/verse rather than removed quietly |
| `utils/assetLinks.ts` | `parseFingerprints` (drops anything that is not 32 colon-separated hex pairs, because Android rejects a file with one bad statement) + `buildAssetLinks` |
| `utils/stats.ts` | the `/stats` page: `recordRequest` middleware + `renderStatsPage`. In memory, capped, escaped, `noindex`, nothing user-identifying |
| `utils/verifyIdToken.ts` | generic OIDC ID-token verification against a provider's published key set — signature first, then issuer, audience and expiry, RS256 only. The key set is cached for as long as the provider says, and an unknown `kid` is worth one forced refresh, which is what tells a key rotation apart from a token signed by nobody we trust |
| `utils/jwt.ts` / `email.ts` / `logger.ts` | tokens; `sendEmail` + `verifyMailer`; pino |

### `__tests__/`

`app.test.ts` (incl. the assetlinks endpoint, landing page, stats, robots.txt),
`controller/user.controller.test.ts`, `controller/translation.controller.test.ts` (all
three endpoints end to end — including the Синодальний's Greek psalm numbering and the
three verses whose OSIS note had to go content and all — and the ESV proxy against a
mocked fetch: normalization in flight, nothing written to disk or sqlite, two requests →
two upstream calls, an upstream 401 mapped to a 502 whose body does not carry the key),
`controller/oauth.controller.test.ts` (a whole provider login end to end against a key
pair the suite generates and publishes where the verifier looks: a new account, the same
account again, an email change that follows the subject, the link onto an email-code
account, a numbered login name, and a 401 for every way a token can be
wrong — forged, rotated away, wrong audience, wrong issuer, expired, unverified email),
`services/base.service.test.ts`, `services/migration.test.ts`,
`services/translation.service.test.ts` (including a walk over every verse of every
translation asserting the whitelist holds, and every numbering held against the file it
was generated from), `utils/assetLinks.test.ts`,
`utils/normalizeVerseText.test.ts`, `utils/email.test.ts`, `utils/jwt.test.ts`.

---

## Repo 3: `c:/Code/bbh-shared` — shared contract package (standalone, TS)

The client↔server contract both repos depend on — **not** a monorepo. Public at
`github:CalmTed/bbh-shared`, consumed as a git dependency pinned to a tag. `dist/` is
**committed**, because Yarn 1 does not run a git dep's `prepare`, so consumers need no
build step. Zero runtime deps; `tsc` → `dist/` (CJS + `.d.ts`); `node:test`.

Consumed today: the app's `constants.ts` re-exports `API_VERSION`; the server's
`models.ts` takes `AddressType` + `PASSAGELEVEL` and its `constants.ts` re-exports
`PASSAGELEVEL`/`TESTLEVEL`. Still local, pending a v0.0.2: the app's `API_LINK` enum, the
auth DTOs, and the two divergent user models.

| File | Description |
|---|---|
| `src/apiVersion.ts` | `API_VERSION`, `API_COMPATIBILITY`, `isApiVersionCompatible()`, `ApiVersionResponse` |
| `src/endpoints.ts` | `API_ENDPOINTS` — endpoint paths, one source of truth |
| `src/auth.ts` | request/response DTOs for the user/auth endpoints + shared unions |
| `src/primitives.ts` | `AddressType` (nullable end fields) + the `PASSAGELEVEL`/`TESTLEVEL` enums |
| `src/index.ts` / `src/apiVersion.test.ts` | barrel re-export; `node:test` coverage of the compat helper |
| `package.json` / `tsconfig.json` / `README.md` | package config; the README carries the release checklist (rebuild `dist/` before tagging) |
