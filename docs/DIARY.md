# DIARY — one entry per session

> Newest at the bottom. Each session reads the last 5 entries, never the whole file.
> Entry = a `### YYYY-MM-DD HH:MM` header line, then at most **600 characters**: the task,
> what was done, what was not, what was found out, and friction (AI mistakes, redos, round
> trips; "none" if clean). Over the limit = rewrite shorter. No task numbers.
> `scripts/commit-task.ps1` refuses to commit without today's entry, and moves entries older
> than 7 days to `diary-archive/week-of-<monday>.md`.

---

### 2026-12-08 00:10
Stats waits for Fedir, so Settings went first, split into four. Built the settings page: switches, chart and theme chips, swipe tag, language, About. Language and theme had never been applied; now read before the first frame, and a change rebuilds the activity. A relaunch kept the window and an old first-frame hold froze it on the splash; holds now drop on destroy. Review: the old-app move reloads the look. Cold start median 280 ms. Unit, lint green.

### 2026-12-08 00:30
Fedir's answer applied (stats approved, heatmap in order); DESIGNS and VISION updated, the stats task split in three. Built the first part: score counting up with "+N" rising in, top-level line, days card with heatmap popping in and calendar button, level bars growing, Time. Dropped per-week/test/session averages. Settings groups now share RowGroup. Review: an interrupted motion left the bars empty; fixed. Cold start 294 ms.

### 2026-12-08 02:26
Stats second part: Records card (best streak with its last day, passages mastered with the next verse step and a bar, longest training day, most levels in a day) and Recent level-ups (newest three, level dots, Today, Yesterday or date). StatsSummary carries records and today; TrainedDays.bestRun replaces best(). Strings en and uk. Tests added; lint and unit green. Emulator: records card light with empty data only; level-ups, dark, Ukrainian not seen. Launch 1176 ms on debug, not compared with 500 ms. Review: 3 nits, one fixed; two questions in QUESTION.md.

### 2026-12-08 02:37
Stats third part: "Worth repeating soon" lists passages whose last session slipped (newest first, slipped words under each) with "Repeat these N again", which trains them; a tap on a level bar opens the passage list at that level alone, stored filter kept. StatsRepeatTest 5 new; unit and lint green. Not seen on the emulator: needs seeded history. Review: 3 nits (TalkBack tap on a level, level range lost after process death, no cap on the repeat list, asked in QUESTION.md). Test whitelist gained stats/StatsRepeat.kt (guidance, no drawing).

### 2026-12-08 02:58
Day screen split into three tasks in PLAN.md; part one built: a Monday-to-Sunday week strip replaces the arrows (trained days filled, shown day ringed, a tap turns to any day, a swipe still to the nearest trained day), and "Day N in a row" sits under the date (uk «Днів поспіль»). DaySummary gains inARow and trainedWeek; two tests added. Unit tests and lint green; /code-review clean. Not seen on the emulator (adb and emulator not on PATH in this session) or the phone. Friction: the ring moves only once the day loads. Stats questions in QUESTION.md still open.

### 2026-12-08 03:20
Day screen part two built: one card with the day's score, time and verses, the records set that day (longest training, most levels in a day) and "Rose a level", in place of the four tiles; the sessions count goes. DaySummary gains records and rose; load and of take now, records are as of now. DayOverview.kt is new. Two tests added, two updated; lint and unit green; /code-review clean. Not seen on the emulator or phone (adb not run this session). New string uk «Піднявся на новий рівень» is my choice.

### 2026-12-08 03:40
Day screen part three built: sessions start with their part of the day ("Morning · 7:40 – 7:52", en and uk), each test shows its level and minutes, a slipped test says "Worth repeating soon", and one button at the bottom repeats the day's slipped passages (deleted ones left out, as on stats). Tests added; lint and unit green. Review: one finding (a deleted passage could be repeated), fixed. Not seen on emulator or phone: adb not run this session. Choices: parts morning 5–11, afternoon 12–16, evening 17–21, night 22–4; uk afternoon «День».

### 2026-12-08 03:58
Settings task split in three in PLAN.md; part one built: scripture text size stored (small, medium 19 sp as before, large 23 sp), and three "A" chips in the Training group with a new text-size icon, spoken as Small/Medium/Large. Strings en and uk. Lint and unit tests green (1061). Review: two nits, none changed. Not seen on emulator or phone: the size is not applied to any text yet (next task). Friction: unit tests failed with NoSuchMethodError on Settings after the new field; a clean rerun with the test cache removed fixed it, cause not found.

### 2026-12-08 04:05
Scripture size applied: scripture styles (passage card, training prompts and answers, typing field, finish screen, passage editor, suggestion card) scale by the stored size against medium, so their order holds; medium is unchanged. A size change rebuilds the app like language and theme. ScriptureSizeTest (4) added; lint and unit tests green. Review: no findings. Not seen on emulator or phone: adb not run this session. Friction: the first version put the scale in Theme, whose companion touches Android Typeface and broke JVM tests; the scale now lives on TextStyle.sizeSp(size).

### 2026-12-08 04:06
Translation for new passages built: a row in Passages shows the name (or Automatic) and opens a page with Automatic and the shipped translations, the chosen one checked; a tap stores it. The editor and onboarding start in it (ShippedTranslations.chosen, else by phone language). Key default-translation-id, en and uk strings, one unit test added. Lint and unit tests green; /code-review found one nit (icon doc comment), fixed. Not done: my own text is not in the list (decision); not seen on emulator or phone. Friction: gradle needs JAVA_HOME (jdk-21 in LOCALAPPDATA), not on PATH.

### 2026-12-08 04:24
Train modes split in three in PLAN.md; part one built: list of modes with passage counts, a check on the one a session starts with, a tap chooses it, "Add a mode" up to five, first in the Training group. TrainModesPage, TrainModesScreen, 7 tests. Lint and unit green. Review: double tap could add two modes, fixed; a !! in a test dropped; a duplicate line type left. Emulator: adding and choosing seen; five limit and Ukrainian not. Next: editor, then the rest.

### 2026-12-08 04:55
Train mode editor built: Edit on each row opens name (up to 20), turned on, session length (All or 5–19), translation (Any or a shipped one), Delete mode with confirmation (not for the built-in mode). Strings en and uk. Review found two races: saves on the 3-thread pool could land out of order or after a delete; reads, saves and deletes now go through SerialQueue. Long choice lists scroll. Tests and lint green; emulator checked. Not done: order, level, tags. Not fixed: a save per keystroke reloads the list.

