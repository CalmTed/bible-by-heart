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



- Accounts by email code, server cleanup (Fedir): [shared] [api] the password, register and reset calls, the reset web page and the password columns go (no migration: nobody is registered yet), the Kotlin mirror drops their types and endpoints; the review account signs in only by its code; failure tests
- iOS docs and tools (Fedir, see docs/IOS_PLAN.md): fold IOS_PLAN into VISION, CODING_RULES (Swift section), CLAUDE.md and FILEMAP, delete it; write docs/MAC_SETUP.md for Fedir (Remote Login, SSH key, ~/.ssh/config bbh-mac, Xcode signed in, API key, simulator, self-hosted runner in its own user, push-only); install Swift for Windows (allowed); scripts/mac.ps1; the commit script runs Windows Swift tests for ios/ and mac.ps1 test when the Mac answers
- iOS foundation: ios/Core Swift package (Foundation only, built and tested on Windows) and the ios/App Xcode project (UIKit in code, folder references, com.CalmTed.bibleByHeart, iOS 16, iPhone, layouts that stretch on wide screens); theme, JSON, task executor, navigator, motion engine, first kit widgets; the fixtures exporter in the Kotlin tests and the Swift side reading them
- iOS data: records, storage behind a protocol (sqlite on iOS, an in-memory twin for Windows tests), schema and migrations, backup export and restore, a backup test both ways with Android
- iOS address, text, translations and API client (sign-in by email code only) against the shared fixtures
- iOS old data: moving the Expo app's data and session on first start, record by record, as oldapp on Android
- iOS onboarding and suggestions
- iOS passages: list, filter, editor, tags, join
- iOS training, plan and levels 1–2
- iOS training, levels 3–5 and address tests
- iOS training, finish, results, history, spaced gaps
- iOS home
- iOS stats: screen, records, milestones, calendar and day screen
- iOS settings, reminders, reports, account (email code), share extension, universal links ([api] the apple-app-site-association file)
- iOS sign in with Apple and Google (Fedir): [shared] [api] provider "apple" in the oauth endpoint, Apple's identity token checked (RS256 against Apple's keys, issuer, audience, expiry, nonce), the Apple token revoked when the account is deleted, failure tests; iOS: the Apple button (AuthenticationServices) and Google through ASWebAuthenticationSession with PKCE (no Google package), en + uk; the keys Fedir must make go to QUESTION.md
- iOS delivery: .github/workflows for the Mac's self-hosted runner, push only (staging → TestFlight, production → upload and submit for review, Fedir presses Release), scripts/appStoreSubmit.mjs with en + uk "What's new", build numbers as Play; App Store texts en + uk, privacy labels, screenshots plan
- MILESTONE iOS: first build on the Mac: compile and fix the UIKit layer, simulator run of every screen, screenshots, then a staging push to TestFlight for Fedir's friend — waits for Fedir

- STOP WAIT FOR PUBLICATION

