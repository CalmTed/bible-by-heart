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

- Navigator keeps the stack through rotation, fold, theme or language change and process death: save it, restore every screen with its state
- Apply the light palette Fedir picks (white, warm) to the theme, its tests and VISION; empty day dots visible on white — waits for Fedir
- Localization: `values` and `values-uk` strings; Russian phone → Ukrainian, other non-Ukrainian phones → English
- Our sqlite layer on `android.database.sqlite`: schema versions, migrations, migration test harness
- Entities for settings, passages, tags, train modes and history: random ids, `updatedAt`, tombstones, append-only history
- Find where the old app stores its data on the device and write down its shape, with sample records
- Migrate the old app's data on first start: passages, tags, settings, train modes, history; check every record arrived; tests
- Port address logic from `src/utils/address.ts` with tests (format, parse, equals, distance, order, verse counts)
- Port passage-text logic from `src/utils/passage.ts` with tests (sentences, words, typeable folding and comparison)
- Port the Bible reference data: book list and order, book names per language, per-translation numbering, book aliases
- Our JSON encoder/decoder with tests
- API client on `HttpURLConnection` mirroring `bbh-shared` types, with the API version compatibility check
- Fetch translation text from bbh-api, cache it on the device, report characters outside the typeable whitelist
- Write Fedir's answers on the open decisions (recommendation data, default translation, offline first launch) into VISION.md — waits for Fedir
- Build the bundled recommendation dataset: popular memory passages per language, with topics and "learned together" links
- Screen skeleton on our navigator: onboarding, home, passage list, passage, training, finish, settings
- Propose the home bottom toolbar to Fedir (one-hand use): its items, look and motion, as demo screenshots
- Onboarding: translation preselected from the phone language, changeable in one tap
- Onboarding passage picker: tap to choose, each choice reorders the next suggestions, add several at once, then start training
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
- Propose an Easter home illustration (empty tomb) to Fedir and wait for approval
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
