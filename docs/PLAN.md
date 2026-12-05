# PLAN — the task queue

> One linear queue. **Take the top task.** Rules:
>
> - One task = one line starting with `- `, at most ~200 characters, no numbers (versions
>   are allowed). The *why* comes from `VISION.md`, not from the line.
> - A task too big for one session or one line is replaced, in place at the top, by several
>   smaller tasks. Reordering, splitting and adding tasks is allowed when the flow needs it;
>   say so in the diary.
> - `[api]` / `[shared]` mark work in the other repos. A line starting with `Ask Fedir` means:
>   ask, stop, and wait.
> - `- MILESTONE <version>: …` lines mark a developer build for Fedir to try on a device.
>   Doing one means: set the version, make sure everything builds, list what to test,
>   then stop and tell Fedir.
> - A finished task is deleted by `scripts/commit-task.ps1`, which also uses it as the
>   commit message. Never delete or edit the top task by hand after finishing it.

---

- [api] Serve the public-domain KJV (eBible.org `eng-kjv`, converted by a Node script) as a translation, normalized to the typeable whitelist like the others
- On an old-data migration miss, a calm screen with Try again and Send a report (share sheet), EN and UK; the old data is never deleted
- When only the old app's day-old copy could be read: move it, keep the day streak, then a short calm note with the copy's date and Send a report, EN and UK
- Cache ESV text on the device too: at most 500 verses and half of any one book; past that fetch, or free room by dropping archived passages' ESV text
- Bundle the suggested passages' text in Турконяк, Синодальний and KJV for an offline first launch
- Propose the home bottom toolbar to Fedir (one-hand use): its items, look and motion, as demo screenshots
- Onboarding: translation preselected from the phone language, changeable in one tap
- Onboarding passage picker: tap to choose, each choice reorders the next suggestions, add several at once, then start training
- [api] Feedback: an endpoint that keeps a person's report (their text, the screen, app and Android version), no account needed, rate-limited
- [api] Bare-bones admin page listing the reports, behind a password from the env file and a one-time-code second factor
- Report button (bug icon) on almost every screen: a short form that sends the report, kept on the phone and sent later when offline, EN and UK
- MILESTONE 0.3.20: first native developer build (onboarding, passages stored), Fedir tries it on a phone
- Passage list screen with tags and filters
- Propose the address picker's flow to Fedir (its look stays) and wait for approval
- Address picker: translation first, books named in the translation's language, whole-chapter selection
- Propose a passage editor redesign to Fedir and wait for approval
- Passage editor: translation, address, fetched or typed text, tags
- Port the level 10 and 11 test generators from `src/utils/generateTests/` with tests
- Port the level 20 and 21 test generators with tests
- Port the level 30 test generator with tests
- Port the level 40 and 50 test generators with tests
- Propose a redesign of the training wrapper and level screens to Fedir and wait for approval
- Level 10 and 11 screens
- Level 20 and 21 screens
- Level 30 screen
- Level 40 and 50 screens: exact typing with the typeable comparison
- Training session: pick passages by train mode, filters and due date; run tests; write history; level up and down
- Train one passage: start a session from a passage's screen with just that passage; counts toward history and streak
- MILESTONE 0.3.30: training works end to end, Fedir tries it on a phone
- Port the stats engine from `src/utils/getStats.ts` with tests: streak, active-day averages, timezone and DST cases
- Propose a finish screen redesign to Fedir and wait for approval
- Finish screen: what was trained, time, level-ups, what needs repeating, never error counts; offer a level-up when earned
- Home illustration: port the manger from `src/svg/manger.tsx` with gentle movement
- Home screen: week activity graph plus changing records (best streak, passages mastered, recent level-ups)
- Stats and calendar screens
- Propose seasonal home illustrations, our own drawings after Fedir's references: Easter (empty tomb, rolled stone, green hill, sunrise) and Good Friday (crown of thorns around a cross, purple)
- Test that no screen renders an error count
- MILESTONE 0.3.40: stats and finish screen, Fedir tries it on a phone
- Propose a settings redesign to Fedir and wait for approval
- Settings: tests, train modes, translations, statistics, about, log
- Reminders and notifications, opening training from a notification
- Receive shared text: recognize address and text offline (port `parseSharedPassage.ts`, `sanitizeSharedText.ts`)
- Backup: silent snapshot before migrations, export through the share sheet, restore including older versions
- Ask Fedir whether importing the old app's backup file is wanted
- Login, register and password reset against bbh-api; tokens stored encrypted
- User settings screen: account, logout, delete account link
- Gradle workflow for `production` → Play store; it replaces the Expo production workflow
- Delete the React Native app, its configs and the Expo workflows; update CLAUDE.md
- MILESTONE 0.4.0: native parity, Fedir tests and publishes
- Google sign-in with the native SDK through `POST /api/user/oauth`; never required
- [api] Untrack `data/test.db` and create it on demand in tests
- Ask Fedir how to rate-limit the unauthenticated text endpoints (per device id?)
- MILESTONE 0.5.0: accounts
- Sync design written into VISION.md: parts, checksums, incremental history, request and response shapes
- [shared] Sync types and checksum rules, new tag, Kotlin mirror updated
- [api] Sync endpoints: part get and put, history append and verify, with failure-case tests
- Client sync for settings, passages, tags and train modes, behind the compatibility check
- Client incremental history sync with a progress indicator
- Sync status in settings: last sync, manual sync
- MILESTONE 0.6.0: sync
- Ask Fedir about premium: what is premium, price, research Play Billing options
- Entitlement in the state and in the bbh-api user record
- Play Billing purchase and restore flows, premium gate
- MILESTONE 0.7.0: premium
- Hardening: whatever the milestones surfaced
- MILESTONE 1.0.0: finished
