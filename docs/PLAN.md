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

- Onboarding picker: views as in DESIGNS.md (switch A, For you, Topics, All in Bible order without book headings or an "in Bible order" label, a separate "Add your own")
- Onboarding picker cards as in DESIGNS.md: closer to the old card, smaller text, our own add and check icons, no amber in the opened text
- Address picker as in DESIGNS.md: translation first, books in the translation's language, everything on one screen, range by a second tap
- Passage editor as in DESIGNS.md: address, translation, fetched or typed text, tags, Save and the discard question, level selector lower
- Passage list: add opens the passage editor, a tap opens a passage in it, archive and delete there; simple, no new filters or search
- Onboarding picker: "Add your own" opens the passage editor, and the passage joins the chosen ones
- Level 10 and 11 screens, as approved in DESIGNS.md
- Level 20 and 21 screens, as approved in DESIGNS.md, with the address picker as a sheet
- Level 30 screen, as approved in DESIGNS.md
- Level 40 and 50 screens: exact typing with the typeable comparison, as approved in DESIGNS.md
- Training session: pick passages by train mode, filters and due date; run tests; write history; level up and down
- Train one passage: start a session from a passage's screen with just that passage; counts toward history and streak
- Finish screen, as approved in DESIGNS.md: time, days in a row, level-ups offered at once, what needs repeating, never error counts
- Learning hardening: a whole session at every level on the emulator, long passages, Ukrainian, leaving and process death mid-session; fix what breaks
- Test that no screen renders an error count
- MILESTONE 0.3.20: learning end to end (onboarding, adding and editing passages, every level, finish screen); list what to test on the phone
- STOP: Fedir pushes 0.3.20 with `scripts/push-staging.ps1`, tries it on his phone and deletes this line after Wednesday

## After Wednesday: parity with the old app, then the production release

- Home screen: this week's bars of the metric set in settings (verses by default) filling the room between the manger and the toolbar, the summary line under them
- Stats and calendar screens
- Passage list: sorting by address goes from Genesis to Revelation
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
