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

- Stats page redesign, second part: Records (with the next milestone and its bar), Recent level-ups, Worth repeating soon with "Repeat these…", and a tap on a level bar opening that level's passages
- Day screen redesign as `DESIGNS.md` records: week strip (tap or swipe to move), date and "Day N in a row", the day's score, minutes and verses card, the day's record, "Rose a level", each session with its passages, levels and minutes, slipped words with "Worth repeating soon" and one repeat button
- Settings: scripture text size (three "A" chips, applied wherever scripture text is shown) and translation for new passages (a list page; the editor starts new passages in it), as `DESIGNS.md` records
- Settings: train modes page (list, add, edit, delete, which one a session starts with), ported from `TrainModesSettingsScreen.tsx`, reached from the Training group
- Settings: developer mode behind the password in About, and the log page (list, export, clear) ported from `LogSettingsScreen.tsx`; developer mode also opens the design preview, which the settings page no longer leads to
- Reminders and notifications, opening training from a notification
- Receive shared text: recognize address and text offline (port `parseSharedPassage.ts`, `sanitizeSharedText.ts`)
- Backup: silent snapshot before migrations, export through the share sheet, restore including older versions, and import a backup file exported from the old app
- Accounts: login, register and password reset against bbh-api, tokens stored encrypted; the user settings screen with account, logout and the delete account link
- Gradle workflow for `production` → Play store; it replaces the Expo production workflow
- update all illustrations, use: C:\Users\fedir\Desktop\home-artwork\kotlin. Make it animate on tap with haptic feedback. Improve animation if you can.
- Турконяк paper photos, tools: `scripts/turkonyakPhotos.mjs` crops each column of the photos in "C:\Users\fedir\Desktop\bible text" (sharp, grayscale, normalised) into `native/build/bible-photos/`, OCRs them with Tesseract (`C:\Program Files\Tesseract-OCR`, `--tessdata-dir C:\Users\fedir\tessdata -l ukr --psm 6`), writes `scripts/turkonyak-photos.json` (each photo's book and verse range), and lists OCR words that differ from bbh-api's ukr-turk.json per chapter
- Турконяк paper photos 1–25 (by file name): every whole chapter visible on them, read against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes); fix words, letters, word order and punctuation to match the paper (ignore italics, dash and apostrophe shapes); prefer fixing whole chapters to single verses; rerun `bundleSuggestionTexts.mjs`; mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 26–50 (by file name): every whole chapter on them against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes), words and punctuation only, whole chapters over single verses; rebundle suggestion texts, mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 51–75 (by file name): every whole chapter on them against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes), words and punctuation only, whole chapters over single verses; rebundle suggestion texts, mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 76–100 (by file name): every whole chapter on them against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes), words and punctuation only, whole chapters over single verses; rebundle suggestion texts, mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 101–125 (by file name): every whole chapter on them against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes), words and punctuation only, whole chapters over single verses; rebundle suggestion texts, mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 126–150 (by file name): every whole chapter on them against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes), words and punctuation only, whole chapters over single verses; rebundle suggestion texts, mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 151–175 (by file name): every whole chapter on them against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes), words and punctuation only, whole chapters over single verses; rebundle suggestion texts, mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 176–203 (by file name): every whole chapter on them against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes), words and punctuation only, whole chapters over single verses; rebundle suggestion texts, mark the photos done in `turkonyak-photos.json`; then list the suggested passages that no photo covers, for Fedir; the Турконяк info line in settings (en + uk) says the text is the revised print edition where checked against it, the bible.com edition elsewhere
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