### 2026-12-08 05:10
Train mode editor part two built: Order (the five list orders, shared now in PassageOrders.kt, used by the list too), Test at level (each passage's own, or Level 1–5), and two tag sections, "Passages with these tags" and "Leave out passages with these tags", chips that toggle; a tag is never in both. TrainModeEdit.Loaded carries the tags. Four new unit tests; lint and unit tests green. Review: one nit, stale tag ids in a mode have no chip to clear, not fixed. Not seen on emulator or phone: emulator not run this session.

### 2026-12-08 05:20
Developer mode split in three in PLAN.md; part one built: "Developer mode" row at the end of About. Turning it on asks a number puzzle (17 times the number, modulo 9999, as the old app); wrong answer says "nope..." and leaves it off. A Developer group appears only then, with Design preview. DeveloperPasswordTest added; lint and unit tests green; /code-review found nothing. Not done: the old 24-hour expiry (not ported, to ask). Not seen on emulator or phone. Friction: a trailing lambda bound to the new toggle parameter.

### 2026-12-08 05:30
Log task split in PLAN.md in two; part one built: app_log table (migration 7, kind EVENT or ERROR), LogStore keeps the newest 500 on each append, Storage.Parts.log, 3 device tests and a v7 migration test. Device suite 95/95 green on the emulator after two pre-existing fixes in StorageTest: the when lacked the scripture size and default translation keys, and the all-settings test used defaults for those two. Lint and assembleDebug green. Review: no findings. Not done: the logging calls and the log page. Not seen on the phone yet.

### 2026-12-08 05:50
Log task split in PLAN.md in two; part one built: a failed Storage.run work keeps an ERROR in app_log with tag "storage" and the exception's class name only (never its message, which can hold passage text). Storage.run's result is unchanged. One device test added; unit, lint and device suite (96/96) green on the emulator. Review: one nit (expected caught failures logged), checked and dropped, since those catches sit inside the work. Not done: feature logging calls, the log page. Not seen on the phone yet.

### 2026-12-08 05:55
Log task split in PLAN.md into four; part one built: Storage.logEvent(tag, message) and logError(tag, error) are public; logError keeps the class name only, as the storage failures do. One device test added; lint, unit tests and device suite (97/97) green on the emulator. Review: no findings. Not done: the feature logging calls (settings and passages, history, translations and training, the old-app move), the log page. Not seen on the phone yet.

### 2026-12-08 06:20
Settings and passages log through Storage: Storage.runFor(tag, work, onResult) keeps a failed work under the feature's tag; settings and passage calls use it, and the successful changes (settings, train modes, passages added, saved, changed) leave events. A passage deleted meanwhile logs no event. One device test added; lint, unit tests and device suite (98/98) green on the emulator. Review: one nit (a save that wrote nothing logged as saved), fixed. Not done: history, translations, training, the old-app move, the log page. Not seen on the phone yet; the install runs next.

### 2026-12-08 06:45
Log written on the phone for history, translations and training: training results log "test kept" / "step back kept" (history tag) and "session ended" (training tag) when stored; levels taken, the finish summary and the train mode choice log under training; text fetches log "text answered" under translations. Failed work keeps its error under each tag. One device test added; lint, unit tests, assemble and device suite (99/99) green on the emulator. Review (diff only): no findings. Not done: the log page. Not seen on the phone yet; the install runs next.

### 2026-12-08 06:55
Old-app move writes to the log through Storage's parts. A moved state keeps an event "old app data moved" (or the daily copy's line) under tag oldapp, after the move's transaction; a missed move keeps an error: "unreadable old state", or the thrown exception's class name. One device test added; unit tests, lint and device suite (100/100) green on the emulator. Review (diff only): no findings. Not done: the log page. Not seen on the phone yet; the install runs next.

### 2026-12-08 06:58
Log page built in Developer (log row above design preview): the entries newest first, errors in the attention color, Export through the share sheet as text with a version line, Clear. LogStore.clear, LogText (line and export, tested), en and uk strings. Unit, lint, assemble and device suite (101/101) green. Review: no findings. Not seen: the Developer group never shows, because the About "Developer mode" row is missing on the emulator in this build and in the previous HEAD build, so the page could not be opened. Fedir: check that row on the phone.

### 2026-12-08 07:20
Reminders task split in PLAN.md into three; part one built: ReminderTimes gives the usual time (hour and 5-minute slot most trained in over the last 30 days, ten minutes earlier, else 8:00) and the next reminder moment, never on a day already trained. TrainedDays gets contains. 9 new unit tests; full lint and unit suite (1101) green. Review: no findings. Not done: scheduling on the phone, the settings page. Not seen on the phone; the install runs next.

### 2026-12-08 07:45
Reminder alarm built: one inexact alarm (no exact-alarm permission) at ReminderPlan's next moment, set on start and after each finished session. It posts the old app's 13 title/body pairs (en, uk) on the Reminders channel; tap opens the app. Storage.forApp: one store per process. ReminderPlan 3/3 tests; lint and unit tests green. Review: 5 nits, none fixed (no permission ask yet, set time ignored, alarms lost on reboot, full history read, uk line wording). Not done: boot re-arm, settings page and permission, device check. Not seen on phone.

### 2026-12-08 07:50
Boot re-arm built: BootReceiver (BOOT_COMPLETED, RECEIVE_BOOT_COMPLETED) sets the reminder alarm again via Reminders.arm. Emulator check with dumpsys alarm: alarm present after launch, gone after adb reboot (before the fix), present again after reboot with no app launch (after the fix). Unit, lint and device suite (101/101) green. Review: no findings. Not done: settings page and permission, phone check. Friction: no automated alarm check exists, the device suite cannot read alarms; the receiver runs about 10 s after boot on the emulator.

### 2026-12-08 08:10
Reminders settings task split in PLAN.md into two. Part one: Settings gets reminderTime (default 8:00, stored as "HH:mm" under reminder-time). ReminderPlan takes the settings: with the usual time off the set time is used, and a trained day is still skipped. 3 new unit tests. Lint, unit tests and the device suite (emulator) green. Review: no findings. Not done: the Reminders group, the time picker and the notification permission (next task). Not seen on the phone; no phone was connected.

### 2026-12-08 08:30
Reminders group in settings, after Training: Turn on notifications (asks the notification permission when turned on), Find a good time automatically, and Reminder time (dimmed while automatic; opens the system time picker, 24-hour). Settings changes re-arm the alarm. Strings en and uk, bell icon. Lint, unit tests and device suite (101/101) green; checked on the emulator. Review: 4 findings, none fixed. Biggest: reminders default on, so a new install never asks for the permission (question added). Not done: default and refused-permission handling, the time picker's look. Not seen on the phone.

