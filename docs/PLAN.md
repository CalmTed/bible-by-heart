# PLAN — the task queue

> One linear queue. **Take the top task.** Rules:
>
> - One task = one line starting with `- `, at most ~350 characters, no numbers (versions
>   are allowed). The *why* comes from `VISION.md`, not from the line.
> - A task fills a session: related small pieces (one screen, one feature, one repo change
>   and its client) go in one line, so fewer sessions do more each. A task too big for one
>   session is replaced, in place at the top, by as few smaller tasks as it needs.
>   Reordering, splitting and adding tasks is allowed when the flow needs it; say so in the
>   diary. Nothing is ever moved or added above a `STOP` line from below it.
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

- Training keeps its place through rotation and process death: the session's id, its planned tests and where it stands (answers, words put back, typed text, cuts) saved with the screen and rebuilt on restore instead of planned again; checked on the emulator at every level
- Learning hardening on the emulator: a Ukrainian passage at levels 4 and 5 (typed through the keyboard's Ukrainian layout), a whole session each, with a miss, leaving and process death; fix what breaks
- Passage editor: "Train this passage" after picking another level without Save, as Fedir answers — waits for Fedir
- Passage list: sorting works (Fedir found it does nothing on his phone), by address from Genesis to Revelation; Add offers two ways, from the suggestions and by hand, as changed by Fedir in DESIGNS.md; Passage editor: with the keyboard open, the new tag field stays in sight and the screen scrolls far enough to show it
- Training, as changed by Fedir in DESIGNS.md: a sideways swipe opens the previous test (while looking back only the shown dot is wide, the unfinished test's dot only outlined); no "It is …" line for simple errors (level 1 and the like); a missed test comes back one or more tests later, unless it is the last
- Турконяк text: check the bundled text against the current edition, suggested passages first, and update it (Fedir saw "осподи" in 138:1, "Господь мій Пастир" worded wrong)
- MILESTONE 0.3.20: learning end to end (onboarding, adding and editing passages, every level, finish screen); list what to test on the phone
- STOP: Fedir pushes 0.3.20 with `scripts/push-staging.ps1`, tries it on his phone and deletes this line after Wednesday

## After Wednesday: parity with the old app, then the production release

- Home screen: this week's bars of the metric set in settings (verses by default) filling the room between the manger and the toolbar, the summary line under them; the illustration as in the old app (the manger in the Christmas season, the sword the rest of the year), its outline turning to color once today is trained
- Stats and calendar screens
- Reply email for reports: [api] reports keep an optional email and the admin page shows it; the report form offers it, off until the person turns it on
- MILESTONE 0.3.30: home and stats, Fedir tries it on a phone
- Propose a settings redesign to Fedir and wait for approval
- Settings: tests, train modes, translations, statistics, about, log
- Reminders and notifications, opening training from a notification
- Receive shared text: recognize address and text offline (port `parseSharedPassage.ts`, `sanitizeSharedText.ts`)
- Backup: silent snapshot before migrations, export through the share sheet, restore including older versions, and import a backup file exported from the old app
- Accounts: login, register and password reset against bbh-api, tokens stored encrypted; the user settings screen with account, logout and the delete account link
- Gradle workflow for `production` → Play store; it replaces the Expo production workflow
- MILESTONE 0.4.0: native parity; Fedir tests on staging and publishes to production

## After the production release

- Delete the React Native app, its configs and the Expo workflows; update CLAUDE.md
- Heatmap of training days (a column per week, shades by the metric) as the other choice to home's week bars, never both at once; the demo is in `native/build/screenshots/heatmap/`
- Propose the Easter home illustrations, our own drawings: the crown of thorns (his death) and the empty tomb (his resurrection)
- Easter by the Western date: the crown of thorns from several weeks before, the empty tomb until several days after, and the theme red in place of the amber from Good Friday to Easter Sunday
- Google sign-in with the native SDK through `POST /api/user/oauth`; never required
- [api] Untrack `data/test.db` and create it on demand in tests
- Ask Fedir how to rate-limit the unauthenticated text endpoints (per device id?)
- MILESTONE 0.5.0: accounts
- Sync design written into VISION.md: parts, checksums, incremental history, request and response shapes
- Sync server side: [shared] sync types and checksum rules, new tag, Kotlin mirror updated; [api] part get and put, history append and verify, with failure-case tests
- Client sync for settings, passages, tags and train modes behind the compatibility check, incremental history sync with a progress indicator, and the sync status in settings (last sync, manual sync)
- MILESTONE 0.6.0: sync
- Ask Fedir about premium: what is premium, price, research Play Billing options
- Premium: the entitlement in the state and in the bbh-api user record, Play Billing purchase and restore flows, the premium gate
- MILESTONE 0.7.0: premium
- Hardening: whatever the milestones surfaced
- MILESTONE 1.0.0: finished
