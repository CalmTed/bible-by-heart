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


- Suggestions: topic names follow the translation's language (Ukrainian names for Турконяк, English for ESV/KJV) in the picker and the topic lists
- Suggestions: the dataset keeps one block per verse range, the longer passage and its learned-together links stay — waits for Fedir
- Sign-in: no "after several wrong tries" line, the wait is told only when the limit is reached; on register, the prefilled email no longer overwrites the user name
- do home's summary line for a newcomer: no "longest training" after the first one, the longest should be compared with something, and the label a bold line with a cup icon, not a button
- finish the greeting screen: the sword (dagger) picture, «Привіт» and a short informal text with a few pretty icons
- MILESTONE 0.4.0: native parity; Fedir tests on staging and publishes to production

## After the production release

- Ask Fedir: delete the React Native app now or after 1.0? src/ is still the behaviour reference for ported rules, so the answer decides the next task
- Delete the React Native app: src/, its configs and the Expo workflows go; CLAUDE.md and docs/FILEMAP.md drop the references — waits for Fedir
- [api] Untrack data/test.db and create it on demand in tests; no test opens a socket
- Ask Fedir how to rate-limit the unauthenticated text endpoints (per device id?)
- Join passages, rule: two passages become one; the first keeps its address and text and takes the other's tags; the other is archived with its history; one shared function, unit tests
- Join passages in the passage editor: a "Join with…" action picks the other passage, shows what stays, asks once, then joins; en + uk strings; emulator check
- Ask Fedir what "set passages target - only address for most, total for other" means, then plan it
- Ask Fedir: the week bars on home stay, or the heatmap replaces them? Demo in native/build/screenshots/heatmap/; never both at once
- Heatmap of training days (a column per week, shades by the metric) as the home view Fedir chose; shades and metric from one shared function; emulator check — waits for Fedir
- Propose the Easter home illustrations, our own drawings: the crown of thorns and the empty tomb, light and dark demo in screenshots; asked in QUESTION.md
- Ask Fedir: how many weeks before Easter the crown shows, and how many days after it the empty tomb stays
- Easter date rule: one shared function gives Western Easter Sunday for a year and the show windows for the crown and the tomb; unit tests over several years — waits for Fedir
- Easter theme: red in place of amber from Good Friday to Easter Sunday, from the same window function; emulator check — waits for Fedir
- Ask Fedir: Google sign-in needs a new dependency (Google's credential library) and an OAuth client that Fedir creates in Google Cloud; allow it?
- [shared] Google sign-in request and response types, Kotlin mirror updated in the same task — waits for Fedir
- [api] POST /api/user/oauth verifies the Google ID token (RS256, signature, issuer, audience, expiry) before reading any claim, issues the session through issueUserSession, failure tests — waits for Fedir
- Google sign-in on sign-in and register through the native SDK, never required; token stored encrypted as the other accounts; emulator check — waits for Fedir
- Sync design: draft the parts, checksums, incremental history and request and response shapes as a new section of VISION for Fedir to approve; the lines below wait for that approval
- [shared] Sync types and checksum rules, new tag, Kotlin mirror updated in the same task — waits for Fedir
- [api] Part get and put for settings and passages: checksum checked on put; failure tests for a wrong checksum, a stale updatedAt and an unknown part — waits for Fedir
- [api] History append and verify: append-only, checksum verified, a duplicate record refused; failure tests — waits for Fedir
- Client sync, settings and compatibility: the phone checks the server's version before syncing; last write wins per record; tests against the fake server — waits for Fedir
- Client sync, passages and tags: records carry updatedAt, deletions are tombstones, a hidden tag stays stored; tests against the fake server — waits for Fedir
- Client sync, train modes and history: history syncs incrementally with a progress indicator that never blocks the screen; tests — waits for Fedir
- Sync status in settings: last sync time and a manual sync, shown at the top with the account row, en + uk strings; emulator check — waits for Fedir
- MILESTONE 0.6.0: sync
- Ask Fedir: which features are premium and at what price; the Play Billing options are researched before the question is asked
- [api] Entitlement on the user record and its endpoint; the server grants premium only after a verified purchase token; failure tests — waits for Fedir
- Premium entitlement in the device state, stored with its migration and test, restored from the server when signed in — waits for Fedir
- Play Billing purchase: buy, acknowledge, the server verifies the token; a failed or cancelled purchase is calm and changes nothing — waits for Fedir
- Restore purchases after a reinstall or on a new phone, from the account; tests against fake billing — waits for Fedir
- Premium gate on the features Fedir named: a calm card, never blocking learning, history or backup — waits for Fedir
- MILESTONE 0.7.0: premium
- Hardening: restore every old backup kind (passages-only, full, older versions) on the emulator and check each record against its source
- Hardening: [api] Хоменко psalms lose verse 1; restore those twelve whole psalms in the data and return them to the Хоменко picker
- Hardening: check layouts on a small phone and a tablet or foldable profile in the emulator; fix overflow and cut-off text, light and dark screenshots
- Hardening: run the benchmark build and fix what misses the budgets (cold start 500 ms, frames 16 ms) on the emulator
- Hardening: review the nits recorded in the diary since 0.4.0 and fix those that break a rule in VISION
- Play listing: English and Ukrainian store texts and screenshots prepared; Fedir uploads, the AI never publishes — waits for Fedir
- Ask Fedir: the privacy policy text for accounts, sync and purchases, and where it is published
- MILESTONE 1.0.0: finished