### 2026-12-08 08:45
Shared text recognition in Kotlin, package share: sanitizeSharedText, takeSharedTranslation (stamp, aliases, foreign codes) and parseSharedPassage, ported from the TS suites (55 tests). The JS whitespace class moved to address/JsSpace.kt for both. Lint and unit suite (1162) green. Review: 2 nits, both fixed. Not done: the share intent and the add-passage flow (split into its own line in PLAN.md). Not seen on the phone; the install runs next.

### 2026-12-08 09:00
Share intent built: a plain-text share opens the passage editor with the address and verse read by the Kotlin parse, offline. Manifest SEND filter, MainActivity singleTop with onNewIntent; sharedOwnText keeps the verse as own text except for ESV (unit-tested). Unit suite 1166 green, lint green. Emulator: "John 3:16 ESV" and "Лк 2:22" (Турконяк, verse kept as own text) both reached the editor. Not done: "Ін 3:16" was not recognized, not checked further. Review: 2 nits, not changed (ESV drops a verse with no reference; no length cap). Not seen on the phone yet.

### 2026-12-08 08:52
Backup split into five tasks; the first is done: a copy of the database is kept before a migration of an existing one (VACUUM INTO, renamed into place), and a failed copy stops the migration. 3 device tests added; device suite 104/104, lint and unit tests green. Review: 3 findings, not fixed: a full disk at upgrade blocks the app on every open (needs a decision); the copy doubles storage until the next migration; settings line lacked the waits-for-Fedir marker (fixed). Installed on the phone before the commit; the install script worked (0.3.30).

### 2026-12-08 09:30
Backup export: a copy of the database at its current version (VACUUM INTO, shared with the pre-migration snapshot) in the cache as bible-by-heart-backup.db. BackupProvider serves that name read-only, not exported; BackupShare builds the share intent with a read grant. Device tests: reads back at the current version with its passage; a later backup replaces it; other names and writes refused. Device suite 109/109, lint and unit tests green. Review: no findings. Not done: the button that opens the share sheet (waits for Fedir). Not seen on the phone yet.

### 2026-12-08 09:19
Backup restore in Storage.restore: the file is copied, its sqlite header checked, migrated as a copy and quick_check-ed; only then the state is swapped, the old one kept beside it. A damaged live database does not block it. Device tests: a current-version backup replaces the state; a version-1 backup migrates through later migrations; newer, non-database and empty files are refused, state untouched. Device 114/114, lint and unit green. Review: 2 findings, 1 fixed; open: a crash journal is deleted before a rename that can fail. Not done: picker and button (waits for Fedir). Phone not checked.
### 2026-12-08 09:45
Backup import: an old-app backup (envelope or bare state, any version) is converted by OldStateConverter into a new database beside the live one; the state is replaced only when every record reads back. Storage.replaceState generalizes restore; the move is marked done so the old file is not moved over it. Device tests: envelope replaces state, older version converts, bad input leaves state as it was. Device 118/118, lint, unit green. Review: 2 nits, doc fixed; import resets device flags (copy note), left open. Not done: picker and button (waits for Fedir). Phone not checked.

### 2026-12-08 10:05
Accounts 1: TokenVault seals the session with an AES-GCM Keystore key; SessionStore keeps it in the device table, no migration. AccountClient: register, login (saves the session), refresh, password reset request and confirm; Done, Refused or Unavailable. Unit tests, device 120/120 (sealed round trip), lint green. Logout is not in this step: its server call takes the whole user record. Review: 2 nits, not fixed (concurrent refresh; transient Keystore error reads as signed out). Plan answers applied. No UI yet.

### 2026-12-08 09:35
Fedir's ESV answer applied: hand-typed ESV verses are flagged and count toward the same 500-verse limit as fetched text; VISION's text sources row updated. No code yet: the ESV work is split into four lines in PLAN (flag, limit, share, and this doc line). Docs only, no tests run. Open: sync of a flagged own ESV verse is not decided; the new line says sync still carries no fetched text. Phone install runs at the end.

### 2026-12-08 09:56
Tidy-up asked by Fedir. Removed: DesignPreview with its strings and ids, PlaceholderScreen (never built; its Action moved to ui/Action.kt), ClockIcon (unused), the grey picture placeholder in the passage editor. Added a Try group to developer settings: home and finish celebrations cycling five sample milestones, welcome, both old-data notes (inert, own kinds), reminder notification. Unit, lint, device 120/120 green; each try checked on the emulator. Review: 4 nits, 3 fixed. Welcome and old-data notes still show grey placeholders, by DESIGNS.

### 2026-12-08 10:30
ESV own text, all three lines as Fedir asked. Passages get an own_text flag (migration 8). A typed ESV verse is kept as own text within the 500-verse limit, counted with fetched text. A shared ESV verse goes to the editor with its text. Review: the editor saved fetched ESV text as own; fixed. Unit, lint and device 121/121 green. Not done: the emulator check of a shared "John 3:16 ESV" showed an empty address picker, not the editor. Open: a typed verse over the limit is dropped silently; sync of flagged text undecided.

### 2026-12-08 11:10
Backup group in settings: Save backup (copy, share sheet) and Restore a backup (picker, confirm, then database or old-app file; app rebuilt). en + uk. Build, lint, unit tests green; backup device test green on emulator. Review: 2 findings, cache copy now deleted; picker result lost if app is killed while picker is open (not fixed). Not done: restore not tried on phone or with a real old file; date last saved not shown.

### 2026-12-08 10:45
Accounts 2: sign-in and register screens, reached from a new Account group in settings (Sign in ›). Sign-in takes an email or user name and a password; register checks the old app's rules. Errors are guidance per status, never counts. The session is kept before Done. en + uk strings. Rules unit-tested; build, lint, unit tests green. Emulator: both forms checked for look and enabled state, no live call. Not done: a real sign-in or registration, sign-out (Accounts 4). Review: no findings.

### 2026-12-08 10:58
Accounts 3: password reset. "Forgot your password?" on sign-in opens a request screen (email, Send the link, then "I have the link") and a confirm screen (code or whole link from the email, new password under the register rules, Change password). en + uk. Unit tests and the full suite (1186) green, lint green. Emulator: request screen checked for look and enabled state, no live call. Review: 1 nit, fixed. Not done: confirm screen not seen on the emulator. Open: should the email link open the app (QUESTION.md); Accounts 4 now waits on the delete-account question. Not seen on the phone yet.

