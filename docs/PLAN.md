# PLAN — the task queue

> One linear queue. **Take the top task.** Rules:
>
> - One task = one line starting with `- `, at most ~500 characters, no numbers (versions
>   are allowed). The *why* comes from `VISION.md`, not from the line.
> - A task fills a session: a whole feature, or several related fixes (one screen, one area,
>   one repo change and its client) in one line, so fewer sessions do more each. Never a
>   task for one label or one string: fold it into the task of its area. A task too big for
>   one session is replaced, in place at the top, by as few smaller tasks as it needs.
>   Reordering, splitting and adding tasks is allowed when the flow needs it; say so in the
>   diary. Nothing is ever moved or added above a `STOP` line from below it.
> - The top task is always doable. A task that waits for Fedir or another session moves
>   down, ending in ` — waits for Fedir`; its question is in `.claude/state/QUESTION.md`.
> - `[api]` / `[shared]` mark work in the other repos.
> - `- MILESTONE <version>: …` lines mark a developer build for Fedir to try on a device.
>   Doing one means: set the version, make sure everything builds, list what to test,
>   then stop and tell Fedir.
> - `- STOP …` is a hard stop. A session that finds it on top does no work: it deletes
>   `RUNNING`, reports that the queue is stopped, and ends. Only Fedir deletes a STOP line.
> - A finished task is deleted by `scripts/commit-task.ps1`, which also uses it as the
>   commit message. Never delete or edit the top task by hand after finishing it.

---

## Until Wednesday: learning works end to end, then stop

- Sample data and one-class device runs: `scripts/emulator.ps1 seed <months>` fills the debug app's own database with realistic passages and history (from the generator in androidTest `LongUseSimulation`), so emulator checks reach home, stats, finish, calendar and day with data; DeviceTestRunner runs one class when given `-e class`; never in release builds; CODING_RULES names the seed; emulator check of home, stats and finish with three months of data
- Greeting and pictures: finish the greeting screen («Привіт», offline first, icons for what it is and what it is not); no placeholder pictures anywhere: where no drawing exists the content sits in the centre, and the report screen's wolf goes with `scripts/reportWolf.mjs`; en + uk strings; light and dark emulator screenshots
- Speed with years of history: home, stats, calendar, day, finish, the training plan, results and reminders stop reading and parsing every history row (on the emulator ~0.5 s per screen after 3 steady years, ~1.6 s after 2 heavy ones; old-app users bring years with the move); per-day totals kept as tests are stored and rebuilt by a migration, per-session and per-day reads by index; `LongUseSimulation` shows each load under 100 ms at 5 years
- Passage editor, approved but not built: repeat every N days with − and + and the next date under it; About this passage at the end (added, last trained, how often and how long, when each level was reached); the words that slip most softly marked in the text and one line "Often mixed up with …", never a count; en + uk strings; unit tests, emulator check with sample data
- First day polish: the stats time change shows only when something was trained before this month and reads as (now − before) / before, never "+100%" on day one; a test asked again after a miss shuffles its options; the built-in «Selected» tag shows in the interface language until renamed; scrolled content never runs under the status bar; one wording for days in a row on home, finish and stats; DESIGNS notes the passage list's search, sort and filter at the top as the exception to "low near the thumb" (search is not a priority); unit tests, emulator check from a fresh install
- Language and wording sweep: every en and uk string against VISION's language rule (impersonal: no «спробуй», no gendered «ти просив», «ти ввів», no "Remind you to train?" or "We send"), one pass over both strings.xml; the Турконяк info line in settings says its text is the revised print edition where checked and bible.com elsewhere; en + uk
- Translations and suggestion texts as Fedir chose: English default KJV, ESV second; the suggested passages' texts served by bbh-api as a bundle and fetched lazily, only those needed, instead of shipping in the app (a recommendation is not needed offline: own text can always be typed); VISION's translation rule and its locked Suggestions and Text sources rows updated to match; unit tests, emulator check offline and online
- Builds and servers: every build talks to biblebyheart.app today, so emulator and debug checks create accounts and reports on production; debug builds and the staging workflow's build talk to staging.biblebyheart.app (accounts, reports, texts), the production workflow's build to biblebyheart.app, from one Gradle value the workflows set; a report says which build sent it; unit test for the choice
- MILESTONE 0.4.0: native parity; Fedir tests on staging and publishes to production

