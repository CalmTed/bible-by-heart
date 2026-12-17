# DIARY — one entry per session

> Newest at the bottom. Each session reads the last 5 entries, never the whole file.
> Entry = a `### YYYY-MM-DD HH:MM` header line, then at most **600 characters**: the task,
> what was done, what was not, what was found out, and friction (AI mistakes, redos, round
> trips; "none" if clean). Over the limit = rewrite shorter. No task numbers.
> `scripts/commit-task.ps1` refuses to commit without today's entry, and moves entries older
> than 7 days to `diary-archive/week-of-<monday>.md`.

---

### 2026-12-10 00:05
Done: `emulator.ps1 seed <months> [translation]` writes suggested passages and their history up to now into the debug app (SampleSeed, test APK only); `devicetest <class>` runs one class; LongUseSimulation shares the generator, so its numbers start a new series. Emulator: home, stats, finish with 3 months. Feedback folded: 5 new tasks. Found: a streak that looked wrong was the clock crossing midnight; LongUseSimulation uses translation id "kjv", not "eng-kjv".

### 2026-12-10 00:15
Done (unattended): greeting was already finished live; the placeholder box (ArtRoom) is gone from every form screen's column, content sits lower than the middle on report, sign-in, register, password reset and old-data notes; report wolf, its test and reportWolf.mjs deleted. Device test, unit, lint green; emulator light and dark. Found: uk greeting «Радий, що ти тут.» has the app speaking of itself, gendered (for the language sweep); password reset still says "We send".

### 2026-12-10 01:15
Done: day totals stored beside history (migration, recounted when the zone changes); home, stats, calendar, reminders read them; stats repeat reads each passage's latest session. 5 heavy years: home 4.2 s→22 ms, stats 4.6 s→166 ms, calendar 3.9 s→11 ms, reminders 3.9 s→85 ms; db +11%. Not done: finish, day, plan (next task). Found: a one-time recount after the update, 1.8 s at 5 steady years, 7 s at 5 heavy; a cursor copies every row before the first read. Fedir answered 4 questions live; applied.

### 2026-12-10 01:43
Done: finish, day, plan and session end read only needed rows (session index, migration 11; day window; newest run + wrong answers). 5 heavy years: day 5.1 s→30 ms, plan 4.4 s→57 ms, finish 6.2 s→39 ms; db +12%. Device test: each loads the same as from every row; 139/139. Not done: stats 161 ms (latest sessions 88, day totals 41); one GROUP BY query was slower (163), reverted; new task. Finish screen not reached by hand (10 tests). Found: stats level bars looked empty on the emulator.

### 2026-12-10 02:20
Done: each passage's newest test (session, time) kept in history_latest beside the history (migration 12, filled in 20 ms at 5 heavy years); stats reads latest sessions in one query, last-trained reads it too. 5 heavy years: stats 161→93-97 ms (latest 88→20, day totals 44). Device tests 144/144, emulator stats with 6 months seed. Not done: day totals (44 ms) are now the bulk; stats is just under budget. Found: stats content scrolls under the status bar (in First day polish).

### 2026-12-10 04:40
Done: finished the cut-off editor work: Repeat with − and + and "Next time" (RepeatEvery, one rule shared with training's order); About this passage (added, last trained, sessions and time, level dates); slipping words softly marked; "Often mixed up with" from 2 mix-ups. en + uk; unit tests; emulator with 3 months seed, saved and reopened, uk dark. Not done: repeat only for saved passages. Found: due days count in UTC but the shown date is local; no mixed-up line seen in the seed.

### 2026-12-10 04:47
Done: one function for an address's book-name language (TranslationNames.language/title) for list, editor, tag page, finish, training, onboarding; the tag page wrote every address in the interface language. Editor cuts a long text to 8 lines, "Show the whole text", tap opens. BottomBackdrop behind the fixed button: editor, picker, onboarding. Unit, lint green; emulator uk light, dark. Found: the own-text mismatch itself did not reproduce; uk «Отримую текст», «Торкнись» break the language rule.

### 2026-12-10 05:09
Done: BottomInset, one function and one 24 dp gap for every screen's bottom (19 screens; 6 settings pages never cleared the bar). Home: picture shrinks, then is left out, so the week bars fit (Android's measure cache hid it at first). Level 1: answers scroll, prompt keeps 96 dp, right answer scrolled into sight. Unit test; emulator 320x569 and 360x640 dp, 3-button bar, light and dark. Not done: device test for training. Found: settings' "Verses/Minutes/Sessions" chips cut ("Minut") on a small phone.

### 2026-12-10 05:19
Done: AccountForm names the first rule each field breaks; CheckedField (check or cross at the end, the rule under it, room kept so fields never jump) on sign-in, register and both reset forms. Password symbols back to the old app's set, Latin only. Unit tests; emulator en light, uk dark. Not done: TalkBack state of the check, fields read by position. Found: the server checks only password length 8+; register_refused says «Спробуй» (language sweep).

### 2026-12-10 05:44
Done: day average change only with a month before, (now−before)/before; a missed test returns reordered (right answer moved; saved session keeps it); «Selected» shown in the interface language (TagNames); top rule: content 24 dp below the status bar, scrolls clip there (SystemBars, TopInset, ScreenScroll, every screen); one "N days in a row" plural. Unit, lint, 142 device tests; emulator fresh install, en and uk. Not done: no test for the clip. Found: tags cannot be renamed; first-frame top padding on 3 screens.

### 2026-12-10 05:53
Done: language sweep: 23 en and 24 uk strings and 9 reminder pairs rewritten (no «спробуй»/"try again" advice, no we/I, no gendered «забув», «ти просив», «радий»); LanguageRuleTest over both files (fails on the old ones), StringFiles shared with the error-count test; Турконяк source line in settings' translation page. Emulator uk. Not done: plain instructions («Торкнись») kept, asked. Found: «категорії», «теги», «мітки» mixed in uk (asked).

