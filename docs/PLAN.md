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


- Settings: the scroll position stays when theme or language changes (and on other screens that rebuild the same way); the sign-in block once, at the top, no second sign-in button below; «Лог» in place of «Журнал»; the text scale scales the whole interface, not only scripture
- Tags: the default tag is "Selected" / «Обрані»; "Add new tag" in the left swipe menu; a tag can be removed in the passage editor; a bigger add-passage button at the bottom of the passage list
- Report screen: no "add email" and "no reply needed" switches, only an email input with the hint "email (optional)", and with an account a checkbox to add its email; the picture takes half the screen
- Suggestions: a Ukrainian phone starts on Турконяк, not ESV; topic names follow the translation's language; overlapping suggested passages are merged or split sensibly (a passage learned as one block, such as Ephesians 5:10–…, stays whole)
- Sign-in: no "after several wrong tries" line, the wait is told only when the limit is reached; on register, the prefilled email no longer overwrites the user name
- Propose home's summary line for a newcomer: no "longest training" after the first one (an invitation instead), the longest compared with something, and the label a bold line with a cup icon, not a button
- Propose the greeting screen: the sword (dagger) picture, «Привіт» and a short informal text with a few pretty icons
- Турконяк info line in settings (en + uk): the text is the revised print edition where checked against it, the bible.com edition elsewhere
- Турконяк: check the suggested passages listed in `native/build/turkonyak/ASK.md` on new photos of those pages and fix them to the paper — waits for Fedir
- MILESTONE 0.4.0: native parity; Fedir tests on staging and publishes to production

## After the production release

- Delete the React Native app, its configs and the Expo workflows; update CLAUDE.md
- Heatmap of training days (a column per week, shades by the metric) as the other choice to home's week bars, never both at once; the demo is in `native/build/screenshots/heatmap/`
- Propose the Easter home illustrations, our own drawings: the crown of thorns (his death) and the empty tomb (his resurrection)
- Easter by the Western date: the crown of thorns from several weeks before, the empty tomb until several days after, and the theme red in place of the amber from Good Friday to Easter Sunday
- Google sign-in with the native SDK through `POST /api/user/oauth`; never required
- [api] Untrack `data/test.db` and create it on demand in tests
- Ask Fedir how to rate-limit the unauthenticated text endpoints (per device id?)
- Join passages: two passages become one
- Ask Fedir what "set passages target - only address for most, total for other" means, then plan it
- Tags management: rework the filter screen, a tag's settings (its connected train mode), add and remove passages from a tag with the +/- button as in the suggestions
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
