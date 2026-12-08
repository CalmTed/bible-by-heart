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


- ESV own text: a passage flag for a verse typed by hand (migration and test); an ESV passage keeps its own text only when flagged, sync still carries no fetched ESV text, ESV limit: EsvAllowance and PassageTextCache count flagged own text together with fetched ESV text, with unit tests for both kinds, Shared ESV verse: sharedOwnText keeps the verse as flagged own text under the limit, the editor opens with it; checked on the emulator with "John 3:16 ESV" - united by Fedir do on one go
- Backup: the Backup section of settings in the approved layout, en + uk strings; the restore and export buttons work on the phone — approved by Fedir
- Accounts 2: sign-in and register screens in the old app's look, reached from settings "Sign in ›"; email or user name and password; errors shown as guidance, never as counts
- Accounts 3: password reset request and confirm screens, reached from sign-in
- Accounts 4: the account part of settings: sign out, and delete account (remove user) with a confirmation; en + uk strings
- Reminders: the notification permission is asked after the first finished session, once, with a line saying why; en + uk strings, Reminder time: our own time picker drawn in the honey theme in place of the system dialog, 24-hour, en + uk strings  - united by Fedir do on one go
- Stats: "worth repeating" lists the 10 weakest passages (not all), and the repeat button trains those 10, "Повторити 10 найслабших" / "Repeat the 10 weakest", en + uk, Stats: records and level-up dates show the year when it is not the current year, as "14 November 2025", en + uk, update all illustrations, use: C:\Users\fedir\Desktop\home-artwork\kotlin. Make it animate on tap with haptic feedback. Improve animation if you can.  - united by Fedir do on one go
- Gradle workflow for `production` → Play store; it replaces the Expo production workflow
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
