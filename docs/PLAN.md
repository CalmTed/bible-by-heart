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

- Install the Android SDK (command-line tools, platform, build-tools, emulator, a system image) and record the paths in CODING_RULES.md
- Create the `native/` Gradle project: Kotlin, Android SDK only, no AndroidX, app id `com.CalmTed.bibleByHeart`, version from the existing line; a debug APK builds
- `scripts/emulator.ps1`: start the emulator, install the build, launch, tap/swipe/type by command, save screenshots for visual checks
- Benchmark harness: cold-start time and frame timings of a release-like build on the emulator, printed as numbers
- Ask Fedir for the upload keystore location; sign release builds from environment variables, never from files in the repo
- Gradle GitHub Actions workflow for `staging` → Play internal track, signing from secrets; it replaces the Expo staging workflow
- Our executor: background work and posting results to the main thread, with tests
- Animation engine core: frame clock, spring physics, interruptible animated values, with tests
- Gesture tracking: drag with velocity hand-off to springs, horizontal and vertical, interruptible
- Propose a visual direction (palette, type, shapes, motion) to Fedir as a demo screen with screenshots and wait for approval
- Theme in one place: colors, typography, shapes, spacing, motion values, dark and light
- UI kit basics: text, button, input, list row, card, built on platform Views with the theme
- Navigator: screens as a stack, part-by-part spatial transitions, back gesture, measured at full frame rate
- Localization: `values` and `values-uk` strings; Russian phone → Ukrainian, other non-Ukrainian phones → English
- Our sqlite layer on `android.database.sqlite`: schema versions, migrations, migration test harness
- Entities for settings, passages, tags, train modes and history: random ids, `updatedAt`, tombstones, append-only history
- Port address logic from `src/utils/address.ts` with tests (format, parse, equals, distance, order, verse counts)
- Port passage-text logic from `src/utils/passage.ts` with tests (sentences, words, typeable folding and comparison)
- Port the Bible reference data: book list and order, book names per language, per-translation numbering, book aliases
- Our JSON encoder/decoder with tests
- API client on `HttpURLConnection` mirroring `bbh-shared` types, with the API version compatibility check
- Fetch translation text from bbh-api, cache it on the device, report characters outside the typeable whitelist
- Ask Fedir the open decisions in VISION.md: recommendation data source, default translation per language, offline first launch
- Build the bundled recommendation dataset: popular memory passages per language, with topics and "learned together" links
- Screen skeleton on our navigator: onboarding, home, passage list, passage, training, finish, settings
- Onboarding: translation preselected from the phone language, changeable in one tap
- Onboarding passage picker: tap to choose, each choice reorders the next suggestions, add several at once, then start training
- MILESTONE 0.3.20: first native developer build (onboarding, passages stored), Fedir tries it on a phone
- Passage list screen with tags and filters
- Address picker: translation first, books named in the translation's language, whole-chapter selection
- Passage editor: translation, address, fetched or typed text, tags
- Port the level 10 and 11 test generators from `src/utils/generateTests/` with tests
- Port the level 20 and 21 test generators with tests
- Port the level 30 test generator with tests
- Port the level 40 and 50 test generators with tests
- Level 10 and 11 screens
- Level 20 and 21 screens
- Level 30 screen
- Level 40 and 50 screens: exact typing with the typeable comparison
- Training session: pick passages by train mode, filters and due date; run tests; write history; level up and down
- Train one passage: start a session from a passage's screen with just that passage; counts toward history and streak
- MILESTONE 0.3.30: training works end to end, Fedir tries it on a phone
- Port the stats engine from `src/utils/getStats.ts` with tests: streak, active-day averages, timezone and DST cases
- Finish screen: what was trained, time, level-ups, what needs repeating, never error counts; offer a level-up when earned
- Home screen: week activity graph plus changing records (best streak, passages mastered, recent level-ups)
- Stats and calendar screens
- Test that no screen renders an error count
- MILESTONE 0.3.40: stats and finish screen, Fedir tries it on a phone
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