- Account, after signing in (Fedir): the user button updates at once, not only when the screen is opened again (and every other place that shows the account); the account block in settings looks like the hero on top, with a place for a picture and the email hidden like asad*@asd.asd; the name can be changed if bbh-api allows it (its edit call takes a title, not the user name, so far); a test that fails without the fix, en + uk, emulator check
- Screens, motion and training (Fedir): the little opening animation runs every time a screen is opened, not only the first; after a test is completed the whole passage text is shown; one shared function each, emulator check
- Level 32 offered by default for longer passages (Fedir): level 3 asks it by chance beside the missing words when the passage is long enough for phrases, out of developer mode; the line of the missing phrase stays a single line; unit tests, emulator check
- Delete the React Native app: src/, its configs and the Expo workflows go; the scripts that take sharp from its package.json (turkonyakPage.mjs) get their own or go; CLAUDE.md and docs/FILEMAP.md drop the references; only after the production release, when Fedir says so — waits for Fedir
- [api] Admin panel, a serious redesign (Fedir): a desktop browser layout, not a phone bottom menu; opens on a dashboard; the recommendations page reworked; live updates for feedback too; answer a report by email from the bbh address; failure tests
- Sounds in the app (Fedir gives the sounds later) — waits for Fedir
- [api] Text endpoints: GET /api/translation/getPassage made faster (Fedir; measure first, then fix the measured cause); rate-limit the unauthenticated text endpoints per IP address, generous (about 300 requests an hour), as the other limited routes; failure tests
- Automatic level-up target: training raises a passage's level by itself, on by default, up to a target; after the first level-up one prompt asks how far ("Only the address" up to level 2, "Word by word" up to 4, 5 for those who want to see what it does); changeable in settings; one shared function with unit tests; en + uk strings; emulator check
- Training days on home in several kinds (week bars, a month heatmap, several months), chosen by itself from how much the person trains (Fedir): few days → week bars, more → a bigger heatmap, missed days not counted against, the bigger view once about a third (34%) of the last period's days were trained; shades and metric from one shared function; unit tests, emulator check with sample data; home's training days refresh when the app is opened or resumed after midnight, and a training started within 5 minutes before midnight counts for the day it started (Fedir)
- Easter: one shared function gives Western Easter Sunday for a year and the show windows: the crown of thorns through Holy Week (Palm Sunday to Saturday), Easter week (Easter Sunday to the next Saturday) (unit tests over several years); on home the crown of thorns (drawn in ui/art) through Holy Week, the empty tomb (the cave: the old app's picture from src/svg if there is one, else our own drawing shown to Fedir first) through Easter week, the usual picture a week after Easter; no dove (Fedir); red in place of amber from Good Friday to Easter Sunday; emulator check

- Sync design: draft the parts, checksums, incremental history and request and response shapes as a new section of VISION for Fedir to approve; the sync lines below wait for that approval
- Sync, server: [shared] sync types and checksum rules, new tag, Kotlin mirror; [api] part get and put for settings and passages (checksum checked on put) and history append and verify (append-only, duplicates refused); failure tests for a wrong checksum, a stale updatedAt, an unknown part — waits for Fedir
- Sync, app, records: the phone checks the server's version first; settings, passages and tags sync with updatedAt, tombstones for deletions, a hidden tag stays stored, last write wins per record; tests against the fake server — waits for Fedir
- Sync, app, history and status: history syncs incrementally with a progress indicator that never blocks the screen; settings show the last sync time and a manual sync at the top with the account row; en + uk strings; tests, emulator check — waits for Fedir
- MILESTONE 0.6.0: sync
- Premium, entitlement: [api] entitlement on the user record and its endpoint, granted only after a verified purchase token; in the device state with its migration and test, restored from the server when signed in; failure tests — waits for Fedir
- Premium, purchase: Play Billing Library (allowed by Fedir, behind one small class) buy and acknowledge, the server verifies the token, a failed or cancelled purchase is calm and changes nothing; restore after a reinstall or on a new phone; the calm premium card on the features Fedir named, never blocking learning, history or backup; tests against fake billing — waits for Fedir
- MILESTONE 0.7.0: premium
- Hardening, data: restore every old backup kind (passages-only, full, older versions) on the emulator and check each record against its source; [api] the Хоменко psalms lose verse 1: restore those twelve whole psalms and return them to the Хоменко picker
- Hardening, screens and speed: layouts on several phone sizes (small, large) and a tablet or foldable profile, and on several Android versions (emulator images from the oldest supported to the newest) (Fedir) (fix overflow and cut-off text, light and dark screenshots); the benchmark build within the budgets (cold start 500 ms, frames 16 ms) with five years of sample history; accessibility (every control has a TalkBack label, every screen works at the largest system font); the diary's nits since 0.4.0 that break a rule in VISION
- Play listing and privacy: English and Ukrainian store texts and screenshots prepared; the published privacy policy (bbh-api static page, both languages) brought up to accounts, sync and purchases for Fedir to edit; Fedir uploads, the AI never publishes
- MILESTONE 1.0.0: finished
