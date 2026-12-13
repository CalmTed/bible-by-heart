# DIARY — one entry per session

> Newest at the bottom. Each session reads the last 5 entries, never the whole file.
> Entry = a `### YYYY-MM-DD HH:MM` header line, then at most **600 characters**: the task,
> what was done, what was not, what was found out, and friction (AI mistakes, redos, round
> trips; "none" if clean). Over the limit = rewrite shorter. No task numbers.
> `scripts/commit-task.ps1` refuses to commit without today's entry, and moves entries older
> than 7 days to `diary-archive/week-of-<monday>.md`.

---

### 2026-12-06 06:20
Previous run was cut off after moving the L30 port to the top; did it. Level30Generator (missing words, bank in alphabetical order), ErrorWords, SentenceRuns (weighted run, for L40 too), PassageText.wordSimilarity. 20 new tests (561 green), lint green. Review: fixed a crash (a word like "Hi.there" splits into two sentences, an index passed the text). Kept as faithful, reported: all words only at a run of exactly 4; the single-sentence island is only sentence 1 or 2; the wrong-word draw favours rarer ones; a run never reaches the last sentence.

### 2026-12-06 06:15
Moved the waiting tasks and the milestone below the L40/50 port (no answers yet). Ported L40 (one or two sentences leaning to wrong words, or the whole; the test before a level-up asks the whole; address or first words by chance, a passage of 4 words or less from the address) and L50 (same, at level 5). 11 new tests (572 green), lint green; review: nothing found. Kept as faithful: L40 counts the level-up test at run 3, L30 at run 4; a part may be asked before any perfect run.

### 2026-12-06 06:34
The training proposal was too big for one session: split into the frame with level 1, then levels 20/21/30, then 40/50. Demo: ✕, dots without wrong marks (a bar past 13; the old red dots and wrong tally are error counts), level chip with a five-step sheet, prompt on top and answers in thumb reach, right fills and moves on, wrong goes quiet beside the right one, leave sheet. Shot light, dark; code parked in native/build/screenshots/training. Asked Fedir; level 10/11 screens and the session wait.

### 2026-12-06 06:55
Demo of levels 20, 21 and 30 in the proposed frame: the address picked in a rising sheet whose button checks at once (no Submit step), first words typed above the keyboard with matches in bold amber, gaps drawn as lines with a serif word bank, a wrong word shown ringed in its gap, and a quiet "step back to level 1" in place of the old Downgrade button. Shot light and dark; code parked in native/build/screenshots/training-l2-3. Asked Fedir; the level 20/21 and 30 screens wait. A first L30 shot crashed on wrong word indices, fixed in the demo.

### 2026-12-06 07:20
Demo of levels 40 and 50 in the proposed frame: typing in the serif field above the keyboard, level 4's word row with the typed part in amber, letters that went off shown quiet over a dotted amber line (no red field), a wrong word ringed in place, no "tries left" number on Check, a missed check cut back with the next letter in amber. Shot light and dark; code parked in native/build/screenshots/training-l4-5. Found: Gboard keeps its suggestions even with no-suggestions set. Asked Fedir; the level 40/50 screens wait.

### 2026-12-06 07:32
No answers yet. Split the stats port in four (streak, week days, app totals, passage totals) and moved them above the waiting tasks. Ported the day streak and best streak as stats/TrainedDays: days as local dates (DST- and zone-safe), a test counts for the day its last try finished, the old app copy's kept span counts every day it touches. 16 new tests (588 green), lint green; review: 1 nit fixed. Decisions: a future-dated test no longer zeroes the streak; kept time reaching today counts as today.

### 2026-12-06 08:05
Ported this week's day totals as stats/WeekTotals: Monday to Sunday around today, each day in verses (per test, in the passage's own numbering), minutes (all tries, rounded up once per day) or sessions; no error counts. The day rule now lives once in stats/TestDay, shared with TrainedDays. 13 new tests (601 green), lint green; review: a backwards clock no longer lowers minutes. Decisions: a deleted passage's tests still count their verses; a test at exactly midnight counts (the old app dropped it).

### 2026-12-06 08:30
Ported the app totals as stats/AppTotals: time, tests, sessions, averages per test and session, time and tests by level, day and week averages over trained ones only with the change this month made, the score (verses × levels climbed × 2) against a month before. Test time now lives once in stats/TestTime. 18 new tests (619 green), lint green; review: 1 doc nit fixed. Decisions: all tries count and local days/Monday weeks (old: first try, UTC); a calendar month back, not 30 days; level 5 counts in the score; deleted passages leave it.

### 2026-12-06 08:45
Ported a passage's totals as stats/PassageTotals: time, tests and average test, time and tests by level, hard words (slips by word index), and the addresses it is mixed up with, most often first, at most 10 (wrong addresses and wrong passages' addresses; same start verse counts as one, as in the old app). 12 new tests (631 green), lint green; review: no findings. Decisions: all tries count; a deleted passage's address still counts; per-level error sums dropped.

### 2026-12-06 08:55
No answers yet; the finish proposal was the first task not waiting. Demo: WELL DONE, minutes · passages, days in a row; a level earned offered at once (Train at level N / Not yet; one card for several; only told when levels rise by themselves); trained passages with level dots and minutes; "Worth repeating soon" in red plus the slipped words, no numbers; Repeat these now and Continue. Shot light and dark; code parked in native/build/screenshots/finish. Asked Fedir; the finish task waits. No code changed.