### 2026-12-10 09:31
Done: finished the cut-off task: suggestion texts and parts served by bbh-api (/api/suggestions/getTexts, 40 ids a request), fetched in batches for cards near sight (Requests), ESV and old servers fall back to getPassage; KJV default, ESV second; VISION rows. Unit, lint, API 252; emulator fresh, offline, back online. Not done: no device run against the new route (ApiClient refuses http). Found: production lacks KJV and getTexts: deploy bbh-api first. Bundle-vs-dataset test runs only with bbh-api beside.

### 2026-12-10 09:42
Done: ApiHost reads BuildConfig.API_SERVER: debug always staging, release from -Pbbh.server (workflows set staging/production; default staging, bad value stops the build). Reports and log export name the build (0.3.x+debug.staging). A saved session remembers its server; one from another server counts as signed out. Unit tests; emulator shows KJV texts, which only staging has. Not done: reset links of both hosts still open every build. Found: both hosts share one IP.

### 2026-12-10 09:56
Done: TrophyCup (flat yellow, Palette.trophy, no brown or gradient) replaces the old FinishCup on home's line and finish (140 dp); TouchPoint makes confetti start where the finger touched (middle for keyboard/TalkBack, forgotten when lifted outside); DESIGNS updated. Unit tests, lint; emulator fresh first training, light and dark, bursts at left/right taps. Decision: finish's top cup became the same icon. Not done: finish block is still a Button (no cup on it).

### 2026-12-10 10:16
Done: Entrance (ui/kit) is the one entrance motion: welcome sword from screen middle to place, then words, buttons; first passage-list cards rise in; first test's answers 250 ms late; home picture settles from 112%, week bars grow. Values in Motion and DESIGNS. Unit tests, lint; emulator fresh + seeded. Found: shared bar growth never finished bars past the 5th (fixed, count-aware). Welcome's last button sits under the nav bar on the emulator until scrolled; not fixed. Recordings in native/build/screenshots/first-open-motion.

### 2026-12-10 10:30
Done: Milestone holds whole-number steps only (10/500/1000 days, 1, 6 months, years; verses and passages 5, 20, 50, 100…; hours; repetitions); longest-training and most-level-ups records gone from home, finish, stats, day screen. Stats card "Milestones": next step per kind with a bar (Milestone.progress). Day screen names that day's milestones. HistoryDays carries tests per day. Unit tests; emulator seeded, en and uk. Asked: Days card's "best streak". Found: day screen repeats "10 days in a row"; target reads "100 h 0 min".

### 2026-12-10 10:49
Done: OpenLevels: developer mode opens every level in the training sheet and train modes, any build (debug no longer opens all). Developer rows Remove passages, Remove history (copy without history), Reset all (deletes the account when signed in, then wipe; opens welcome); wipe keeps old-app-moved. Device and unit tests; emulator en, uk. Decision: editor's level stays earned-only. Found: reset keeps .before-restore copy; a server-gone account blocks Reset all; home says "best: Wednesday".

### 2026-12-10 11:02
Done: uk «категорія» for a tag everywhere: 12 strings (settings, tag page, swipe, restore, TalkBack labels); UkrainianTagWordTest (fails on the old file); VISION language rule. Emulator uk: settings, tag page, swipe sheet. Not done: Турконяк top task: the folder has no photo newer than 7 Dec, so the 73 suggested passages' pages (by header: 571, 576, 614, 912, 915, 1068…) are on no photo; list in state/turkonyak-missing.md, asked, moved down. Found: restore text says «вірші» where en says passages.

### 2026-12-10 11:16
Done: SideTurn (ui/motion) + TurnFrame: day screen and month calendar follow the finger, turn past halfway or on a flick, settle on the move spring, resist (a third) and bounce with nothing that way; the calendar draws the next month and its name beside; strip taps and arrows slide too. ActionColumn centres content; both reset screens get the account backdrop. Fling and resistance values moved to Motion. Unit tests, lint; emulator seeded. Decision: Турконяк task moved down (waits). Found: old-data notes have no backdrop.

### 2026-12-10 11:30
Done: calendar shows the month's totals under its days (time spent, verses, sessions, days trained) in a card of StatTiles; MonthTotals counts them through WeekTotals.days, as home's week; CalendarDays loads the days and passages; MonthPage (days + card) slides as one under a turn. No card for a month with no day trained. Unit tests; emulator uk, seeded, drag mid-turn. Decision: Турконяк task moved down (no new photos). Found: a session over midnight counts on both days in the month's sessions, as on home.

