# PLAN — the task queue

> One linear queue. **Take the top task.** Rules:
>
> - One task = one line starting with `- `, at most ~200 characters, no numbers (versions
>   are allowed). The *why* comes from `VISION.md`, not from the line.
> - A task too big for one session or one line is replaced, in place at the top, by several
>   smaller tasks. Reordering, splitting and adding tasks is allowed when the flow needs it;
>   say so in the diary. Nothing is ever moved or added above a `STOP` line from below it.
> - `[api]` / `[shared]` mark work in the other repos. A line starting with `Ask Fedir` means:
>   ask, stop, and wait.
> - `- MILESTONE <version>: …` lines mark a developer build for Fedir to try on a device.
>   Doing one means: set the version, make sure everything builds, list what to test,
>   then stop and tell Fedir.
> - `- STOP …` is a hard stop. A session that finds it on top does no work: it deletes
>   `RUNNING`, reports that the queue is stopped, and ends. Only Fedir deletes a STOP line.
> - A finished task is deleted by `scripts/commit-task.ps1`, which also uses it as the
>   commit message. Never delete or edit the top task by hand after finishing it.

---

## Until Wednesday: learning works end to end, then stop

- Level 20 screen, as approved in DESIGNS.md: the verse in the card, "Pick the address ›" opens the address picker as a sheet without the translation row, "Check John 3:16"
- Level 21 screen, as approved in DESIGNS.md: the address large on top, the field above the keyboard, at most three matching passages from two letters, the typed part in bold amber
- Level sheet, as changed by Fedir in DESIGNS.md: another level replaces the test once and its answer counts; levels up to 2 can be picked; the step-back line after a third miss
- Level 30 screen, as approved in DESIGNS.md
- Level 40 and 50 screens: exact typing with the typeable comparison, as approved in DESIGNS.md
- Training session: pick passages by train mode, filters and due date; run tests; write history; level up and down
- Train one passage: start a session from a passage's screen with just that passage; counts toward history and streak
- Finish screen, as approved in DESIGNS.md: time, days in a row, level-ups offered at once, what needs repeating, never error counts
- Learning hardening: a whole session at every level on the emulator, long passages, Ukrainian, leaving and process death mid-session; fix what breaks
- Test that no screen renders an error count
- Passage list: sorting works (Fedir found it does nothing on his phone); by address it goes from Genesis to Revelation
- Passage editor: with the keyboard open, the new tag field stays in sight and the screen scrolls far enough to show it
- Турконяк text: check the bundled text against the current edition, suggested passages first, and update it (Fedir saw "осподи" in 138:1, "Господь мій Пастир" worded wrong)
- MILESTONE 0.3.20: learning end to end (onboarding, adding and editing passages, every level, finish screen); list what to test on the phone
- STOP: Fedir pushes 0.3.20 with `scripts/push-staging.ps1`, tries it on his phone and deletes this line after Wednesday

## After Wednesday: parity with the old app, then the production release

- Home screen: this week's bars of the metric set in settings (verses by default) filling the room between the manger and the toolbar, the summary line under them
- Stats and calendar screens
- [api] Reports keep an optional email for a reply; the admin page shows it
- Report form: an optional email for a reply, off until the person turns it on
- Home illustration as in the old app: the manger in the Christmas season, the sword the rest of the year; the outline turns to color once today is trained
- MILESTONE 0.3.30: home and stats, Fedir tries it on a phone
- Propose a settings redesign to Fedir and wait for approval
- Settings: tests, train modes, translations, statistics, about, log
- Reminders and notifications, opening training from a notification
- Receive shared text: recognize address and text offline (port `parseSharedPassage.ts`, `sanitizeSharedText.ts`)
- Backup: silent snapshot before migrations, export through the share sheet, restore including older versions
- Import a backup file exported from the old app
- Login, register and password reset against bbh-api; tokens stored encrypted
- User settings screen: account, logout, delete account link
- Gradle workflow for `production` → Play store; it replaces the Expo production workflow
- MILESTONE 0.4.0: native parity; Fedir tests on staging and publishes to production

## After the production release

- Delete the React Native app, its configs and the Expo workflows; update CLAUDE.md
- Heatmap of training days (a column per week, shades by the metric) as the other choice to home's week bars, never both at once; the demo is in `native/build/screenshots/heatmap/`
- Propose the Easter home illustrations, our own drawings: the crown of thorns (his death) and the empty tomb (his resurrection)
- Home illustration at Easter by the Western date: the crown of thorns from several weeks before, the empty tomb until several days after
- Theme at Easter: red in place of the amber from Good Friday to Easter Sunday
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