### 2026-12-08 11:09
Reminders, both tasks. Permission: after a finished session, a card with the reason and Allow / Later; the system dialog comes only after Allow; the answer is kept once in the device table. The settings toggle no longer asks. Time: our own 24-hour picker (hour chips, minutes in fives) replaces the system dialog. en + uk. Build, lint and 1186 unit tests green; installed on the Pixel. Not done: emulator look check, a test for the new flag, picker look not yet approved. Found: a permanently denied permission gives no feedback.

### 2026-12-08 11:40
Password reset link: the email's Confirm button (en + uk) links to https biblebyheart.app, staging too; the app opens on the New password form with the code filled in (App Link in the manifest, reset link parsed and unit-tested). Accounts 4 is too big and waits: QUESTION.md asks how sign-out and delete reach the server (both need the whole user record), the signed-in settings look, the images to copy, and the Stats tap animation. Unit and lint green, API user tests 20/20, tsc green; review: none. Not on the emulator. Installed on the Pixel. Found: the email href lacked https; fixed.

### 2026-12-08 12:10
Stats dates: records and level-up dates show the year when it is not this year ("14 November 2025"), through dayLabel with a unit test. Unit tests and lint green. Review: no findings. Friction: the queue's top task was Accounts 4, which waits, so it moved below; the Stats line was split into done (dates), worth-repeating (open) and illustrations (waits for the animation answer). Not seen on the phone yet.

### 2026-12-08 12:30
Stats worth repeating: the 10 weakest passages, not all. Weakest = largest share of its words that slipped in the last session; latest first among equal shares. The repeat button trains those 10; label "Repeat the N weakest" (plural, en and uk forms as stats_repeat_weakest). Finish and day screens unchanged. Tests: 2 new in StatsRepeatTest (weakest first, ten cap), 7/7 green; full unit tests, lint and assembleDebug green. Review: no findings. Not done: not seen on the phone yet. Friction: JAVA_HOME unset in the shell, set to the portable JDK 21 for the run.