### 2026-12-10 17:59
Done: Join passages: PassageJoin (one rule: the first keeps address, text, level, history and takes the other's tags, not the archive; the other is archived with its history, whole or not at all). Editor "Join with…" opens JoinSheet: other unarchived passages, then what stays and one question; the editor puts the taken tags on its choice, unsaved changes stay. CappedScrollView shared with ChoiceDialog. Unit + device tests; emulator uk. Decision: archived passages are not offered. Moved Join to top (two above wait).

### 2026-12-10 18:10
Done: Fedir answered: the longest streak stays, stats only. Days card tile reads "13 days in the longest streak" (DaysInARow.longestCaption, plural en + uk); home and finish keep the current days in a row (checked: nowhere else shows the longest). VISION records rule names this exception. LongestStreakWordingTest; emulator seeded, en + uk. Decision: wording "days in the longest streak" so the number reads as days. Fedir's live note: missing Турконяк photos copied; that task un-waited, question deleted.

### 2026-12-10 18:29
Done: Турконяк OT from Fedir's 53 new photos: 113 suggested verses Lev 11:44 to Ezek 14:6 read by eye, all differed, set to the paper; 25 remembered parts rewritten; texts rebundled; API 252 green. turkonyakPage.mjs finds photos by file name (new photos shifted positions). Gap check in page order: 8 places on no photo (Ps 78, Ps 100, Jer 33:3, Matt 25:22-46, John 11:25-26, 2 Cor 4:1-5, Col 2:6-10, 1 Tim 3:1-13), asked. Split: NT (~180 verses) is the next task. Found: Fedir was right, Lev/Num were on photos 2-3.

### 2026-12-10 19:45
Done: Турконяк NT: 180 suggested verses read at zoom, 14 differed (і/й, в/у, John 3:3). Fedir's live 16 new photos: Ps 78 (72 verses) and Ps 100 rewritten to the paper, Jer 33:3, Matt 25:46, 2 Cor 4:3-4 fixed; 4 remembered parts rewritten; rebundled; API 252 green. Check: every suggested verse is claimed by a done photo except Gal 2:20 (page 1102 unphotographed), asked. Decision: unphotographed-pages task merged into this one. Friction: previews miss one-letter changes; new photos sideways.

### 2026-12-10 20:10
Done: Easter art proposed: CrownOfThorns and Dove in ui/art (outline + color, unit tests), not on home yet; demo via a temporary home wiring, easter-sheet.png light/dark. Fedir sent a reference dove live; redrawn after it (wings high, olive branch). He then asked for an exact copy: refused (likely licensed stock art), asked for a licensed source. DESIGNS Easter windows set to Fedir's (Holy Week, dove to Ascension). Also committed: a live session's Gal 2:20 fix (photos json, plan line).

### 2026-12-10 19:16
Done: level 32 "in order": Phrases (cut at punctuation, 2-6 words, at least 3), Level32Generator (whole passage up to 12 phrases, else a sentence run leaning to wrong words), Gaps holds phrases so level 3's screen, saving and errors serve both. Only in developer mode by chance until Fedir picks how (asked). Unit tests; emulator en + uk, restore after relaunch. Not done: offered by default. Found: right phrase is ringed word by word. Friction: the level sheet moves with its extra line, so taps missed.

### 2026-12-10 21:00
Done: docs/GOOGLE_SIGNIN_SETUP.md: project, consent screen (basic scopes, test users), one Web client (id into both VPS env files as GOOGLE_OAUTH_CLIENT_IDS and to QUESTION.md), Android clients per package and key (Play app signing, upload, .debug, benchmark), this PC's debug SHA-1, troubleshooting. Asked ahead: the client id, and the Credential Manager dependency. Found: bbh-api already has POST /api/user/oauth with RS256 checks; bbh-shared has no types for it yet.

### 2026-12-10 19:38
Done: bbh-api static/bible-by-heart-privacy-policy-uk.html, faithful to the English page (same date, sections, «ти», no gendered forms, direct Google link); site footer's uk link and the app's privacy link (settings, register) follow the interface language through one string; test, emulator en + uk. Not done: terms and account-deletion pages are English only (reported). Friction: until Fedir deploys bbh-api the uk link is a 404.

### 2026-12-10 19:50
Done: Play Billing researched, asked as one question: Google keeps 15% for under $1M a year, one-time and subscriptions (EEA 10% + 5% billing fee since 30 Jun 2026; Ukraine 15% needs the 15% tier enrolment, else 30%). Recommended premium = sync, about $5 a year or $15 once. Asked ahead: Play Billing Library v8 is required, a new dependency. Reordered: level 32 (waits) below this task. Not done: hosting cost unknown to the docs. Friction: Google's fee pages disagree on one-time rates.

### 2026-12-10 23:49
Done: Play build had no uk strings (Play split by language; measured on Fedir's APK and with bundletool): bundle keeps every language; reminder in the chosen language; add button hides under the keyboard (VISION rule); milestones «Віхи», no "Next:"; week strip taps trained days only. Tests fail without each fix. Fixed SampleHistory L32 compile break. Not done: translation source line (asked which list). Found: ActionColumnDeviceTest fails (755 vs 756), untouched. Friction: Android 17 phone, emulator 16.

### 2026-12-10 23:55
Done: bbh-api landing page in the app's honey look: Palette colors light and dark by the system, system sans, the colored sword inline (logo.png is on white), the account backdrop's stripe and band, gradient Google Play and outlined App Store, uppercase card headings. Every text checked identical by a script. Screenshots phone (412 px iframes) and desktop, en + uk, light + dark, asked Fedir to approve. Decision: no sticky store bar (sticky-bottom never showed once scrolled). Not done: App Store button kept though iOS is not a goal. Friction: headless Edge clamps width.

### 2026-12-11 00:36
Done: every disk and network call moved from MainActivity into data.AppData (built per activity for its language and the «Selected» name; workers, API, text requests per process); MainActivity keeps lifecycle, look, intents, pickers, back. Also committed the live session's removal of the translation source line. Emulator: home, passages, stats, settings change, training. Found: default translation for new passages is read once at build, so a change shows only after a rebuild (reported). ActionColumnDeviceTest still fails 755/756.

### 2026-12-11 00:47
Done: slipping passages come more often: training.Slipping weighs the oldest-trained session order (built-in mode and any mode with that order): wait since last training × (1 + slips in the last 5 tests); HistoryStore.recentSlips reads them per passage. Unit tests (300+ simulated sessions: 1 slip ≈ 2×, 2 ≈ 3×), device test vs every entry. Welcome's daily line says it, en + uk (a 4th point pushed the buttons down). Not done: other orders unchanged. Found: welcome's second button sits under the gesture bar until scrolled.

### 2026-12-11 01:40
Done: spaced rests from history (training.SpacedGap: 1,3,7,14,30,60,120,240,365 days; clean day after half the rest grows it, a slip shortens, an early clean day changes nothing); DailyMix: due weakest first, about 30% not due; finish rows say "Next time in N days". Slipping folded in. Half-year simulation tests. Welcome tweaks (Fedir, live). Not done: emulator check of the finish line (Fedir stopped it). Found: the mode order label "oldest trained" now means the daily mix.

### 2026-12-11 01:10
Done: new passages' default translation follows the interface language (chosen in settings, else the phone's) via ShippedTranslations.chosen, read from the last stored settings so a change applies without a rebuild; "Automatic" line says the app's language; VISION rule added. Emulator: en phone + uk interface opens suggestions in Турконяк, Огієнко picked applies at once. Folded feedback (midnight refresh, «Розподілення уривків») into the home days task. Asked: topic names language. Friction: none.

### 2026-12-13 20:37
Done: Google sign-in on both account forms through Credential Manager (GoogleSignIn only), shared types, Kotlin mirror; label «Увійти через Google» (Fedir, live). Emulator: Google accepts the debug app; closed sheet and offline return calmly; R8 build works, cold start 371 ms. Also commits the live session's work. Not done: a real sign-in to the end (no account on the emulator). Asked: unconfirmed email linking. Found: rotating during the sheet leaves the form open; register sends no language. Friction: googleid 1.2 needs a newer Kotlin; piping emulator start hangs.

### 2026-12-13 20:58
Done: textToLearn drops quote marks with no pair at every level, in slipped words and on suggestion cards (64 bundled texts had one); bbh-api leaves out psalm titles: title-only verses in four translations (246, checked against KJV counts), ESV titles and Psalm 119 letter names (checked live on all 150 psalms). Emulator: level 1. Not done: passages saved before keep their title. Asked: titles inside verse 1. Found: ESV still sends "Selah"; HistoryReadsDeviceTest's finish test fails since the rests came (againInDays). Friction: none.

### 2026-12-13 21:18
Done: store screenshots, five in en and five in uk, 1080 × 1920, in docs/store: today's screens (dark, sample data), the striped background, our own drawn phone, the five levels as turned phones reaching into the neighbours. Captions are the current listing's, one comma added. scripts/storeScreenshots.mjs draws them from emulator captures kept in native/build/store-screens. Asked: the feature graphic's «граючи». Found: lines between rows in the train mode editor start at an icon's indent though there are no icons. Friction: Edge's launcher returns before the picture is written.

### 2026-12-13 21:24
Done: admin panel base: honey look light and dark, menu (bottom bar on a phone), Sign-ins page with the last 10 sign-ins and 100 refused tries (time, address, device, reason; nothing typed), sign out everywhere. Checked in a browser, phone and desktop. Ready-made tools (Beszel, GoAccess, CrowdSec) not taken: none does logs, stats and blocking together, three more services and sign-ins. Not done: the sword art on sign-in. Found: addresses are right only if TRUSTED_PROXY_HOPS is set on the VPS. Friction: none.

### 2026-12-13 21:41
Done: admin Server page: what needs a look, disk, memory, load, backup age, requests by day, week, month, slow and failing addresses, versions; API and Caddy logs with a filter. Checked in a browser, phone and desktop, light and dark. Logs no longer hold passwords, tokens, emails (failed requests were logged whole). Not done: Caddy's log needs Fedir's steps in bbh-api/server; never run on a real Caddy or in Docker. Proposed: closing public /stats. Friction: the git hook blocks a script that only contains the words of a git command.

### 2026-12-13 21:52
Done: admin Blocked page (block, unblock, one tap from Sign-ins; IPv6 by /64; never the proxy's or own address), 403 before anything is read; limits count IPv6 by /64; reports removed for good (text and email erased, id kept). Caddy limits and four fail2ban jails in bbh-api/server with steps. Checked in a browser, phone and desktop. Not done: fail2ban and Caddy config never run on a real server; only the filter rules are tested. Found: STOP line had no dash, so the commit script would skip it; fixed. Feedback folded below STOP. Friction: no Linux here.

### 2026-12-13 22:12
Done (Fedir asked live, so it went above STOP): the GitHub check of bbh-api failed because the admin menu test opened the Server page without creating request_hours; here it passed only because data/test.db was kept from earlier runs. The test creates the table; jest now deletes test.db before every run. Every suite also run alone on an empty database: no other fails. The server itself was right, it creates the table at start. Not done: not pushed, so not seen green on GitHub. Friction: none.

### 2026-12-15 22:30
Done (Fedir asked live, above STOP): reminder texts tied to a time of day come only in their hours, lunch 12–13, night 22–03; the icon is the old dagger PNG, trimmed. Checked on the emulator at 12:30 and 22:10. Admin Users page and SQL page (own connection, 10 s cut-off, 500 rows, one statement). Feedback folded below STOP. Found: the Play review account signs in by password, which email-code accounts remove. Friction: the git hook blocks setting changes aside, so both went in one commit.

### 2026-12-15 23:00
Done (Fedir chose email-code accounts live): /api/user/requestCode and /codeLogin, codes hashed, 10 min, 5 tries counted atomically, 1 a minute and 5 an hour per email, 30 an hour per address; the first code makes the account. The review account takes REVIEW_SIGN_IN_CODE from the env file under the same limits. bbh-shared types and Kotlin mirror. Not done: the app screens, and removing the password calls (next task). Found: nothing in bbh-api lists its env values. Friction: none.

### 2026-12-15 23:26
Done: sign-in is the email, then the six-digit code (signs in by itself when whole); register, password reset and the reset link gone; Google stays; one agreement line for both. Split the task: the server cleanup is next. Checked on the emulator against a local mock (staging lacks the new calls until pushed), patches reverted. Review: a recreate re-sent the code; fixed with a test. No iOS code this session. Friction: adb typed the email garbled once.

### 2026-12-15 23:34
Done: login, register and password reset calls, the reset page and bcrypt are gone; the password columns are dropped at start from a live table (else inserts fail on NOT NULL passwordHash); the review account has no password, only its code. bbh-shared and Kotlin mirror drop the types. Legal pages no longer claim a stored password. Failure tests: the old calls 404 and make no account; column drop keeps rows. Not done: email confirmation link still exists. Found: /api/user/get returns emailConfirmationCode. No iOS code this session.

### 2026-12-15 23:47
Done: the iOS plan folded into VISION, CODING_RULES (Swift section, the Mac), CLAUDE.md and FILEMAP, then deleted; MAC_SETUP.md for Fedir; scripts/mac.ps1 (its remote scripts checked with a fake ssh and bash -n); the commit script runs swift test and mac.ps1 test when they can, loudly skipped otherwise. Not done: Swift for Windows, which needs Build Tools and admin, asked of Fedir. Dropped the stale Google-over-password question (no passwords now). No iOS code yet; mac.ps1 never ran against a Mac.

### 2026-12-15 23:59
Done: split the iOS foundation; this half is ios/Core (Package.swift, JSON, TaskExecutor, SeededRandom equal to Kotlin's Random(seed) call by call, durations) and the Kotlin fixtures exporter (fixtures/random.json, durations.json, rewritten when stale) with Swift tests reading them. Not done: the Xcode/UIKit half, next task. Uncompiled: all of ios/Core (no Swift on this PC, no Mac). Found: git autocrlf turns fixtures to CRLF on checkout, so the exporter compares ignoring \r.

### 2026-12-16 00:20
Done: split the task; this half is the Xcode project (app + UI test targets, buildable folders, Core as local package), scene, UIKit Theme, display link clock; in Core the springs, velocity, frame clock, animated value, theme values, Navigator and Stage (generic over the screen) with every Kotlin test ported. Uncompiled: all of ios/ (no Swift here, no Mac). Check at first Mac build: the scheme's only tests are UI tests, which mac.ps1 test skips; xcodebuild may refuse. Swift preconditions can't be tested, so isStack/canReplace checks are.

### 2026-12-16 00:27
Done: Screen, NavigatorView, edge back swipe (go-back rule in Core BackSwipe, tested), stack saved through the scene's restoration activity (SavedStack JSON in Core, tested), ViewState for views with restoration ids; PressControl base, Label, Button, Card, IconButton, RoundButton (icon any view until art is ported); ButtonColors and PressScale in Core with Kotlin tests. Uncompiled: all of ios/. Check on Mac: Swift 6 isolation (assumeIsolated), a touch on a leaving screen is not cancelled as on Android.

### 2026-12-16 00:51
Done: split iOS data in three; this part is the records, HistoryJson, IdList, TagNames, LiveTags, Address value, Schema, AppSchema, SqlDatabase protocol, SqliteDatabase (Apple only), migration runner with snapshot; Kotlin tests ported, runner tested on a file twin. New fixtures schema.json and history-json.json; Swift AppSchema checked equal by a Node script. Uncompiled: all of ios/. Found: Swift refuses sentences [2,1] that Kotlin reads as empty; replaceItemAt on Windows unchecked.

### 2026-12-16 01:08
Done: iOS stores (parts, settings, device, history with day totals and latest, texts, reports, log), Storage (lock, restore, wipe, resets), SerialQueue, AppData (only ported calls), LocalDate/LocalTime, Report, HistoryDays; Kotlin tests ported. Decided: Windows tests use Windows' own winsqlite3 (system module), not a twin, so the stores run on real sqlite; docs follow. Uncompiled: all of ios/. Check first: the WinSQLite3 module, Storage.app, the main-run-loop test.

### 2026-12-16 04:30
Done: finished the cut-off backup work: Swift BackupExport, BackupRestore (copy then Storage.restore), AppData save/restore, UIKit share sheet and picker; one sample (BackupSample) on both sides, fixtures/backup-android.db by emulator.ps1 fixtures, Swift restores it and writes backup-ios.db, which the Android device test reads from its assets (it skips until then). Old-app backup restore moved into the old data task. Uncompiled: all of ios/, the new backup Swift too. Found: node 24 has node:sqlite to inspect a db.

### 2026-12-16 04:33
Done: split the task; this half is iOS address (parse, numbering, titles and aliases generated from Kotlin, pick) and text (PassageText, Typeable, textToLearn) on UTF-16 units and NSRegularExpression as Kotlin counts; Kotlin tests ported; new fixtures addresses, book-titles, passage-text. Uncompiled: all of ios/, these too. Found: typedFitLength returns a raw length when all fits, else a composed one (both apps); "Філип'ян" is not read (only Филип'ян).

### 2026-12-16 04:42
Done: iOS api (ApiClient over a swappable HttpSend, URLSession without redirects; endpoints, host from BBH_SERVER in Info.plist, version, email-code models) and translations (shipped, own text, names, ESV limit, text fetch, requests, cache), PickerTranslations; Kotlin tests ported; new fixtures translations and esv-allowance. Uncompiled: all of ios/, these too. Check first: static URLSession Sendable on Windows; the 4 MiB limit is checked after download, not early as Android.

### 2026-12-16 05:08
Done: split old data; this part is Core: the Expo app's AsyncStorage folder (manifest.json, long values in MD5-named files; Application Support then Documents), upgrade, converter, move, StartRoute, OldBackupImport, BackupRestore telling db from text; Kotlin tests ported. Screens and start moved to "iOS start", the Keychain session into the account task. Uncompiled: all of ios/, these too. Found: an empty old sentence range becomes nil on iOS (Kotlin keeps an empty range).

### 2026-12-16 05:18
Done: split onboarding; this half is Core: Suggestions, SuggestionOrder, SuggestionList, SuggestionTexts, SuggestionTheme (titleKey), RememberedPart, PassagePicker, OnboardingStart (passages, save); Kotlin tests ported; the dataset copied to ios/App/BibleByHeart/assets by bundleSuggestionTexts.mjs, a test fails when it differs from Android's. Add-your-own moved to the passages task. Uncompiled: all of ios/, these too. Check first: Suggestions.read's optional map, PassagePicker init order.

### 2026-12-16 05:28
Done: split onboarding screens; this half is iOS strings (all of Android's strings.xml, plurals in stringsdict, by scripts/iosStrings.mjs; its node test runs in the commit script), Strings in the interface language, Core art (Artwork, PathData, Sword, icons) with tests, ArtworkView, Entrance, the welcome with its opening; the app opens on it, buttons not wired yet. Navigator keeps a part's rise while sliding. Uncompiled: all of ios/, these too. Check first: Later's Task closures, stringsdict plurals in uk.

### 2026-12-16 05:52
Done: iOS picker: Chip, TextLink, Pages (PageTurn in Core, tested), PageSwitch, BottomBackdrop, Toast, ReportButton and BugIcon, SuggestionCard, OnboardingScreen with restore; AppData's save and network calls, PickerSources; the welcome opens it. Not done: added passages, start, report (later tasks, noted). Uncompiled: all of ios/, these too. Check first: OnMain boxes, Pages vs scroll gestures, card growth. Friction: no Swift here.


### 2026-12-16 09:09
Done: split passages in three; this is Core: PassageList, TagChoice (+ editor tag state), PassageJoin, EditedText, SavedPassageEdit, RepeatEvery, PassageTotals (LevelTotal in AppTotals.swift, alone), PassageAbout, AddedPassage, saveAdded/saveAll; Kotlin and device tests ported. Uncompiled: all of ios/, these too. Check first: try placement, tuple pending list in refreshed, XCTest helper names. Stale RUNNING (05:53) retaken.

### 2026-12-16 09:21
Done: split passage screens; this is the list: PassageCard (long press grows in place), LevelSteps, SwipeRow (SwipeReveal in Core, tested), Input, Dialog, ChoiceDialog, ConfirmDialog, ListRow, CappedScrollView, KeyboardRoom, sort and filter icons, AppData list calls; the picker's start now opens the list. Filters, join, editor, add: next tasks. Uncompiled: all of ios/, these too. Check first: table cell self-sizing during card growth, pan vs table scroll, Dialog tap delegate.

### 2026-12-16 09:30
Done: iOS filter screen (RangeSwitch with RangeRun math, ChipFlow with FlowRows, Toggle, RowGroup, ScreenScroll; Core tested), Sheet and JoinSheet (PassageJoin.preview, for the editor next), AppData.chooseFilter, Inset shared; the list opens the filters and the picker again (adding, held left out). Review: a second layout pass for scroll restore, the scroll waits for the level drag. Uncompiled: all of ios/, these too. Check first: ChipFlow intrinsic height in the stack, weak picker capture in AppScreens.

### 2026-12-16 09:48
Done: split editor; this is the editor screen (text card, field with twins and put back, tags, repeat, levels, About, archive, delete, join), TextArea (UITextView; Android's many-line Input), MinusIcon, dayLabel and duration words, Chip.show, AppData's editor calls; the list opens a passage. Address picker and Add your own: next task. Uncompiled: all of ios/, these too. Check first: refreshCut's textRect in layout, card tap vs Edit link, weak `shown` in AppScreens closures.

### 2026-12-16 09:55
Done: split address picker; this is the picker: PickerGrid (PickerCellSide in Core, tested), PickerCell, AddressPickerView (steps sliding, translation row, go-on chip, rising Add), the screen with its saved pick; editor's title and chip and the list's "by hand" open it. Review: Add after the picker left is ignored. Onboarding "Add your own": next task. Uncompiled: all of ios/, these too. Check first: grid stretch in the step stack, layoutIfNeeded inside init, cell label fit.

### 2026-12-16 10:25
Done: iOS onboarding "Add your own": the picker opens the address picker in its translation, the editor hands the new passage back (add), added cards first on For you (round button lets go, rise in when added), saved with the start through saveAll, kept in the saved screen; AppData.savePassages takes them. Uncompiled: all of ios/, these too. Check first: static added(_:) beside the added property, weak shown in addedCard.

### 2026-12-16 10:37
Done: split training in four; this is Core: TestRules, PlannedTest, OpenLevels, PerfectRun, LevelStanding, SpacedGap, DailyMix, TrainModePassages, SessionLevels, TestInput, level 1–2 generators (TrainingPlan only its constants), Kotlin tests ported; new fixtures generators, spaced-gaps, daily-mix from the Kotlin exporter, read by TrainingFixturesTest. HomeTrainMode test waits for iOS home. Uncompiled: all of ios/, these too. Check first: shadowing, `if` expression in the fixture test.

### 2026-12-16 10:44
Done: iOS training Core levels 3–5: ErrorWords, FirstWords, Gaps (bank order), Phrases, SentenceRuns, Typing, GapText and SurroundingText as Core logic (drawing comes with the screen), Level30/32/40/50 generators; Kotlin tests ported; generators fixture now covers 30–50 with wrong words and a long passage. Uncompiled: all of ios/, these too. Check first: Gaps.inBankOrder (Foundation locale compare against Java's Collator) on the fixture, GapText's map mutating `next`.

### 2026-12-16 14:02
Done: iOS training session Core (left uncommitted by a cut-off run, finished): AskedTest, Answer, AnswerOption marks, TrainingPlan Session/Maker/restored/load, TestRecord, TrainingRun, TrainingProgress sums, TrainingResults, SavedTraining, TextsToLearn; Kotlin unit tests ported, device tests as sqlite tests. Review: textsToLearn reads stored text up front, so a passage not passed gets none. Uncompiled: all of ios/, these too (no Swift on the PC). Check first: overloaded Self.answer/test in SavedTraining maps.

### 2026-12-16 14:13
Done: iOS training screen levels 1–2: TrainingScreen + test page (options, AddressSheet, first words), TrainingProgress, AnswerOption, Leave/LevelSheet (rules in Core, tested), AppData plan/store via one queue in AppScreens; editor's Train opens it. Not done: swipe, levels 3–5 (next task); finish pops back. Review: rebuilt view kept stale page, fixed. Uncompiled: all of ios/, these too. Check first: Core.X qualified names (App types shadow Core's), clock_gettime_nsec_np, TestPage stack layout.

### 2026-12-16 14:36
Done: iOS training levels 3–5 UI: gaps drawn as text attachments (GapSpans, RingSpan) in a TextKit PromptText, bank with flying words, TypingField (unfit dots, hint letter), row of words, settle into the card, typed-only lines, Check; sideways swipe between tests; TrainingSwipe.settlesBeside in Core with its test. PromptText/GapSpans have no Kotlin twin (UIKit needs TextKit for positions). Uncompiled: all of ios/, these too. Check first: TypingField's TextKit 1 stack, NSTextAttachment baselines, pan vs scroll views.

### 2026-12-16 14:44
Done: split finish in two; this is Core: FinishSummary (load, of, milestoneOf, takeLevels), Streak, TrainedDays, Milestone, HomeSummary's streak only (home adds the rest), LocalDate.plusMonths; Kotlin tests ported, sqlite load tests. Milestone's step lists are streakDaySteps/streakMonthSteps (cases take the plain names). Review: load read every passage's text, now the session's only. Uncompiled: all of ios/, these too. Check first: shadowed nameOf/restGrewTo in FinishSummary.of, tuple sort in streakSteps.

### 2026-12-16 15:02
Done: iOS FinishScreen (cup, time, days in a row, milestone with Confetti + HappyVibration, level offer/risen cards settling, rows, Repeat, notifications ask), DaysInARow, MilestoneText, AppData.loadFinish/takeLevels, TrophyCup and TouchPoint in Core with tests; session end opens it, restore builds it. Not done: reminders not armed after a session (no iOS reminders yet). Ask shows only while iOS never asked. Uncompiled: all of ios/, these too. Check first: settleLevels' height constraint, PassageRow taps.

### 2026-12-16 15:40
Done: split iOS home in two; this is Core: HomeSummary whole with load (train modes, week, milestone, haptics), HomeTrainMode, HomeWeek, WeekTotals/DayTotal, HomePicture, Manger, TapEffect (+ sword's), Settings/Passages/Stats/Play icons, WeekBars and HomeScreen rules; Kotlin tests ported, sqlite load tests. Art converted from Kotlin by a Node script. Uncompiled: all of ios/, these too. Check first: Ease case `in` (.in usages), big [Layer?] literals' type-check time.

### 2026-12-16 15:33
Done: iOS home UI: HomeScreen (hand layout, picture shrinks first), HomeToolbar, WeekBars, TrainModeSheet, CelebrationLabel, TapArtworkView, TapTick; AppData.loadHome/chooseTrainMode; Entrance.grown and TapArtworkView.progressAt in Core with tests; welcome's Go home and onboarding's start (home, training) lead there; UI test. Stats/settings/day/report do nothing yet. Review: day names made per frame, fixed. Uncompiled: all of ios/, these too. Check first: sheet mask outside bounds, toolbar rise vs entrance transform.

### 2026-12-16 16:05
Done: iOS start: look (language, theme, size, default translation) read before the window shows; fresh start runs StartRoute (old folders, SelectedTag in Core) via AppData.findStart/findRoute; MoveMissedScreen, CopyMovedScreen, ActionColumn, ReportSheet (mailto, share-sheet fallback); try screens built, no settings button yet. Tests: StartRouteTest, SelectedTagTest. Uncompiled: all of ios/, these too. Check first: launch screen stays while the window waits; tuple Result in findStart.

### 2026-12-16 19:05
Mac set up with Fedir live (no commit): SSH as bbh-mac, macOS 15.8.4, Intel i3; Fedir put in Xcode 26.3 (App Store hides Xcode: 26.4+ needs macOS 26) and signed in; `bbh` simulator on iOS 26.3, boots headless, `mac.ps1 ping/sync/shot` work. First real compile: Core has 1 error, its tests ~50, the app fails from JoinSheet on, default lint ~40,000 (indent). New top task makes `mac.ps1 test` green, since the commit script now runs it. Left for Fedir: the runner.

### 2026-12-16 20:10
Done: `mac.ps1 test` green (lint, 1287 Core tests, app + UI tests build); app runs on the iOS 26.3 simulator, LaunchTest passes. ios/.swift-format + `mac.ps1 format` (all ios/ reformatted). Bank order by the passage's language (BankOrder, both apps): the JVM's en collator misordered Cyrillic, so fixtures never matched the phones. Found: Go to home does not stick, relaunch shows the welcome again (not checked against Android). Not done: screenshots of every screen (milestone). Friction: stats WIP from a cut session rides along.

### 2026-12-16 20:31
Done (Fedir live, two tasks): iOS stats Core: StatsSummary with PassageCount/StatsDays and load, StatsRecords, StatsRepeat, Heatmap (tone, weeks, pop), MonthDays layout, CalendarScreen/DayScreen stepping and saved state, SideTurn in Core, LocalDate.parse/dayOfWeek; Kotlin tests ported (AppTotals, DaySummary, MonthTotals, TrainedTime, ...) and sqlite load tests; 1373 Core tests green on the Mac. The cut first-look session's uncommitted UI fixes ride along. Uncompiled: nothing new.

### 2026-12-16 20:56
Done: iOS stats screens (StatsScreen, CalendarScreen with MonthPage/MonthDays, DayScreen with WeekStrip/DayOverview, TurnFrame drag, NoteDialog), home's stats and days open them, restored stack, level bar opens the list at that level; en + uk tours in screenshots; `mac.ps1 seed` fills the simulator with months of sample training. Found: Strings.format groups thousands app-wide (calendar "2 026", "1,000"), Android doesn't: needs its own task. Not ported: Android's SampleHistory. Uncompiled: nothing.

### 2026-12-16 21:40
Done (Fedir live: two tasks, one commit): iOS numbers ungrouped: Core TextFormat fills strings and picks plurals (CLDR en/uk), stringsdict dropped for "<name>.<form>" keys; stats/calendar checked in en + uk. iOS reports: ReportScreen from every bug, ReportQueue/ReportSender ported with tests, sent at start, on return, after a report. Not done: report form not run on the simulator (Fedir: save usage); task 2's rest split into four lines. Found: report intro says "Android versions" on iPhone. Uncompiled: nothing.

### 2026-12-16 21:20
Done: iOS online watch: OnlineEdge in Core (tests), OnlineWatch (NWPathMonitor, Network added to VISION's list) sends waiting reports and retries text and suggestion-text queues when the phone comes online, also at start; report intro names iOS (report_intro_iphone, the only Android wording the iPhone showed); ReportTour UI test. Account-email checkbox moved into the iOS account task (no iOS accounts yet). Not checked: going offline/online on the simulator. Uncompiled: nothing.

### 2026-12-16 21:55
Done: iOS settings screen (all groups, chips, swipe tag + new tag, language/theme relook keeping the stack, backup share and restore, developer puzzle, removes/Reset all, try rows with sample milestones), opened from home; SettingsTour UI test en+uk. Kit: dialogs rise above the keyboard, row ends keep their own width, chips centre and shrink. Reset all now runs the first start's work (Selected came back only on restart). Not done: sub-pages, reminder time, account chip (own tasks). Not run: restore, removals. Friction: lock held by a stopped session. Uncompiled: nothing.

### 2026-12-16 22:06
Done: iOS settings pages: TranslationDefault, Log (share with subject), TrainModes (Edit link beside the row: ListRow ends take no taps), TrainModeEditor (saves in order through a SerialQueue), Tags, Tag (row tap toggles); Core LogText, TagDetail, TagsPage, TrainModeEdit, TrainModesPage with Kotlin tests ported plus sqlite tests (1434 green); shared SettingsFrame; pages reload on view. SettingsPagesTour passes on the simulator. Found: fresh installs have no train mode on both platforms (built-in only from the old app). Uncompiled: nothing.

### 2026-12-16 22:30
Done (Fedir live, second task, no simulator run as he asked): iOS reminders. Core ReminderTimes, ReminderPlan (14 ahead, one a day on days not trained: iOS runs no code when one shows), ReminderTexts with tests; each text is picked by the time its reminder shows, so the night text only shows at night (tested). App: Reminders sets UNCalendar requests on start, return, session end and each settings change; ReminderTimeDialog; try-the-reminder row. Not run: notifications on the simulator. Uncompiled: nothing.

### 2026-12-16 22:35
Done: iOS accounts by email code: Core AccountClient/Form/Flows, Session(Store) sealed by TokenVault (Keychain P-256, ECIES), OldAppSession moves the Expo Keychain tokens on production builds only, then forgets them; settings chip, UserScreen (log out, delete), Reset all deletes the account first; report box with the account email. ActionColumn got keyboard room + backdrop. AccountTour ran signed out. Not run: code screen, signed-in screens (no test account). Found: Android loses name on refresh (deleteAccount), empty chip if userInfo fails. Uncompiled: nothing.

### 2026-12-16 22:59
Done: iOS share extension: Core share package (sanitize, stamp, parse, own text) with Kotlin tests ported; SharedLink bbh://share carries the text; ShareExtension target opens the app through the responder chain (extensions may not open links; Apple could stop it); SceneDelegate opens the editor. ShareTour (link + real share sheet) passes. Not done: universal links, asked (Android opens no web links). Found: editor translation chip says only "Change translation" to VoiceOver; extension version duplicated in pbxproj. Uncompiled: nothing.

### 2026-12-17 07:55
Done (Fedir live; schedules deleted at his ask): finished the cut-off sign-in session. [api] Apple provider: token checked by Apple's keys, issuer, bundle id, nonce hash; code traded for a grant, revoked on account delete; 15 failure tests. iOS: Apple button, Google by web sheet + PKCE (hidden until the iOS client id exists). Core 1583, AccountTour, api 486, Android green. Not run: a real Apple/Google sign-in (no keys yet; steps in docs/HANDOVER.md). Uncompiled: nothing.

### 2026-12-17 08:25
Done: iOS delivery. Workflows on the Mac runner (bbh-mac), push only: staging → iosRelease.sh (Core tests, archive with Play's build number and package.json version, upload) → TestFlight; production → also appStoreSubmit.mjs (waits for processing, version released by hand, en + uk What's new, submits), 9 tests; ITSAppUsesNonExemptEncryption false; listing draft, privacy table, screenshot plan in docs/store/APP_STORE.md. Not run: any of it on the runner (none yet). Uncompiled: nothing.

### 2026-12-17 08:50
Done (Fedir live): open-source tidy. Removed the Турконяк photo reader and its list (all done, held PC paths) and the done Google setup doc; diary-archive out of git (kept locally); .gitignore grouped with the RN part marked; readme rewritten for the public; FILEMAP lists what RN removal deletes and keeps; LAN address out of the diary; commit script now runs scripts/*.test.mjs. Asked: a LICENSE (none, so not legally reusable). Not done: bbh-api and bbh-shared not tidied. Uncompiled: nothing.
