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


- Турконяк paper photos 7–10 (by file name): every whole chapter visible on them, read against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes); fix words, letters, word order and punctuation to match the paper (ignore italics, dash and apostrophe shapes); prefer fixing whole chapters to single verses; rerun `bundleSuggestionTexts.mjs`; mark the photos done in `turkonyak-photos.json`
- Турконяк paper photo 6: mark it done in `turkonyak-photos.json` once 1 Samuel 15 and 16 are whole and checked on the paper (15:1–20 and 16:22–23 are on other photos; 15:33–35 and 16:9–21 are cut or hidden on photo 6)
- Турконяк paper photos 4–5 (by file name): `turkonyak-photos.json` lists Exodus 6:10 for photo 4 and Deuteronomy 4:24 for photo 5, but the paper shows Deuteronomy 30:13–31:16 on photo 4 and Joshua 1:1–12 on photo 5; fix the mapping first, then check each whole chapter on the paper against ukr-turk.json, words and punctuation only, and mark them done — waits for Fedir
- Турконяк paper photos 11–15 (by file name): every whole chapter visible on them, read against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes); fix words, letters, word order and punctuation to match the paper (ignore italics, dash and apostrophe shapes); prefer fixing whole chapters to single verses; rerun `bundleSuggestionTexts.mjs`; mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 16–20 (by file name): every whole chapter visible on them, read against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes); fix words, letters, word order and punctuation to match the paper (ignore italics, dash and apostrophe shapes); prefer fixing whole chapters to single verses; rerun `bundleSuggestionTexts.mjs`; mark the photos done in `turkonyak-photos.json`
- Турконяк paper photos 21–25 (by file name): every whole chapter visible on them, read against bbh-api's ukr-turk.json (start from `turkonyakPhotos.mjs`'s OCR differences, confirm each on the photo, OCR misreads are not fixes); fix words, letters, word order and punctuation to match the paper (ignore italics, dash and apostrophe shapes); prefer fixing whole chapters to single verses; rerun `bundleSuggestionTexts.mjs`; mark the photos done in `turkonyak-photos.json`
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