## After the production release

- Records and milestones: whole numbers only (10 days, 1 month, 6 months, 1 year, 500 days, 2 years, 1000 days; verses and passages learned at levels 5, 20, 50, 100; total time; total repetitions); nothing celebrates "the highest"; the longest-training record only once a second training exists; one shared function for home, finish and stats; Stats keeps no "highest" record, whole-number milestones replace them; unit tests, emulator check
- Developer options: the Developer mode switch opens every level, in every build; buttons "Remove passages" and "Remove history" (this phone only) and "Reset all" (also deletes the account's online data), each asking once; en + uk strings; unit tests, emulator check
- Motion and little-content screens: on the day screen the day's card follows the finger and settles on a spring, the strip moving with it, and a swipe with no day before or after bounces back; the month calendar moves between months gradually under the finger the same way (the next month slides in as it is dragged, settles on a spring, no jump); screens with little content (sign-in, register, password reset and alike) put the inputs in the centre, the main button at the bottom and the background image in the empty space; emulator check
- Calendar week stats (Fedir): the free space under the month calendar shows the stats of the opened week (time, verses, sessions, days trained, as home's week summary counts them through its shared function); en + uk strings; unit tests, emulator check with sample data
- Join passages: two passages become one; the first keeps its address and text and takes the other's tags; the other is archived with its history; one shared function with unit tests; in the passage editor a "Join with…" action picks the other passage, shows what stays, asks once, then joins; en + uk strings; emulator check
- Propose the Easter home illustrations, our own drawings: the crown of thorns and the dove (Fedir: "Dove it is"), light and dark demo in screenshots; Fedir decides — waits for Fedir
- Level 32 "in order", approved by Fedir: the passage cut into phrases, put back in order, a step between picking words (level 3) and typing everything; generator with unit tests, the screen as the other levels look, demo screenshots for Fedir before it is offered by default; en + uk strings; emulator check
- Google sign-in setup guide: a step-by-step instruction, with the why of each step, for Fedir to create the OAuth clients in Google Cloud (Android client per signing key with its SHA-1, the web client id the server checks as audience) and where each value goes; written as docs/GOOGLE_SIGNIN_SETUP.md
- Privacy policy in Ukrainian: bbh-api's static/bible-by-heart-privacy-policy.html is the published page; add a Ukrainian page beside it, faithful to the English one, for Fedir to check
- Research the Play Billing options (one-time, subscription, prices, fees) and write them as one question in QUESTION.md: which features are premium and at what price
- MainActivity holds every disk and network call a screen asks for (about 60 functions in 961 lines): move them into one AppData class in data, leaving MainActivity the lifecycle, intents and back gesture; no behaviour change; unit, lint and device tests green
- Less known first (Fedir): training takes the passages known least first (lowest level, then the longest untrained), as the default train mode's order, and the greeting gets a line saying so; one shared function with unit tests; en + uk; emulator check — waits for Fedir
- Spaced repetition: after clean runs a passage's gap grows (1, 3, 7, 14, 30, 60 days…), a slip shortens it; a daily session of about ten minutes takes the due and the weakest, mixed with stronger ones so it never feels like a list of failures; the finish screen says when a passage's gap grew; one shared function with unit tests over months of simulated history; en + uk strings; emulator check
- Text to learn: a quote mark with no pair and a psalm title the translation numbers apart from verse 1 are dropped from the text to learn; one shared function for every level and the bundled suggestion texts; unit tests
- Delete the React Native app: src/, its configs and the Expo workflows go; the scripts that take sharp from its package.json (reportWolf.mjs, turkonyakPage.mjs) get their own or go; CLAUDE.md and docs/FILEMAP.md drop the references; only after the production release, when Fedir says so — waits for Fedir
- [api] Rate-limit the unauthenticated text endpoints per IP address, generous (about 300 requests an hour), as the other limited routes; failure tests
- Automatic level-up target: training raises a passage's level by itself, on by default, up to a target; after the first level-up one prompt asks how far ("Only the address" up to level 2, "Word by word" up to 4, 5 for those who want to see what it does); changeable in settings; one shared function with unit tests; en + uk strings; emulator check
- Training days on home in several kinds (week bars, a month heatmap, several months), shades and metric from one shared function, the switch as Fedir chooses; emulator check — waits for Fedir
- Easter: one shared function gives Western Easter Sunday for a year and the show windows: the crown of thorns through Holy Week (Palm Sunday to Saturday), the Easter picture from Easter Sunday for 40 days to Ascension (unit tests over several years); the illustrations on home in those windows once drawn; red in place of amber from Good Friday to Easter Sunday; emulator check
- Турконяк: the 84 suggested passages no photo shows, read by a session from Fedir's photos of those pages (by eye, not OCR), into the bundled texts — waits for Fedir
- Google sign-in, server: [shared] request and response types with the Kotlin mirror; [api] POST /api/user/oauth verifies the Google ID token (RS256, signature, issuer, audience, expiry) before reading any claim and issues the session through issueUserSession; failure tests — waits for Fedir (the OAuth clients from the setup guide)
- Google sign-in, app: on sign-in and register through the native SDK, never required; token stored encrypted as the other accounts; en + uk strings; emulator check — waits for Fedir
- Sync design: draft the parts, checksums, incremental history and request and response shapes as a new section of VISION for Fedir to approve; the sync lines below wait for that approval
- Sync, server: [shared] sync types and checksum rules, new tag, Kotlin mirror; [api] part get and put for settings and passages (checksum checked on put) and history append and verify (append-only, duplicates refused); failure tests for a wrong checksum, a stale updatedAt, an unknown part — waits for Fedir
- Sync, app, records: the phone checks the server's version first; settings, passages and tags sync with updatedAt, tombstones for deletions, a hidden tag stays stored, last write wins per record; tests against the fake server — waits for Fedir
- Sync, app, history and status: history syncs incrementally with a progress indicator that never blocks the screen; settings show the last sync time and a manual sync at the top with the account row; en + uk strings; tests, emulator check — waits for Fedir
- MILESTONE 0.6.0: sync
- Premium, entitlement: [api] entitlement on the user record and its endpoint, granted only after a verified purchase token; in the device state with its migration and test, restored from the server when signed in; failure tests — waits for Fedir
- Premium, purchase: Play Billing buy and acknowledge, the server verifies the token, a failed or cancelled purchase is calm and changes nothing; restore after a reinstall or on a new phone; the calm premium card on the features Fedir named, never blocking learning, history or backup; tests against fake billing — waits for Fedir
- MILESTONE 0.7.0: premium
- Hardening, data: restore every old backup kind (passages-only, full, older versions) on the emulator and check each record against its source; [api] the Хоменко psalms lose verse 1: restore those twelve whole psalms and return them to the Хоменко picker
- Hardening, screens and speed: layouts on a small phone and a tablet or foldable profile (fix overflow and cut-off text, light and dark screenshots); the benchmark build within the budgets (cold start 500 ms, frames 16 ms) with five years of sample history; accessibility (every control has a TalkBack label, every screen works at the largest system font); the diary's nits since 0.4.0 that break a rule in VISION
- Play listing and privacy: English and Ukrainian store texts and screenshots prepared; the published privacy policy (bbh-api static page, both languages) brought up to accounts, sync and purchases for Fedir to edit; Fedir uploads, the AI never publishes
- MILESTONE 1.0.0: finished
