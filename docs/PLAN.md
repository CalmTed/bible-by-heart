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

- Small screens and bottom room: on a small phone home's week bars run under the bottom menu (the picture, title and bars fit, the picture shrinks first); the test options' buttons sit on the bottom edge with no margin above the system bar; one bottom inset rule for every screen with content at the bottom; emulator check on a small phone profile, light and dark
- Sign-in and register tell right from wrong as the old app did: each field shows whether its value is valid as it is typed (username, email, password, password again), the rule under the field that breaks it, the button active only when all hold; one shared validation with unit tests, the same rules the server checks; en + uk; emulator check
- First day polish: the stats time change shows only when something was trained before this month and reads as (now − before) / before, never "+100%" on day one; a test asked again after a miss shuffles its options; the built-in «Selected» tag shows in the interface language until renamed; scrolled content never runs under the status bar; one wording for days in a row on home, finish and stats; DESIGNS notes the passage list's search, sort and filter at the top as the exception to "low near the thumb" (search is not a priority); unit tests, emulator check from a fresh install
- Language and wording sweep: every en and uk string against VISION's language rule (impersonal: no «спробуй», no gendered «ти просив», «ти ввів», no "Remind you to train?" or "We send"), one pass over both strings.xml; the Турконяк info line in settings says its text is the revised print edition where checked and bible.com elsewhere; en + uk
- Translations and suggestion texts as Fedir chose: English default KJV, ESV second; the suggested passages' texts served by bbh-api as a bundle and fetched lazily, only those needed, instead of shipping in the app (a recommendation is not needed offline: own text can always be typed); VISION's translation rule and its locked Suggestions and Text sources rows updated to match; unit tests, emulator check offline and online
- Builds and servers: every build talks to biblebyheart.app today, so emulator and debug checks create accounts and reports on production; debug builds and the staging workflow's build talk to staging.biblebyheart.app (accounts, reports, texts), the production workflow's build to biblebyheart.app, from one Gradle value the workflows set; a report says which build sent it; unit test for the choice
- Celebration (Fedir): the cup on home's milestone line is minimal, filled, yellow (no brown, no gradient), the same icon on finish; the confetti flies out from where the finger tapped; emulator check, light and dark
- First-open motion (Fedir): on the very first screen the sword starts in the centre as on the loading screen and moves gradually to its place while the text and then the buttons appear one after another, brave and worth the wait but not long, showing the order of things; every other screen hardly noticeable: the passage list adds passages one by one as the recommendations do, training shows its buttons a moment later (only the session's first test), home's graph grows, the picture scales down to its place, the bottom menu moves up; all through the motion engine's one set of values; DESIGNS gets the values; emulator recordings for Fedir
- MILESTONE 0.4.0: native parity; Fedir tests on staging and publishes to production

## After the production release

- Records and milestones: whole numbers only (10 days, 1 month, 6 months, 1 year, 500 days, 2 years, 1000 days; verses and passages learned at levels 5, 20, 50, 100; total time; total repetitions); nothing celebrates "the highest"; the longest-training record only once a second training exists; one shared function for home, finish and stats; Stats keeps no "highest" record, whole-number milestones replace them; unit tests, emulator check
- Developer options: the Developer mode switch opens every level, in every build; buttons "Remove passages" and "Remove history" (this phone only) and "Reset all" (also deletes the account's online data), each asking once; en + uk strings; unit tests, emulator check
- Motion and little-content screens: on the day screen the day's card follows the finger and settles on a spring, the strip moving with it, and a swipe with no day before or after bounces back; the month calendar moves between months gradually under the finger the same way (the next month slides in as it is dragged, settles on a spring, no jump); screens with little content (sign-in, register, password reset and alike) put the inputs in the centre, the main button at the bottom and the background image in the empty space; emulator check
- Calendar month stats (Fedir): the free space under the month calendar shows the stats of the month shown (time, verses, sessions, days trained, counted from the stored day totals through the shared function home's week uses); en + uk strings; unit tests, emulator check with sample data
- Join passages: two passages become one; the first keeps its address and text and takes the other's tags; the other is archived with its history; one shared function with unit tests; in the passage editor a "Join with…" action picks the other passage, shows what stays, asks once, then joins; en + uk strings; emulator check
- Propose the Easter home illustrations, our own drawings: the crown of thorns, and the dove in place of the empty tomb from Easter Sunday to Ascension (Fedir), light and dark demo in screenshots; Fedir decides
- Level 32 "in order", approved by Fedir: the passage cut into phrases, put back in order, a step between picking words (level 3) and typing everything; generator with unit tests, the screen as the other levels look, demo screenshots for Fedir before it is offered by default; en + uk strings; emulator check
- Google sign-in setup guide: a step-by-step instruction, with the why of each step, for Fedir to create the OAuth clients in Google Cloud (Android client per signing key with its SHA-1, the web client id the server checks as audience) and where each value goes; written as docs/GOOGLE_SIGNIN_SETUP.md
- Privacy policy in Ukrainian: bbh-api's static/bible-by-heart-privacy-policy.html is the published page; add a Ukrainian page beside it, faithful to the English one, for Fedir to check
- Research the Play Billing options (one-time, subscription, prices, fees) and write them as one question in QUESTION.md: which features are premium and at what price
- MainActivity holds every disk and network call a screen asks for (about 60 functions in 961 lines): move them into one AppData class in data, leaving MainActivity the lifecycle, intents and back gesture; no behaviour change; unit, lint and device tests green
- Passages that slip come more often (Fedir): training brings the passages with the most errors more frequently (errors used inside only, never shown as a count), as the default train mode's order, and the greeting gets a line saying slipping passages come more often; one shared function with unit tests; en + uk; emulator check
- Spaced repetition: after clean runs a passage's gap grows (1, 3, 7, 14, 30, 60 days…), a slip shortens it; a daily session of about ten minutes takes the due and the weakest, mixed with stronger ones so it never feels like a list of failures; the finish screen says when a passage's gap grew; one shared function with unit tests over months of simulated history; en + uk strings; emulator check
- Text to learn: a quote mark with no pair and a psalm title the translation numbers apart from verse 1 are dropped from the text to learn; one shared function for every level and the bundled suggestion texts; unit tests
- Delete the React Native app: src/, its configs and the Expo workflows go; the scripts that take sharp from its package.json (turkonyakPage.mjs) get their own or go; CLAUDE.md and docs/FILEMAP.md drop the references; only after the production release, when Fedir says so — waits for Fedir
- [api] Rate-limit the unauthenticated text endpoints per IP address, generous (about 300 requests an hour), as the other limited routes; failure tests
- Automatic level-up target: training raises a passage's level by itself, on by default, up to a target; after the first level-up one prompt asks how far ("Only the address" up to level 2, "Word by word" up to 4, 5 for those who want to see what it does); changeable in settings; one shared function with unit tests; en + uk strings; emulator check
- Training days on home in several kinds (week bars, a month heatmap, several months), chosen by itself from how much the person trains (Fedir): few days → week bars, more → a bigger heatmap, missed days not counted against, the bigger view once about a third (34%) of the last period's days were trained; shades and metric from one shared function; unit tests, emulator check with sample data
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