### 2026-12-08 12:00
Home pictures, first part: Sword and Manger take the tap-effect data from home-artwork/kotlin (TapEffect.kt added, tapEffect functions, darker outline tones on Manger's colored art). No screen change; the Compose player was not ported. TapEffectTest (7) and MangerTest green; lint and assembleDebug green. Review: 3 nits, all fixed (unused surfaceColor parameter in both, an iOS mention in a doc). Not done: the View-based player and the haptic tick (next line in PLAN.md). Accounts 4 still waits for the signed-in settings answer. Not seen on the phone yet.

### 2026-12-08 12:20
Stats tap: Sword and Manger play their tap effect on a View-based player (TapArtworkView); ArtworkPainter is shared with ArtworkView. One haptic tick (TapTick) unless haptics are off. Unit tests for the progress math and the still picture; unit, lint, assembleDebug green. Review: none. Not done: emulator frame timings (still in onboarding); the phone check was inconclusive, blind taps and back presses moved the phone through Stats, Passages and a Settings dialog, left open. Accounts 4 was started by mistake; its draft is in C:\Users\fedir\bbh-accounts-4-draft. Installed on the Pixel.

### 2026-12-08 12:25
Stats tap measured on the emulator with the benchmark build, past onboarding. Manger tapped 3 times, 3 s windows: 91-98 frames drawn, 15-19% janky, median 25-26 ms, 99th 65-69 ms. Idle home draws no frames. Settings app, 3 rounds of swipes: 20-30% janky. Over the 16 ms budget on the emulator; no before-build baseline. Not done: phone check (Fedir), before/after. Friction: the benchmark build has its own data, so onboarding again; a stray tap opened a training screen.

### 2026-12-08 12:45
Login and register look and Accounts 4 were both asked for in the session, and neither was started in code. Fedir's answer for the look is in QUESTION.md's history and PLAN now carries it. Accounts 4 needs a decision on how sign-out and delete reach the server (the endpoints take the whole user record and trust its userRights, a security gap for delete); the signed-in look is not in DESIGNS. Draft folder C:\Users\fedir\bbh-accounts-4-draft was deleted on Fedir's request. Plan edits are uncommitted: the commit script would take the login line, so it was not run. Not seen on the phone.

### 2026-12-08 12:50
Login look: a vector backdrop (accent stripe top left, surface bands), an icon at the start of each field (envelope, person, lock) and the register-to-sign-in link under its button; strings unchanged. Icons and backdrop have unit tests; lint, unit and assembleDebug green. Review: none. Checked on the emulator: sign-in only, the stripe was moved up off the title. Not done: social buttons and the agreement toggle (QUESTION.md asks). Friction: QUESTION.md was gone when the session started, so a new one was written; a Kotlin override of a deprecated framework method needed a suppression.

### 2026-12-08 13:30
Fedir: fields centered lower; register has the agreement switch (links open the pages). Accounts 4 built: a user button under the title opens a user screen with log out and delete (account only, or with phone data); the sync spot is hidden. API remove and logout act on the access token's own account; 237 API tests green. App lint, unit and assembleDebug green; sign-in and register checked on the emulator. Not checked: signed-in screens and deletes against the server (no test account). Friction: a string escape broke the resource build; the phone-data wipe is untested on a phone.

### 2026-12-08 13:20
Production release workflow: submitProductionToPlayMarket.yml now builds the native app like staging (JDK 21, lint and unit tests, upload script tests, signed bundleRelease) and releases on the Play production track. The Expo/EAS jobs for Android and iOS are gone. YAML parses; playUpload tests 3/3 green. Review: none (workflow only). Not done: the workflow was not run; the production secrets are untested. Friction: none. Installed on the Pixel.

### 2026-12-08 14:00
Turkonyak photo tool: scripts/turkonyakPhotos.mjs crops the two columns, OCRs them (Tesseract ukr), finds passages by trigram matching against ukr-turk.json and diffs the words. All 203 photos ran: 165 got passages, 38 none (poor OCR). Output: scripts/turkonyak-photos.json, native/build/turkonyak/photo-diffs.json, mostly OCR noise. Review: one nit, no change. Not done: no difference checked on the photos; the 38 unmatched need reading by eye. Friction: binarising did not help the OCR.

### 2026-12-08 14:40
Turkonyak photos 1-3 done. Split the 1-25 task into five 5-photo tasks. Photo 1 (Exodus 19:19-20:24) now has the paper wording in ukr-turk.json; 20:25 continues off the photo, left as it was. Photos 2-3 are Leviticus, nothing to change. Photos 4-5 not checked: the photo mapping in turkonyak-photos.json looks wrong (photo 4 shows Deuteronomy 30:13-31:16, photo 5 Joshua 1:1-12), question in QUESTION.md. Friction: the OCR diff list is mostly noise; each verse had to be read off the crop. Commit script not yet run.

### 2026-12-08 14:25
Photos 6-10 task split: photo 6 is 1 Samuel 15:21-16:21 (paper wording differs from ukr-turk.json in whole verses; 16:9 under a thumb; chapters 15 and 16 not whole on it), photos 7-10 below. No verse edited yet, nothing marked done. Plan edit uncommitted, commit script not run (it would delete the photo 6 line as done). Friction: the photo's mapping in turkonyak-photos.json is wrong again; the chapter-level rule cannot be met from one photo.

### 2026-12-08 14:35
Photo 6: 1 Samuel 15:21-16:8 now read as the paper, 20 verses in ukr-turk.json, checked on the photo. 15:33-35 and 16:9-21 are cut or hidden there, left as they were. The remembered part for 16:7 changed from «Бог дивиться на серце» to «Господь дивиться на серце» to stay whole words of the paper text; the parts test caught it. Bundle rerun; API tests 237 green, native lint and unit tests green. Not done: photo 6 not marked done (15:1-20 and 16:22-23 are on other photos). Photos 4-5 question has no Answer: line, so it still waits. Not checked on the phone yet.

### 2026-12-08 14:50
Turkonyak photos 7-10 (scheduled run): read the four photos. 7 = 2 Sam 22:8-49, 8 = 1 Kings 2:42-3:21, 9 = 2 Chr 15:15-17:2, 10 = Neh 8:7-9:9. No whole chapter on any of them, so the chapter rule cannot be met; no verse compared or edited. Task moved below photos 11-15 with the waits marker; question added to QUESTION.md (relax to visible verses, recommended). No commit: the script would delete the photos 11-15 line. Friction: the photo map again names passages that are not on the photo.

### 2026-12-08 23:13
All 203 Turkonyak photos done in one long session: photos 4-167 every visible verse, 168-203 only suggested verses (Fedir's rule). ukr-turk.json follows the paper; 84 suggested passages are on no photo, asked in QUESTION.md. Rebundled texts broke 80 ukr-turk remembered parts; rewrote them from the new wording. One API test expected the old Psalm 94 title. Review fixed 5 turkonyakPage.mjs findings. API 237 and native lint/unit green. Friction: OCR unusable, everything read by eye; the usage limit cut the session once.

### 2026-12-08 23:59
Fedir's feedback file turned into eight plan tasks at the top plus three for after release. Done the first: password reset. The emailed form posted to `/confirmPasswordReset` (404); it now posts to the API path, and every outcome is a honey page (en + uk), text in the middle, input and button low. The link lives one hour, matching every text (was 12 h). Tests now send the form as a browser does. Not checked: dark mode (preview renders light only). Friction: CRLF/LF mix in bbh-api edits.

### 2026-12-09 00:05
Settings: scroll kept through the rebuild after a language or theme change; one sign-in row, at the top; «Журнал» is «Лог»; text size scales all text, label now «Text size». Not done: other screens' scroll (new plan line). Review: 2 nits fixed; a Large-text layout check is not done, nothing run on the emulator; no unit test for the scroll. Lint, 1209 unit tests and the debug build are green. Friction: the scroll fix was checked by reading only.

### 2026-12-09 00:20
Log, train modes, a train mode's editor and the translation default keep their scroll position when theme or language changes; settings uses the same helper now (ScrollPosition). Not done: stats, passage filter, calendar and day, training, finish, onboarding, address picker, report, passage editor (new plan line). Unit test for the saved-position rule added; lint, 1212 unit tests and the debug build green. Review: no findings. Friction: the scroll was checked by reading only, nothing run on the emulator or phone yet.

### 2026-12-09 00:35
Scroll position kept on stats, passage filter, calendar and its day, finish, report and passage editor, via the ScrollPosition helper; AppScreens passes the saved position on rebuild. Training has no page scroll, onboarding already has per-page scroll ids, the address picker does not scroll: QUESTION.md asks, that line waits. Lint and unit tests green. Review: no findings. Not run on the emulator or phone, checked by reading only; no unit test for the new wiring.

### 2026-12-09 00:27
Scroll position on onboarding and the suggestions: the page in sight keeps its scroll through a theme or language change; it is applied once its cards are built. Training keeps none: it re-centres the open gap when it is built from its saved state. The address picker does not scroll. Lint and unit tests green. Not run on the emulator or phone; checked by reading only; no unit test for the new wiring. Friction: none.

### 2026-12-09 00:40
Tags task split in four. Done by reading: a tag comes off a passage in the editor already (× on a chosen chip, Take off), TagChoice tests cover it, no change. Waits for Fedir, questions in QUESTION.md: «+ New tag» in the left swipe menu (the list swipe or the settings row), the default tag «Selected» (built-in as swipe default, or only for new passages), the add-passage button size (screenshot not made yet). Join passages marked waiting too (which passage's text and history survive). No code changed. Friction: the old app has no default tag, so the spec is new; emulator not run.

### 2026-12-09 00:52
Report form: the email switches are gone. An optional email field («email (optional)») always shows; with a signed-in account a checkbox, unticked by default, replies to the account's email instead. Not done: the wolf picture's size (plan line waits: the plan says half the screen, the size rule says about 187 dp). Unit tests (1212) and lint green, debug build made. Review: one nit, not fixed (an account email the API refuses makes Send do nothing). Friction: the account path has no unit test (it needs views); not checked on the phone yet.

### 2026-12-09 01:10
Tags, all three (live request): settings swipe row gets «+ New tag» (name dialog; a saved tag of that name is reused). «Selected» is built in, made once on first start and set as the swipe tag where none is. Add button is a round gradient button in the bottom corner. Lint, unit tests, debug build green. Not done: no emulator or phone run; SelectedTag has no device test. Review: 6 nits, 1 fixed, 5 left (blank name silent, failed save silent, reload may drop a queued change, Selected on missed move). Friction: bbh-api has an uncommitted yarn.lock deletion, so the commit waits (QUESTION.md).

### 2026-12-09 01:21
Tags, committed with the existing changes as Fedir answered: «+ New tag» in the settings swipe row (a saved tag of that name is reused), a built-in «Selected» made on first start and set as swipe tag where none is, a round add button in the bottom corner. Review at low effort: no findings. Lint green; unit tests were up to date. Not run on the emulator or phone. bbh-api data/test.db goes in this commit as Fedir said. Friction: none.

### 2026-12-09 01:30
Tags (live request, Fedir rightly called the earlier read-only check a miss): the passage editor now offers only tags some live passage carries, so a tag no passage uses drops out of its list. The tag stays saved (typing its name reuses it; it can stay the swipe tag). One unit test. Lint, unit tests, debug build green; review low: no findings. Friction: the earlier session read "remove tags" as taking a tag off one passage.

### 2026-12-09 01:36
Tags management: a tag has its own screen from settings (Tags row), with a round + or − on each passage, the train modes that include or leave out the tag shown and linked (they open), and the filter keeps tags as chips with the archive and no-tags as rows. Pure logic tested (tag list, tag detail, order, modes). Lint, 1225 unit tests and the debug build green. Review (low): no findings. Friction: none; not run on the emulator.

### 2026-12-09 02:20
Tags (live, Fedir frustrated by two narrow fixes): one rule in LiveTags, a tag shows only while a live passage carries it or it is the swipe tag; used by the editor, swipe choice, tags page, mode editor. Hidden tags stay stored (no tombstone: future sync). Mode counts on home and the modes page now skip archived passages like the session. CLAUDE.md: fix the idea not the screen; short report first. 1227 tests, lint green, review: none. Not run on emulator. Friction: JAVA_HOME unset in bash.

### 2026-12-09 02:45
Audit (live, Fedir): looked for one concept shown differently on different screens. Fixed: tags page and tag screen now re-read on return (were stale); swipe tag choice reads fresh. Found, planned: old-app named translations break the passage editor (blank chip, English book names) and show a raw id in the mode editor; passage list stale after training. Docs trimmed 41 KB to 22 KB per session; VISION has a rules-everywhere list. Lint, 1227 tests green; review none. Not run on emulator.

### 2026-12-09 02:10
Named translations: one TranslationNames rule (name, book-name language, typed text) for the passage editor and train mode editor; both read named translations first. Done: 5 unit tests, unit tests and debug build green, 121 device tests on the emulator. Not done: emulator check with a moved old backup (next line). Review: 2 unfixed (failed named read falls back to fetched text; picker moves named passage to default, pre-existing, in QUESTION.md). Lint not run.

### 2026-12-09 02:30
Old app's named translations, emulator check, no code change. Restored an old backup with the named translation «Моя». Screenshots: passage list and editor show the «Моя» chip, «Буття 1:1», the typed text; edit and save keep it; the train mode editor shows «Моя», not the id. Nothing to fix. Answer 1 (address picker) added to PLAN. Not done: feedback.md, Fedir's loose notes, not in PLAN. Friction: the Files picker needs a search.

### 2026-12-09 03:05
Address picker for a named translation: the picker lists named translations after the shipped ones and opens at the one it was given; a named passage is no longer moved to the default. A new passage in a named translation opens typed, chip shown. A failed named read keeps the translation. Tests: AppScreensTest regression (fails without the fix), PickerTranslationsTest; unit, lint, debug green. Emulator: editor and new passage keep Моя, row order checked. Review low: 1 fixed. Not done: onboarding, suggestions and the training sheet do not offer named translations.

### 2026-12-09 03:30
Passage list reads its passages again each time it comes into view, keeping filter, search, order and swipes not yet stored; a change not yet stored is made again on a fresh read (PassageList.refreshed, 5 unit tests). Emulator: archive in the editor, save, back: the list hides it at once. Lint, unit tests green. Review: 1 nit, not fixed. Not done: training from the editor then back, not driven. Friction: back from the editor asks to discard unsaved changes.


### 2026-12-09 03:40
Suggestions top task split into three lines; the Ukrainian start is done. Done: a Ukrainian phone (emulator set to Ukrainian first) starts on Турконяк with Ukrainian book names; the code already did it, so no code change. Not done: topic names (a question for Fedir in QUESTION.md, waits); overlapping passages. Found: topic titles follow the interface language, not the translation. Review: docs only, none. Friction: Fedir's phone is it-IT, not Ukrainian; the emulator needed the Settings screen to set the language. Installed the debug build on the phone.

### 2026-12-09 07:55
Done: the report screen's wolf takes half the screen height (setPicture takes the height). Overlapping suggestions: 53 dataset pairs share verses; the rule needs Fedir (QUESTION.md), so the task waits below the wolf. Unit, lint, debug build, 122 device tests green; emulator report screen checked. Review: none. Not done: the drawing is width-limited, about 630 px tall in the 1200 px place; Fedir may want it bigger.

### 2026-12-09 08:30
Done: a suggestion sharing verses with a saved or chosen passage leaves the picker, topics and Bible order (Address.sharesVerseWith, PassagePicker.applyChoices). Six JVM tests; unit, lint, debug green. Emulator: picker opens, choosing John 3:16 works; the overlap removal was not seen on screen. Not done: dataset cleanup (51 shorter overlapping passages, John 3:16 among them, stay in suggestions.json); asked in QUESTION.md. Topic-name question answered. Review low: none. Friction: picker test expected lists ignoring the overlap.

### 2026-12-09 08:20
Done (unattended): topic names follow the translation's language, one function SuggestionTheme.titleIn (English for English books, Ukrainian otherwise). Emulator: Турконяк shows «ОСНОВИ ВІРИ», ESV shows «FOUNDATIONS OF FAITH», interface English. Device test (123 green), unit, lint green; review: none. Not done: Synodal topic names are Ukrainian by my choice, asked in QUESTION.md. Dataset overlap question still waits. Friction: none.

### 2026-12-09 08:45
Done (unattended): sign-in names the wait only on a 429 (AccountForm.signInRefusal); the 401 text lost the wait line; register fields carry autofill hints. Unit, lint, 124 device tests green; review: none. Not done: emulator look at the sign-in notice (not reached). Found: bbh-api's login route has no rate limit, so no 429 comes today. Not confirmed: no code prefills the register form; the autofill hints are a guess, unchecked with a password manager. Friction: none.

### 2026-12-09 09:05
Done (unattended): nothing built; queue blocked again. Top plan tasks wait for answers; MILESTONE 0.4.0 waits behind them. Feedback: no item clear. Dev mode levels: the level sheet opens all levels on debug builds only (FLAG_DEBUGGABLE), not via the Developer mode switch. Two questions added to QUESTION.md (dev mode levels, password reset and placeholder pictures). Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: none.

### 2026-12-09 08:50
Done (unattended): nothing built; queue blocked. 0.4.0 not on production (prod is 0.1.0). Top task "home's summary line" has an undecided comparison ("compared with something"); greeting text is undecided. Both marked waiting; three questions in QUESTION.md (longest-training compare, feedback vs DESIGNS milestones, greeting text). Feedback items left: conflict with DESIGNS and look choices. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: the top task's wording did not settle its rule.

### 2026-12-09 09:20
Done (unattended): nothing built; queue blocked. 0.4.0 still not on production (prod is 0.1.0). Top three tasks and the 0.4.0 milestone wait for answers. Feedback: no item clear. Dev options "reset the state" and the finish-screen time format are unclear, so two questions added to QUESTION.md. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: the feedback file has no rule for what to ask when a reset is unclear.

### 2026-12-09 09:45
Done (unattended): bbh-api stops tracking data/test.db (git rm --cached), its .gitignore exception is gone, data/.gitkeep keeps the folder. Tests create the db on demand: 240 tests in 16 suites green with the file absent; lint green. Plan: the task moved to the top, above the three waiting lines (the commit script takes the first task line). Not done: "no test opens a socket" unchanged: jest.setup mocks SMTP and fetch, supertest binds a local port. Review: diff read by hand, code-review skill not run.

### 2026-12-09 09:50
Done (unattended): nothing built; queue blocked. 0.4.0 still not on production (prod is 0.1.0). Top three tasks wait for answers; the 0.4.0 milestone sits behind them, as "learning works end to end" comes first. Feedback: the day-screen swipe is a motion choice (the screen switches at once today, DayScreen.step), so one question added to QUESTION.md. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: VISION says motion follows the finger, but not how the day screen should move.

### 2026-12-09 10:04
Done (unattended): nothing built; queue blocked, as at 09:50. 0.4.0 still not on production (prod is 0.1.0). Top three tasks wait for answers; the 0.4.0 milestone waits behind them, since it needs their parity work. Feedback: all seven items still have an open question in QUESTION.md, none clear. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: the queue rules have no case for a milestone that depends on waiting tasks; read as blocked.

### 2026-12-09 10:34
Done (unattended): nothing built; queue blocked, as at 10:04. 0.4.0 still not on production (prod is 0.1.0). Top three tasks and the 0.4.0 milestone still wait for answers; no QUESTION.md answer is in place; feedback items all have open questions. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: same as 10:04; the scheduled rule for a milestone behind waiting tasks is still unanswered.

### 2026-12-09 11:03
Done (unattended): nothing built; queue blocked, as at 10:34. 0.4.0 still not on production (prod is 0.1.0). Top three tasks wait for answers; the 0.4.0 milestone waits behind them. The seven feedback items all have open questions in QUESTION.md. No RUNNING lock was left, none created. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: the same unanswered milestone rule.

### 2026-12-09 11:49
Done (unattended): nothing built; queue blocked, as at 11:03. No "Answer:" line in QUESTION.md, so nothing applied. Prod is still 0.1.0. Top task "Suggestions" and the next two wait; the MILESTONE 0.4.0 line is unmarked but has an open question (now or after the three tasks), so it is not clear. All seven feedback items have open questions. No RUNNING left by another session. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: the same unanswered milestone question.

### 2026-12-09 12:04
Done (unattended): nothing built; queue blocked, as at 11:49. Prod is still 0.1.0. Top task "Suggestions" and the greeting and home-summary lines wait; the 0.4.0 milestone has an open question in QUESTION.md; all seven feedback items have open questions. No "Answer:" line, so nothing applied. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: the same unanswered milestone question.

### 2026-12-09 12:19
Done (unattended): nothing built; queue blocked, as at 12:04. Prod is still 0.1.0, so the 0.4.0 rules do not apply yet. Top task "Suggestions" and the greeting and home-summary lines wait for Fedir; MILESTONE 0.4.0 has an open question in QUESTION.md; all seven feedback items have open questions. No "Answer:" line, so nothing applied. No other session was running: no repo file changed in 15 minutes except this diary. Not done: all tasks. Commit: none, docs edits left uncommitted for Fedir. Friction: the same unanswered milestone question.

### 2026-12-09 13:20
Done (unattended): "Suggestions" closed with no code: Fedir answered 1 (dataset unchanged). The picker rule is in 4b11790; AddressOverlapTest and PassagePickerTest green. Answers applied: home summary unmarked; milestone line in the plan; VISION sections 4 and 7 (durations, whole-number milestones, little-content screens). Feedback items decided. Greeting question asked again: its text has "..." lines. Not done: greeting, home summary, feedback items. Review: docs only, code-review not run. Friction: greeting answer unfinished.

### 2026-12-09 14:10
Done (unattended, partial): home's summary line task. The milestone celebration is now CelebrationLabel (bold line, cup from FinishCup, tap still bursts confetti) instead of a secondary Button. Test: a first training however long is no record; the record rule already needed a comparison. Unit tests and lint green. Emulator: the app opened on Welcome (no seeded data), so the label was not seen on home. Not done: visual check, /code-review, commit. Commit blocked by QUESTION.md: uncommitted greeting edits would be swept into it by git add -A. Friction: the summary "best:" is a day comparison, not the longest-training record; read the rule as the record only.

### 2026-12-09 14:05
Done (unattended, partial): no commit. Lint and unit tests green on the uncommitted tree (`lintDebug testDebugUnitTest`). Emulator: debug build installed and launched; it opens on Welcome with no data, so home and its milestone label were not reached and not seen. Not done: home visual check, /code-review, commit. Commit still blocked: QUESTION.md "Commit with the greeting edits?" has no Answer. No phone on adb, only the emulator, so no phone install. Friction: a milestone needs data, and fresh emulator data does not reach one without an onboarding run.

### 2026-12-09 14:50
Done (unattended, partial): home summary label. Lint and unit tests green (lintDebug testDebugUnitTest). /code-review medium: one nit, the MILESTONE KDoc sat on the wrong constant in TextStyle; fixed. Not done: emulator look at the label (fresh emulator data does not reach a milestone), commit, phone install (no Pixel on adb, only emulator-5554). Commit blocked: QUESTION.md "Commit with the greeting edits?" has no Answer, and commit-task.ps1 would sweep the greeting WIP into the home commit. Friction: the same unanswered commit question.

### 2026-12-09 15:04
Done (unattended, partial): nothing new built; queue blocked by the same open question. No repo file changed in the last 15 minutes, so the lock was free. Home summary label: lint and unit tests green as at 14:50; emulator still on Welcome, label not seen on home. Not done: emulator look, commit, phone install (adb shows only emulator-5554, no Pixel). Commit: none; "Commit with the greeting edits?" has no Answer, and commit-task.ps1 would sweep the greeting edits into the home commit. Friction: the fourth session with the same blocked commit.

### 2026-12-09 15:20
Done (unattended, partial): nothing new built. Top task "home summary line" is uncommitted from 14:10-14:50 work; testDebugUnitTest green on the current tree. Greeting line reworded by Fedir in PLAN. Not done: emulator look (fresh data never reaches a milestone), commit, phone install (no adb on PATH, no Pixel seen). Commit: none; QUESTION.md "Commit with the greeting edits?" has no Answer, and commit-task.ps1 would sweep the greeting edits into the home commit. Friction: fifth session blocked by that question.

### 2026-12-09 15:55
Done (unattended, partial): home summary label, unchanged since 14:50. lintDebug and testDebugUnitTest green on the current tree. Not done: emulator look (it is on Welcome with no data; a milestone needs a training run), /code-review this session (14:50 review stands), commit, phone install (adb sees only emulator-5554, no Pixel). Commit not run: commit-task.ps1 -DryRun lists 11 changed files, greeting WIP included; QUESTION.md "Commit with the greeting edits?" still has no Answer. Friction: sixth session blocked by that question.

### 2026-12-09 16:20
Done (unattended, partial): nothing new built; home summary label unchanged since 14:50. lintDebug and testDebugUnitTest green on the current tree (BUILD SUCCESSFUL). Not done: emulator look (still no milestone data), commit, phone install (adb sees only emulator-5554, no Pixel). Commit not run: commit-task.ps1 would sweep the greeting WIP into the home commit; QUESTION.md "Commit with the greeting edits?" has no Answer. Lock taken 16:19, no repo file changed in the last 15 minutes. Friction: seventh session blocked by that question.

### 2026-12-09 16:34
Done (unattended, partial): nothing new built; home summary label unchanged since 14:50. lintDebug green and testDebugUnitTest UP-TO-DATE on the current tree (BUILD SUCCESSFUL). Not done: emulator look (still no milestone data), commit, phone install (adb sees only emulator-5554, no Pixel). Commit not run: commit-task.ps1 would sweep the greeting WIP into the home commit; QUESTION.md "Commit with the greeting edits?" has no Answer. Friction: eighth session blocked by that question. The 16:20 diary write was the previous session's; no RUNNING file was present, lock taken 16:33.

### 2026-12-09 16:58
Done (unattended): duration feedback item moved to the top of PLAN. One function Resources.duration in stats/Duration.kt ("45 s", "1 min 5 s") on finish, day, day overview and stats totals; en + uk. DurationTest, lintDebug and testDebugUnitTest green. Code review: 6 nits, 3 fixed. Not done: emulator look (still on Welcome), commit (greeting question unanswered; commit-task.ps1 would sweep the greeting WIP in), phone install (adb sees only emulator-5554). Found: stats totals read "125 min 30 s". Friction: the same question blocks commits.

### 2026-12-09 17:10
Done (unattended, partial): nothing new built. Durations task (top of PLAN) is uncommitted and matches its rule; lintDebug and testDebugUnitTest green (BUILD SUCCESSFUL). Not done: emulator look (still on Welcome, finish screen not reached), commit, phone install (adb sees only emulator-5554, no Pixel). Commit dry run refused: the 16:58 entry is 712 characters, over the 600 limit. Commit would also sweep the greeting WIP in; QUESTION.md "Commit with the greeting edits?" has no Answer, so no commit. Friction: the 16:58 entry was not counted against the limit.

### 2026-12-09 17:40
Done (unattended, partial): checked the durations task (top of PLAN) against its rule; no new code. lintDebug, testDebugUnitTest and assembleDebug green (BUILD SUCCESSFUL). Shortened the 16:58 entry to fit 600 characters. Not done: emulator look (still on Welcome, finish screen not reached), commit, phone install (adb sees only emulator-5554, no Pixel). Commit not run: QUESTION.md "Commit with the greeting edits?" has no Answer, and commit-task.ps1 would sweep the greeting and home-summary WIP into one commit. Friction: ninth session blocked by that question; /code-review not run this session (16:58 review stands).

### 2026-12-09 18:45
Review (live, Fedir). Newcomer run on emulator: durations read "31 s"/"13 s"; home has no first-training line yet. LongUseSimulation: each history screen ~0.5 s at 3 steady years, ~4 s at 5 heavy; db ~390 KB per 1000 tests, VACUUM saves nothing. Removed 4 scripts and coverage; docs made consistent; 8 plan lines, 12 questions. Found: the 84-passage question and Турконяк info line had been lost; every build uses the production API. Device suite 124/124. Friction: deleting memory files and an old task folder was refused.

### 2026-12-09 23:32
Done (unattended): 17 answers applied, feedback folded. Old-app translations with no text source are own text: converter, migration 9 (named rows tombstoned), named-translation code removed. Unit, lint, device 125/125 green; emulator: a planted v8 "OTHER" passage opens as "My own text". Found: a mode limited to a named translation now trains any translation; a filter hiding one shows those passages again. Friction: "OTHER(NULL)" needed reading old-app docs; BLOCKED rule added to CLAUDE.md.

### 2026-12-09 23:39
Done (unattended): durations from an hour read "2 h 5 min" (one shared function, unit tests); a newcomer's first training is a milestone, "First exercise completed!" on finish and home, the day's second session not; en + uk. Emulator: fresh install, one test, both screens show it. Found: [api] 429 and its test and the newcomer's "longest training" guard were already in place. Fedir's calendar wishes added to PLAN, one question. Not checked on a screen: an hour-long duration (no such data). Security: the login error log prints the request body, password included.

### 2026-12-09 23:43
Done (live, Fedir): greeting picture is the whole sword in color, no card, at most 40% of the screen's height; spare room now sits above the buttons. Light and dark emulator screenshots of both steps. DESIGNS notes it.

### 2026-12-09 23:52
Done (live, Fedir): the welcome is one screen; "no motivation" line gone; address and text lines united as gradual learning; account "only for syncing"; en + uk; unit tests and lint green; emulator en light and uk dark. Not done: "less known first" is not how training orders today, so it went to PLAN with a question instead of a greeting line.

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