### 2026-12-06 09:14
No answers yet; the manger movement was the first task not waiting. Demo of three: A rises in as home appears and the hay sways once; B the outline fills with color part by part after the day's first training; C a slow endless sway. Recorded as videos (adb screenrecord) plus stills, light and dark; code parked in native/build/screenshots/manger-motion. Recommended A+B (both end; C keeps drawing frames). Also asked: manger all year or only December, as the old app. The rest waits, placed after the home screen task. No code changed.

### 2026-12-06 09:40
No answers yet. Home split in three (this, the train-mode sheet, the week bars). Built home: manger (color once today is trained, outline before) a fifth of the height, app name, "Days in a row", sliders and bug at the top, toolbar A (Passages, wide Train, Stats) rising in once; no passages: Train says "Add passages". Stats placeholder. 14 new tests (645 green), lint green; review: 2 fixed. Emulator slow: cold start 2165 ms, 2329 without the change. Not ported: the old home's four-way swipe.

### 2026-12-06 09:50
No answers yet; moved this up as the first task not waiting. With 2+ modes on, Train grows into a "How to train" sheet: name, passages a session takes, active one ticked, empty ones dimmed; a pick is stored as active, then training opens. Ported the mode filter (translation, tags, level) as training/TrainModePassages. 9 new tests (654 green), lint green; review: 1 fixed. Emulator slow (frames ~105 ms, same as the list's transition); growth not caught in stills, video in screenshots. Back does not close the sheet.

### 2026-12-06 16:45
Retagged the 320 suggestions into 15 situational and goal-based topics (my list, per the open question): sharing my faith, forgiveness, who I am in Christ, fear and worry, suffering, purity, devotion, learning to pray, praise, the Word in my heart, loving others, wisdom for every day, work and money, Christmas and Easter, heaven and Christ's return; English and Ukrainian names. One topic per passage. New test: every topic has 3+ passages per language. 655 green, lint green; review: none. Fedir's replanning edits were in the tree and go into this commit.

### 2026-12-06 17:05
Applied Fedir's answers live: reports get an optional reply email, off by default (VISION, an [api] task and a form task); passage list by address goes Genesis first (task); All keeps Bible order, only the label goes; home pictures are an outline until today is trained, Easter by the Western date, red from Good Friday to Sunday, not a priority; the 15 topics approved (DESIGNS); importing the old app's backup file is now a task. QUESTION.md emptied and deleted. No code changed.

### 2026-12-06 17:15
Recorded Fedir's Easter answer live (VISION, DESIGNS, plan): the crown of thorns from several weeks before Easter, the empty tomb until several days after, Western date; from Good Friday to Easter Sunday the app's theme turns red in place of the amber (a task of its own, after the release). How many weeks and days is asked when the task comes. No code changed.

### 2026-12-06 17:35
Fedir does not like the serif for passages; he picked the interface's sans, set apart by size and line spacing. Scripture styles now use the sans (19 sp, lines 1.4; typing 18 sp, 1.25), the serif font is gone from the code; VISION and DESIGNS say so. 655 tests green, lint green. Installed on his phone over wireless adb.

### 2026-12-06 17:09
Split the picker-views task (topic's "All N ›" and "Add your own" now own lines). Built: For you, Topics (3 most learned each) and All in Bible order as swiped pages (kit Pages, PageSwitch), translations in one sideways row, "Start learning · N"; a choice counts on every page. Topics/All built a few cards a frame; ESV text asked only near sight. 7 new tests (661 green), lint green; review: 2 fixed. Emulator very slow (frames ~150 ms); fast swipes there settle back (sparse moves). Fedir's phone joined adb mid-session; nothing touched it.

### 2026-12-06 17:18
Topic "All N ›" opens the topic in place: the link fades, the rest rise in under its three, ahead of other building; it stays open across translations and restore (kit TextLink; PassagePicker inSight/canOpen/open). 3 new tests (664), lint green; review: 2 nits (headings 24 dp taller, no screen restore test). Emulator: open and rotation restore fine. Relaunch from the launcher after am kill showed Welcome, not the picker: not looked into. adb pinned to the emulator (Fedir's phone attached).

### 2026-12-06 17:29
Picker card rebuilt: uppercase address in text color, the remembered part (`…so loved the world…`) in 16 sp secondary text, or two lines of the start where none is written (ESV); a round add button with our own plus and check icons on a gradient ring/disc; a tap elsewhere opens the whole text, the part in bold, no amber, growing on the move spring. 5 new tests (669), lint green; review: 3 fixed, 1 left (opened cards close on recreation). Checked light and dark on the emulator.

### 2026-12-06 17:46
Address picker built (AddressPick logic, PickerGrid that always fits: Psalm 119 on one screen, translation row renames books, range by second tap, go on into next chapter, too-long dims Add). System back steps inside it (Screen.canStepBack). Opened from the passage placeholder for now; Add just closes it, the address is not kept yet. 22 new tests (691), lint green; review: 2 fixed. Emulator frames very slow again (median 133 ms), not compared with Settings.

### 2026-12-06 18:00
Split the editor task in five. Built the new-passage editor: list + opens the address picker, Add there becomes the editor (address title, translation chip, text fetched into a scripture card, "Add John 3:16-17" saves, list rebuilt). Says when no text will come (TextRequests onMissing). 4 new tests (695), lint green; review: 3 fixed, 2 left. Found: the live API answers 404 "Unknown translation" for eng-kjv, so KJV text never comes. ESV line break oddity in the card.

### 2026-12-06 18:14
Editor text: Edit (card corner) opens a field; Done closes it; "Put back the Турконяк text" shows after a hand change and asks first; "Changed by hand" note; kept over rotation (EditedText). ESV has no Edit for now. Split: "My own text" waits for Fedir (4 questions in QUESTION.md). 9 new tests (704), lint green; review: 2 fixed, 1 asked. Emulator: edit, put back, rotate checked. Spell-check underlines Ukrainian text in the field.

### 2026-12-06 18:29
Editor tags: saved tags as chips (the passage's filled with ×, others plain), "+ New tag" opens a field; new tags are made only when the passage is saved (TagChoice), same name in any case reuses a tag, archive never offered, 20 chars. Kept over rotation, typed draft not. 10 new tests (714), lint green; review: 3 fixed, 2 left (chips rebuilt on tap, draft lost on rotation). Emulator: add with a tag checked via filters. Committed Fedir's answered QUESTION changes along.

### 2026-12-06 18:50
Split the own-text task in three. Built "My own text": last chip in the picker (book names and numbering by interface language: Турконяк in Ukrainian, else KJV), the editor opens with an empty field and the keyboard, saved with no translation; own text at a saved address is always added. 7 new tests (721), lint green; review: 2 fixed, 2 left. Emulator: picked, typed, added, listed. Friction: the keyboard did not come at first (fill("") fired the watcher); keys then hit the bug button.

### 2026-12-06 18:56
Editor field: characters with a typeable twin (dashes, curly quotes, guillemets, Ukrainian apostrophes, odd spaces, line breaks, …) turned in place as typed or pasted (Typeable.twin/fold); the rest named softly under the open field (code point for invisible ones; own text checked in the language that types most of it). Done is not blocked. 8 new tests (729), lint green; review: 1 fixed (fetched text now folded too). Emulator: Enter became a space, [ ] * pointed out. Curly quotes not typeable through adb, covered by tests.

### 2026-12-06 18:55
Editor: a picked address or translation after text typed by hand (a hand change or own words, not blank) now asks "Drop the text you typed?" (Drop it / Cancel, the shared "changes will be lost" line); Cancel keeps all, a same pick keeps all. A pick that comes back before the editor is built asks once it is. 5 new tests (734), lint green; review: 3 fixed, 1 left (pick lost on rotation with the question open). Emulator: cancel and drop checked. Clock: the last entry is dated after this one.

### 2026-12-06 19:05
Saved passage in the editor: a list tap opens it (SavedPassageEdit), Save in the header (nothing changed: only leaves), back asks "Discard your changes?" while changed, back closes an open question, bottom "Train this passage". Kept over recreation. Took "a tap opens" out of the next plan task. 8 new tests (742), lint green; review: 3 fixed, 1 left (moving to another saved passage's address makes a duplicate). Emulator: tag off, discard, save, dark recreate checked.

### 2026-12-06 19:13
Editor level, under the tags (saved passages only): five round steps (LevelSteps; picked filled, ready ringed, unreached faded, untappable), "Level 3 is ready ›" picks it; kept by Save, kept over recreation. Taking or passing the ready level clears levelUpAvailable; keeping the level keeps the offer (old app cleared it on opening the picker). 7 new tests (749), lint green; review: 2 nits fixed, 1 left (the flag). Emulator: seeded level 2/max 3 via sqlite, took 3, saved, dark recreate, discard asked. Fedir's phone joined adb mid-run; pinned to the emulator.

### 2026-12-06 19:36
Editor end: Archive / Unarchive (kept by Save like other changes, TagChoice.archive), Delete beside it while archived, asks first, then the list is built again. Archive tag logic now one helper shared with the list swipe. Add already opened picker → editor; left as is. 3 new tests (751 unit, 82 device), lint green; review: 3 left (silent failed delete, Back mid-delete leaves a stale card, wiring untested). Emulator: archived, saved, shown via filter, deleted. Fedir's phone on adb again; pinned to emulator.

### 2026-12-06 20:00
Onboarding "Add your own": a secondary button at the end of each page → address picker → editor; its Add hands the passage back (AddedPassage), a chosen card on top of For you, counted in Start, saved with the rest in one transaction (hand-added first). Kept over recreation (no ESV text in state). Editor's new-passage save moved to OnboardingStart.saveAdded. 3 new tests (753 unit, 83 device), lint green; review: 2 fixed, 2 left. Emulator: added Amos 5:24 (KJV text 404, typed), dark recreate, start, list shows both.

### 2026-12-06 20:12
Split level 1 into four tasks; did the first: TrainingScreen (✕ + leave sheet, dots, bug, text card, four addresses; right fills + tick + slide, wrong quiet with "It is …", Continue). Interim plan: one level-10 test per unarchived passage with text, ≤10; no history yet. New kit Sheet, CloseIcon. 15 new tests (772), lint green; review: 1 fixed, 4 left (rotation restarts the session, train mode ignored, no history, slide jump). Emulator light/dark checked; debug frames slow everywhere, not measured properly.

### 2026-12-06 20:45
Level 11: AskedTest.textFor shows the address on top (heading) and four passages' text as answers in SCRIPTURE_CARD; option text ported from the old getOptionTitle (same sentence range, 50-char cut). Plan now picks level 1's kind by coin; text options only from passages with text. New strings: "Which text is written here?", "It is “…”". 7 new tests (779), lint green. Not done: emulator look at a level 11 test (seeded 3 KJV passages) and /code-review, cut off by the usage limit.

### 2026-12-06 23:29
Level chip "LEVEL 1 ›" on each test opens LevelSheet: the editor's LevelSteps (new plate color), "N more clean runs open level N+1" or "Level N is open to you", the note. Each AskedTest carries a LevelStanding (passage + perfect run). Only levels with a screen (HIGHEST_ASKED = 1) can be picked, so re-asking moved into the level 20/21 task. 6 new tests (785), lint green; review: 3 fixed, 2 left. Emulator: light, dark, Ukrainian, back closes the sheet. Fedir's phone on adb; pinned to emulator.

### 2026-12-06 23:58
Progress row: past 13 tests a 4 dp bar, fill 1-(1-done/total)^1.6 on the move spring. Tapping a done dot (nearest within 16 dp) looks back: TrainingRun.looking, the test slides in from the left with its right answer filled, chip hidden, "Back to the test"; that button, the current dot or Back return, a wrong pick kept. No look-back during a right answer's pause. 7 new tests (792), lint green; review: none. Emulator: look-back and return checked; bar seen in a throwaway build with the limit at 3 (plan caps sessions at 10).

### 2026-12-07 00:06
Split level 2 into four tasks; did the first: AddressPickerView holds the steps, title and rising button (translation row optional, button text and heading given); the screen wraps it, add() shares AddressPickerView.addable. 3 new tests, lint green; review: 1 fixed (plan line length). Emulator: picker unchanged. Fedir mid-session: level change now replaces the test once and counts (DESIGNS.md, plan); added sorting, tag field under keyboard and Турконяк text tasks before 0.3.20.

### 2026-12-07 00:21
Level 20: the text in the card, "Pick the address ›" raises AddressSheet (the picker without translations, "Check …" checks at once); right fills, wrong shows the right address ringed and the picked one crossed out. TrainingRun now holds an Answer (option or address); passages at level 2+ are asked at level 20 (HIGHEST_ASKED = 2). 10 new tests (802), lint green; review: 1 fixed, 3 left. Emulator via a throwaway all-L20 build: sheet, back steps, wrong, right, look-back. Not done: 21, steps back.

### 2026-12-07 00:32
Level 21: the address large on top, a field above the keyboard (opens by itself), up to three passages of the same translation from two letters, typed part bold amber; wrong: right one ringed, picked crossed out, "It is Amos 5:4.". Level 2 now picks 20 or 21 by coin. 11 new tests (813), lint green; review: 2 fixed (field clipped on small phones), 2 left (same-start passages look alike; typed words lost on look-back). Emulator: light, dark, small 360dp, look-back. Not done: steps back.

### 2026-12-07 00:41
Level sheet: a picked level replaces the test with a new one at it (TrainingPlan.Session.again), note now says the test changes and the answer counts. TrainingRun counts misses; after the third, "Too hard for now? Step back to level 1" under Continue does the same. Fedir mid-session: debug builds may pick every asked level, earned or not (FLAG_DEBUGGABLE, release unaffected). 9 new tests (822), lint green; review: 2 nits, by design. Emulator: L1→2 swap, three misses, step back. Ukrainian line not seen on screen.

### 2026-12-07 00:53
Level 3: gaps as lines of the word's width, the next one thick amber; the bank as scripture chips, alphabetical; a right word flies into its gap (move spring); a wrong one rings the right word, crosses the chip, "It is “…”", Continue keeps words put back. Then "Pick the address ›" as at level 2. TrainingRun.putBack; HIGHEST_ASKED = 3. 12 new tests (834), lint green; review: 3 fixed, 2 left (GapText untested, TalkBack reads gaps as objects). Emulator: gaps, wrong, flight, address step. Not seen: dark, Ukrainian.

### 2026-12-07 01:24
Split levels 4–5 into four tasks; did level 4: Typing (row of the passage's own words, Enter takes the first, lone mark comes along, fit check forgiving what the end check forgives), TypingField with quiet letters over a dotted amber line, wrong word ringed in the card, address-given ends by itself, first-words kind asks the address after. HIGHEST_ASKED = 4. 23 new tests (857), lint green; review: 1 fixed (comma left out marked unfit), 3 left. Emulator: both kinds, row, Enter, unfit, wrong word. Not seen: dark, Ukrainian.

### 2026-12-07 01:34
Levels 4–5, part of a longer passage: up to 3 sentences before and after, quiet, "…" pointing at the part (Typing.before/after, SurroundingText, at most 2 lines a side; the before side keeps its last words). Typed text settles into the card on the move spring (card from the field's height to its own). 4 new tests (861), lint green; review: 2 fixed (cut before-text showed its start; after-text under a wrong-word card), 1 left ("…" vs "..."). Emulator: both kinds, long context, settle. Not seen: dark, Ukrainian.

### 2026-12-07 07:20
Level 5: no row, a plain Check (Enter checks too); a missed check cuts back to the right part plus the next letter in bold amber with "Almost. It goes on with…"; 5 cuts (+1 per sentence past two), then the wrong word ringed, Continue starts again. No live unfit marks at level 5. HIGHEST_ASKED = 5. 15 new tests (876), lint green; review: 3 fixed (lone mark shifted the ringed word). Emulator: cut, tries out, right. Not seen: dark, Ukrainian, first-words kind. Fedir mid-session: RUNNING stale after 3 h; installed the build on his phone.

### 2026-12-07 07:35
Fedir merged three tasks into one. Paste/suggestion guard at 4–5 (calm line, then a slip), step back after 5/10 min. Sessions pick by train mode, tags, due date; each right test goes to history with its errors; step back lowers the passage; level-up at session end. Train this passage: 3 tests. 33 new tests (909), lint green; review: 2 fixed, 3 left (2 asked). Emulator: Gboard suggestion refused, slip, step back, history rows, streak, one-passage session. Not seen: timed line, level-up, Ukrainian. Fedir mid-session: schedule now 15 min; his feedback added to plan.

### 2026-12-07 07:44
Split the finish screen into three; did the summary: WELL DONE, minutes · passages, days in a row, a row per passage (level steps, minutes, tap opens it), "Worth repeating soon" with slipped words, Continue. Read from the session's history once its results are stored (Queue.whenStored); restores after process death. 8 new tests (917), lint green; review: 1 fixed, 2 left (row minutes rounded on their own). Emulator: one-passage session with a slip, row tap, process death. Not seen: slipped words, dark, Ukrainian. Fedir's phone was on adb: pinned to emulator.

### 2026-12-07 07:55
Finish screen level card, from the parked demo: a level earned in the session (reached after the passage's first test there, no other session between) is offered in a gradient-outlined card; Train at level N takes it and settles into a quiet "at level N now" card; Not yet hides it (kept on restore), the passage stays offered. Several: one card. Auto: only said. 7 new tests (924), lint green; review: 2 fixed, 1 left. Emulator: one, several, take, Not yet. Not seen: dark, Ukrainian, process-death restore.

### 2026-12-07 08:17
Finish screen: "Repeat … now" above Continue when a passage slipped ("Repeat Amos 5:24 now", "Repeat these 2 now", as in the demo). It takes the summary's place with a session of just those passages: in rounds, at least 3 tests (1 → 3, 2 → 4, 3+ → one each); the one-passage session uses the same path. 3 new tests (927), lint green; review: 3 nits left. Emulator: both labels, repeat session, rotation keeps it. Not seen: dark, Ukrainian. am kill + launcher relaunch still lands on home (known).

### 2026-12-07 08:40
Split the hardening task into four (error-count test; levels 1–3; levels 4–5; leaving and process death). Did the test: no string with a value speaks of errors (en + uk; "без помилок" allowed), and only 11 logic files read a test's errors, none drawing views. It failed first on "missing" and a ui import, narrowed. 3 new tests (930), lint green; review: nothing. No emulator run (no UI change).

### 2026-12-07 09:29
Finished the cut-off error-count test session: the test and its diary entry were in place but never committed. Lint and all unit tests green again, then committed. The same commit carries the uncommitted doc edits found in the tree (CLAUDE.md RUNNING rule, PLAN regrouped into fuller tasks, two DESIGNS decisions: glide typing refused, a left test stores nothing). No code changed this session.

### 2026-12-07 10:15
Hardening run on the emulator, no code changed. Psalm 23:1-6 (KJV) at levels 1–5 and 1 Cor 13:4-7 (Турконяк) at 1–3: whole sessions, a miss at each, leave by ✕ and back (an unfinished test stores nothing). All fine. Found: rotation or process death mid-session plans the session again from test 1; next task. "am kill + launcher lands on home" was the script's `am start -n` (no launcher category). Asked: Train after a level pick without Save trains the saved level. Not done: Ukrainian 4–5 (adb types ASCII only).

### 2026-12-07 10:30
Training keeps its place through rotation and process death: the session id, each test as planned with its perfect run, and where the run stands (answers, misses, words put back, typed text, cuts, hint, tries, time spent, first words) saved as JSON with the screen; tests rebuilt from their questions, not planned again. A passage gone falls back to a new session. 6 new tests, lint green; review: 1 fixed, 4 left. Emulator: rotation at levels 1–5, process death at 1, 3, 4. Found: landscape with the keyboard squeezes the test away.

### 2026-12-07 11:02
1 Cor 13:4-7 (Турконяк) at levels 4 and 5 on the emulator, typed by tapping Gboard's Ukrainian layout (; from the symbols layer): whole sessions, misses, ✕ and back, process death mid-test. All held. Fixed: a typing test asked again after a word miss kept "It is “word”" on a wrong address; now names the address. emulator.ps1 launches as the launcher does (no stacked copies). Lint, tests green; review: nothing. Found: Judges is "Сідді" in book titles.

### 2026-12-07 11:09
Passage editor: Train after picking another level without Save now stores that level alone (other unsaved edits still wait for Save; back still asks for them) and trains at it; a failed store shows "not saved". One shared rule for the level in SavedPassageEdit. 2 new tests; lint, tests green. Emulator: Psalm 23 picked 2 → trained at 2, back left without asking, reopened at 2; then 5 → trained at 5. Review: nothing to fix. Found: after training changes a level, the editor below still shows the old one.

### 2026-12-07 11:32
Split the passage-list task in three (sort; Add two ways; editor tag field). Sorting worked on the emulator; on a fresh phone every passage ties (level 1, never trained, onboarding saved all at one instant), so each order looked the same. Now address order runs Genesis→Revelation (also the tie-break), and onboarding passages are created a millisecond apart in pick order. 1 new test, lint, 939 unit and 83 device tests green; review: nothing. Emulator: Address order Psalms→1 Cor.

### 2026-12-07 11:48
Passage list plus opens a choice: "From the suggestions" (onboarding's picker, own kind, "Add · N", back to the list rebuilt) or "By hand" (address picker). Suggestions leave out passages saved in that translation and follow those saved in any. 7 new tests (946), lint green; review: 3 fixed (Show more stuck, log), 1 left (save done while off-screen leaves the list stale). Emulator: added 2, they left the suggestions, by hand, rotation. The choice's form was mine: Fedir to see it.

### 2026-12-07 11:58
Passage editor: the screen now reacts to the keyboard. With it up, the scroll ends above it (the bottom button stays under it), so the focused field scrolls into sight as in a resized window, and the new-tag field gets a screen edge of room under it. Emulator: "+ New tag" high and low on Psalm 23, with and without a tag chip; text Edit keeps the cursor above the keyboard; closing it brings the button back. Lint, tests green; review: nothing. Found: the title sits under the status bar at the top.

### 2026-12-07 12:22
Split the training task: "missed test comes later" is next. Done: a sideways drag moves the test with the one beside it (right: before, left: back), settles past half or on a flick; looking back, only that dot is wide, the current one a small ring. No "It is …" line anywhere; only the pasted-text line stays. 6 new tests, lint, unit, 83 device tests green; review: 1 fixed. Emulator: both ways, short drag, edges, level 4 keyboard. adb swipes miss ~1 in 4 (lift reads as a stop).

### 2026-12-07 12:30
Training: a missed test now moves two tests later (to the end when fewer are left) and the next test slides in; the last test left is asked again at once. It comes back with its misses, tries, time and kept words or text; saved through rotation. Step back on a later test drops its waiting misses. 7 new tests, lint and unit tests green; review: 1 nit fixed. Emulator: level 1 miss → level 4 test slid in. Installed on the Pixel at Fedir's ask, mid-session.

### 2026-12-07 13:40
Турконяк checked against bible.com (UBS 2011 edition, same numbering) for all 201 chapters of the suggested passages: 84 verses fixed in bbh-api's file (lost first letters «осподи», «емля», merged words, Ps 118 stanza names, stray spaces/dashes), 12 bundled passages rebuilt. Kept 4 where bible.com is wrong. Ps 22:1 already matches the edition. New scripts/compareTurkonyak.mjs; rest of the Bible queued. Fedir's two questions answered in .claude/state/ANSWERS.md. Tests green; review: nothing.


### 2026-12-07 14:37
Milestone 0.3.20: version set in package.json (the one place); debug build, lint, unit tests and the release bundle green, the built app reads 0.3.20. What to test on the phone written to .claude/state/TEST-0.3.20.md (onboarding, passages, every level, finish screen, the old-data move, known open issues). No code changed, so no review. Found: package-lock.json still says 0.3.8 (left alone). The queue stops at Fedir's STOP line next.

### 2026-12-07 18:05
Wording from Fedir's 0.3.20 notes, both languages: finish title «Чудова робота», «Повторено», «Повторити ці N ще раз» (English "… again"); level note «Зміна рівня генерує завдання заново.» alone; report «Зворотний зв'язок», intro without the no-account ending; For you hint removed (card positions follow); topic «Основи віри» / Foundations of faith. Lint, unit, 83 device tests green; review: nothing. Emulator checked. Friction: Fedir's phone on adb too, pinned the emulator.

### 2026-12-07 18:20
Motion: training dots now ease between dot and wide pill on the quick spring (every dot drawn as a pill so corners stay round mid-way); the passage card grows or shrinks to its new height on the move spring when long-pressed, the text cut to one line only after it shrinks. 1 new test, lint, unit tests green; review: nothing. Emulator: end states right; a temporary log showed ~14 frames each way (1514<->215 px). Screencap too slow to catch frames.

### 2026-12-07 18:30
Level filter is one from–to range (new RangeSwitch: a gradient plate under the run, ends dragged, a tap stretches or pulls the nearer end). Fedir, live: one picker only, so the highest-level filter is gone. Stored hidden-level lists read as the range around the shown levels. 6 new tests; lint, unit, 84 device tests green; review: 4 fixed (a quick second tap caught mid-move). Emulator: tap, drag, drag past the other end, two quick taps. Intro line still says "tap again".

### 2026-12-07 18:35
Live, at Fedir's ask: debug builds now have the id com.CalmTed.bibleByHeart.debug and the name "Bible by Heart (debug)", so they install beside the Play build. emulator.ps1 pins adb to the emulator (a connected phone broke it) and knows both ids. New scripts/install-phone.ps1, now a session-end step in CLAUDE.md and the schedule. Lint, unit, 84 device tests green; review: nothing. Installed on the Pixel. Bench not rerun.

### 2026-12-07 18:42
Buttons at the bottom: new kit ActionColumn (content, then an ArtRoom placeholder card filling the room when it is 120 dp or more, then the buttons; clear of nav bar and keyboard). Used by the report form and thanks, being-built screens, both old-app notes; finish screen and editor got the room. Lint, unit green; review: 2 nits. Emulator: report (+keyboard), stats, editor, finish. Asked Fedir about training, the list's plus, buttonless screens.

### 2026-12-07 19:05
Home: this week's bars (new WeekBars, one drawn view: gradient bars up to 160 dp, number inside, day name under, today bold, empty days a low gray bar) and a summary line ("3 verses · 1 day · best: …"). Deleted passages' verses count (new allWithDeleted); a damaged row hides only the week. Split the task: sword illustration next. Fedir answered the buttons question live; asked about his diary's dynamic home line. 5 new tests; lint, unit, 86 device tests green; review: 5 fixed. Emulator checked.

### 2026-12-07 19:02
ActionColumn takes roomOnTop: the room above, the content right over the buttons. Used by the report form and thanks and both old-app notes; being-built screens, finish and editor unchanged. Live, at Fedir's ask: launcher icons from the old app's adaptive PNGs (sword on #ECECEC; debug: striped sword on #434343). 4 new device tests; lint, unit, 90 device tests green; review: nothing. Emulator: report form (+keyboard), both icons in the drawer.

### 2026-12-07 19:10
Home picture by month: new HomePicture (manger in December, sword the other months) and Sword art from the old app's mark (steel, wood and gold gradients; outline in the text color until today is trained). Both fit one room of the manger's proportion, so the sword is drawn a little smaller than in the old app. 5 new tests; lint, unit tests green; review: nothing. Emulator: December manger, and with the clock set to July the sword's outline, then colored after one training (clock restored).

### 2026-12-07 19:40
Applied Fedir's answer: milestone celebration on home and finish (DESIGNS, VISION, a plan task). Split stats/calendar. Stats screen as in the old app: score and month change with a "?" note (new NoteDialog; back closes it), 8 tiles that shrink to fit, each trained level's group, clock icon to a calendar placeholder, a calm line if loading fails. 4 new tests; lint, unit green; review: 3 fixed. Emulator: stats, note, calendar. Not done: device tests, bench, Ukrainian on screen.

### 2026-12-07 19:45
Split the calendar task (month now, day next). Calendar month as in the old app: new TrainedTime (time per day, nearest month trained before/after), MonthDays (one drawn grid, Monday first, trained days in the gradient as strong as their time, tap and swipe), ChevronIcon; a trained day opens a "Day statistics" placeholder; the month is saved. 9 new tests; lint, unit green; review: 4 fixed, 2 left (screen reader cannot open a day, quiet arrows still sink). Emulator: arrows, swipe, day. Not run: device tests, bench, Ukrainian.

### 2026-12-07 20:00
Calendar day as in the old app: new DaySummary (score at the day's end, time, sessions, verses tested; tests by session with level-ups and slipped words, no counts) and DayScreen (arrows and swipe to the nearest day trained; the calendar follows its month). Shared StatTiles, FinishSummary helpers. Fixed a one-card row collapsing to 0 height. 13 new tests; lint, unit green; review: 1 fixed, 2 left (restored day doesn't move the calendar; a re-reached level marks only its latest day). Not run: device tests, bench, Ukrainian.

### 2026-12-07 20:26
Split the milestone task (home now, finish screen next). New Milestone (streak in whole months/years, verse steps 10…50 000 at level 5, longest day and most passages up a level in the last month/year once history reaches that far; one, by priority), Confetti and HappyVibration (VIBRATE permission) in the kit; a SECONDARY button replaces home's line. 14 tests; lint, unit green; review: 4 left. Emulator: block, burst, 10–12% janky (push 18%) after restarting a stuck emulator. Not run: device tests, bench, Ukrainian.

### 2026-12-07 20:45
Finish screen celebrates a milestone the training reached: Milestone.allOf; the session's is the first of today's that was not reached before its first test, counting tests only up to its last. Shared MilestoneText and Confetti.burstFrom with home. Same block as home, burst on tap; asked Fedir whether it should burst by itself. 7 tests; lint, unit green; review: 1 fixed, 3 left. Emulator (clock a month ahead, then restored): block, burst, no block on a second session that day. Not run: device tests, bench, Ukrainian.

### 2026-12-07 21:40
Турконяк, the whole Bible against bible.com: 1017 verses differed; applied 753 (merged words, lost first letters in Deut 32–33 and elsewhere, book titles stuck to chapter ends, shuffled word order) plus 2 by hand; 8 verses joined with " - " split, so 9 verses exist again (Eccl 5:19 in the app's table). Kept: Esther, Isa 63–64, Jer 32/34, Dan 3, Joel 3 (numbering differs), 6 bible.com merges. bible.com files Esther/Daniel as ESG/DAG. Superseded the leftover patch. Tests green; review: nothing.

### 2026-12-07 21:04
Reply email for reports. API: optional email (own pattern, max 254), feedback table gains the column on start, admin page shows "Reply to". App: Report.email, same pattern, migration to version 6, form link "Add my email for a reply" shows the field; Send waits for a whole email. 13 new tests; API 237, lint, unit, 91 device tests green; review: 2 fixed (API pattern lost its escapes, test.db), 3 left. Fedir edited PLAN.md mid-run; redid the reorder. Not run: bench.

### 2026-12-07 21:38
Trophy cup proposal: our own drawing (golden cup, two handles, wooden plinth with a golden plate, dark lines as the manger, soft shadow), shown in the finish screen's empty room in three looks: A on the warm card, B straight on the background (recommended), C outline until the session reaches a milestone. Shot light and dark on the emulator; code parked with the SVG in native/build/screenshots/finish-cup, app unchanged. Asked Fedir; the build task waits after the milestone. No code changed.

### 2026-12-07 21:56
Fedir, live: the proposed cup was redundant, the old app had one. Ported src/svg/finishCup.tsx (Artwork learns even-odd fill for the handles' holes) above WELL DONE at 195 × 187 dp. ArtRoom is now a fixed picture place on top of each screen (ActionColumn: header, picture, content, space, buttons; roomOnTop gone); editor's sits under its title row. DESIGNS: pictures above the content, old art ported. Added the wolf-in-sheep proposal task. Unit, lint, 91 device tests green; review: 1 fixed, 1 left (editor field with keyboard unchecked).

### 2026-12-07 22:20
Wolf in sheep's clothing proposal: no such picture in src/svg, so drew our own (fleece hood slipping, sideways glance, blush, one fang; three sheep with half-lidded judging eyes), flat colors and black lines like the manger. scripts/reportWolf.mjs builds it from ellipses and wool bumps into M/L/C paths, renders PNGs with sharp and writes the Kotlin shapes. Shown in the report screen's picture place on the emulator, light and dark; app code put back. Asked Fedir; the build task waits after the milestone. No app code changed.

### 2026-12-07 22:40
Fedir, live: B, find ten flaws, polish, build. Fixed: floating wolf head, cloud-like hood, ear blob on his head, smug lids (round eyes glancing away, worried brows), drip-like fang, hat-brim sheep ears, invisible sheep mouths (lighter muzzle), totem back sheep (moved left), stiff leg rows and ball hooves, light-glow shadow in dark; added shaded wool, sweat drop, bushy tail. ActionColumn.setPicture; the script writes ReportWolf.kt. Lint, unit green; review: nothing. Emulator light and dark.

### 2026-12-07 22:30
Milestone 0.3.30: version set in package.json; debug build, lint, unit tests and the release bundle green, the built app reads 0.3.30. What to test on the phone written to .claude/state/TEST-0.3.30.md (home bars, picture and milestones, stats and calendar, finish cup, report wolf and email, range filter, Турконяк fixes, known open issues). No code changed, so no review. Next in the queue: the settings and statistics redesign proposals.

### 2026-12-07 23:30
Fedir, live, second wolf pass: sheep stood above the shared shadow (looked flying), so each animal has its own shadow at its feet and the back sheep sits lower behind the front one; sweat drop gone, blush fainter; cloven hooves, three-toed paws and leaf ears as paths; the tail is one furry path with curling uneven tufts, darker ridge, pale tip, strands. Lint, unit green; emulator light. A scheduled milestone session ran meanwhile; I overwrote its RUNNING by mistake, it finished fine.

### 2026-12-07 23:45
Fedir, live: the wolf a little more serious. Narrow almond eyes with amber irises under heavy lids, still glancing away; brows drawn together; blush gone; the smile became a shut mouth with one fang. Lint, unit green; emulator light.

### 2026-12-07 23:55
Fedir, live: no yellow eyes, use the previous wolf for now. Restored scripts/reportWolf.mjs and ReportWolf.kt from the second pass (round eyes, worried brows, faint blush, smile with fang). Unit, lint green.

### 2026-12-07 22:40
Settings redesign proposal: a throwaway demo (SettingsDemo, hooked into MainActivity, both put back) shot on the emulator: A, one page of grouped cards with switches and chips in the rows, only lists open a page; B, the old app's list of group pages. Light, dark, Ukrainian, in native/build/screenshots/settings. Asked Fedir which, plus order, dropping passages-only export, dev mode, own reminder times. The settings build task waits. A live session committed the wolf meanwhile; no overlap.

### 2026-12-07 23:05
Fedir, live: settings one page (A) with icons, and rethink the set. Recorded in DESIGNS.md. Second-pass demo in screenshots/settings-2: amber line icons per row; new scripture text size chips, translation for new passages (own-translation list goes), one reminder time, last backup date, feedback row. Chips needed maxLines with minHeight and no baseline alignment; "Сесії" became "Заняття". Asked about the set; the build waits. App unchanged.

### 2026-12-07 23:15
Fedir, live: the second settings set approved with his Ukrainian wording (автоматичне підвищення рівня with no line under it, увімкнути сповіщення, автоматичне визначення зручного часу, головний екран, графік відображає, sign-in line «для збереження історії онлайн», statistics «для налаштування рекомендацій»). Recorded in DESIGNS.md with English counterparts I chose; the question is gone and the settings build task no longer waits. No code.

### 2026-12-07 23:42
Stats redesign proposal, Fedir live: score kept on top, now counting up from last month with "+96" rising in; days card with heatmap and a big calendar button; level bars instead of per-level tiles; records, level-ups, repeating, time last. New day screen: week strip, day numbers, sessions with slipped words. Demo in screenshots/stats-redesign (src kept), app unchanged; asked Fedir. Added his home-bars long-press task after this one. PowerShell `>` corrupts screencap PNGs: pull instead.

### 2026-12-07 23:48
Home bars: the tallest is 136 dp instead of 160. A long press on a trained day's bar opens that day's screen (the old-look DayScreen) with the system long-press tick, off when haptics are off; empty days do not answer. Column math unit-tested; checked on the emulator (Monday opened, empty Tuesday quiet). Review clean. Friction: my BACK on home left the app mid-check.

### 2026-12-07 23:50
Fedir, live: motion in order top to bottom on the stats demo: the score, then the heatmap's cells pop in with a small overshoot (random or a sweep from the oldest week, both recorded in stats-redesign), then the level bars. Nearby-seed hashes gave a diagonal "random"; a seeded Random per cell fixed it. A scheduled session had just committed the home-bars task; I took RUNNING after it. App unchanged.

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
