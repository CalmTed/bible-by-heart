# DIARY — one entry per session

> Newest at the bottom. Each session reads the last 5 entries, never the whole file.
> Entry = a `### YYYY-MM-DD HH:MM` header line, then at most **600 characters**: the task,
> what was done, what was not, what was found out, and friction (AI mistakes, redos, round
> trips; "none" if clean). Over the limit = rewrite shorter. No task numbers.
> `scripts/commit-task.ps1` refuses to commit without today's entry, and moves entries older
> than 7 days to `diary-archive/week-of-<monday>.md`.

---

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
Mac set up with Fedir live (no commit): SSH as calmted@192.168.1.147 (bbh-mac), macOS 15.8.4, Intel i3; Fedir put in Xcode 26.3 (App Store hides Xcode: 26.4+ needs macOS 26) and signed in; `bbh` simulator on iOS 26.3, boots headless, `mac.ps1 ping/sync/shot` work. First real compile: Core has 1 error, its tests ~50, the app fails from JoinSheet on, default lint ~40,000 (indent). New top task makes `mac.ps1 test` green, since the commit script now runs it. Left for Fedir: the runner.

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
