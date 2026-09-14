# PLAN — the roadmap

> The only file where work is marked done. `[ ]` = not done, `[x]` = done.
> One box = one session. **Take the first unchecked box** unless Fedir says otherwise.
> The *why* behind the order lives in `STRATEGY.md`; the story of each session goes to
> `robotdiary.md`. Neither of them carries checkboxes.

**Rules**

- Win conditions, every step: `npm run lint` ✓ · `npm test` ✓ · `FILEMAP.md` updated if
  files changed ✓ · `robotdiary.md` entry appended, **both blocks** (what was done, and
  the friction) ✓ · new UI strings in **both** `en.ts` and `ua.ts` ✓.
- IDs are stable and never renumbered — new work is inserted as `8.1.9a`. IDs may read
  out of order.
- **Every step carries a version notch** — the version `package.json` is set to when that
  step is finished, so someone watching the store sees the climb instead of five 0.3.0s
  and then, out of nowhere, a 0.4.0. Notches count up by `0.0.2` inside a milestone and
  the 🏁 step **is** the milestone version; the free odd notch between two of them is
  where an inserted step goes, which is why the spacing is 2 and not 1. A patch number is
  an integer, not a digit — 0.3.14 is a perfectly ordinary version below 0.4.0. Nothing
  else about publishing changes: the notch is a label on a build, not a release of its own.
- Tags: `(build)` ends with `npm run build-dev` · `(one-sitting)` splitting it would be
  worse · `[api]` / `[shared]` = the other repo.
- **A finished step is deleted from this file.** No archive, no dates, no story here —
  what happened lives only in `robotdiary.md`, under the date.
- Work found outside the current step's scope: **report it and ask Fedir.** Don't fix it
  silently, don't add a step silently.
- Build cadence: any session touching native config or dependencies ends with a build;
  otherwise a staging build every ~4–6 sessions. The version moves every step now, so it
  is the *build* this cadence is about, not the bump.

---

## 0.4.0 — Accounts+

- [ ] **8.3.3 Google auth — decision doc** `0.3.10` (pluggable provider interface, Apple
      ID must slot in later; `expo-auth-session` vs native; token exchange with bbh-api)
- [ ] **8.3.4 [api] Google auth endpoint** `0.3.12` — provider-agnostic `/api/user/oauth`, verify
      the Google ID token, issue the same JWT pair, supertest coverage - link account if registered with simple email
- [ ] **8.3.5 Google auth — client** `0.3.14` (alongside email/password, never required) (build)
- [ ] **8.3.1c [api] Test db out of git** `0.3.15` — `data/test.db` is tracked (`.gitignore`
      un-ignores it with `!test.db`) and rewritten by every test run: an unreadable binary
      in every commit, unmergeable on conflict. Untrack it and create it on demand when
      it is missing
- [ ] **8.3.1d [api] Text endpoints are an open door** `0.3.17` — unauthenticated and
      unrated, so the ESV proxy sits on Fedir's quota. Rate-limiting needs something to
      limit *per*, which is the device id; design that before writing the limiter
- [ ] **8.3.1e `to009` drops the settings it never reads** `0.3.19` — the last
      `@ts-ignore` left in `src/` hides it: the hop reads
      `from.settings.autoIncreaseLevel`, but a ≤0.0.8 device stores the pre-rename
      `autoIncreeseLevel`, so the user's choice lands `undefined` where the model promises
      a boolean. `chapterNumbering`, `homeScreenStatsType` and `compressOldTestsData` are
      hardcoded by the same hop rather than copied. Converter code — highest blast radius
      — so it is a step of its own, and the characterization test in
      `stateVersionConvert.test.ts` flips with it
- [ ] **8.3.6 🏁 0.4.0**

## 0.5.0 — Sync

- [ ] **8.4.1 [shared] Shared-pkg follow-ups** `0.4.2` — app `API_LINK` → `API_ENDPOINTS`, auth
      `Record<string, any>` → shared DTOs, reconcile the divergent user models; release
      bbh-shared v0.0.2 and re-pin both repos
- [ ] **8.4.2 Sync design doc** `0.4.4` — state split into parts, LWW + checksum per part,
      incremental history protocol; concrete request/response shapes
- [ ] **8.4.3 [shared] Checksum/sync primitives** `0.4.6` + unit tests (v0.0.3)
- [ ] **8.4.4 [api] Sync endpoints** `0.4.8` (part get/put, history append/verify) + supertest
      coverage including failure cases
- [ ] **8.4.4a Reducer full action coverage** `0.4.10` — scheduled here on purpose: the sync
      engine is about to add actions to `reduce.ts`, so lock current behaviour first
- [ ] **8.4.5 Client sync engine — parts** `0.4.12` (settings/passages) with the api-version
      compat gate (sync off ≠ app broken)
- [ ] **8.4.6 Client sync engine — incremental history** `0.4.14` + animated progress bar
- [ ] **8.4.7 Sync UI in settings** `0.4.16` (status, last sync, manual trigger), l10n en+ua (build)
- [ ] **8.4.8 🏁 0.5.0**

## 0.6.0 — Content & finish

- [ ] **8.5.2 Finish-screen session data** `0.5.2` — what was trained, time, level-ups, what
      needs repeating, **without** error counts; l10n en+ua
- [ ] **8.5.3 Stats correctness pass** `0.5.4` — day-average over *active days only*
      (`getStats.ts:330`), streak/timezone-DST regression tests (build)
- [ ] **8.5.5 Offer the next level the moment it is reached** `0.5.6` — when a passage earns a
      new level, propose moving up to it **then**, not the next time the passage comes
      round, and not merely whenever it would be possible. `finishTesting` already
      computes the moment (`reduce.ts:385` sets `isNewLevelAwalible` on exactly that
      transition), so this is the offer, not the detection. It belongs with the finish
      screen 8.5.2 builds, which is where a level-up has somewhere to be said. Interacts
      with the `autoIncreaseLevel` default — if the level rises on its own, this becomes
      a notice rather than a question. l10n en+ua.
- [ ] **8.5.4 🏁 0.6.0**

## 0.7.0 — Premium

- [ ] **8.6.1 IAP research + decision doc** `0.6.2` (`expo-iap` / RevenueCat / raw Play Billing;
      subscription product setup; entitlement model)
- [ ] **8.6.2 Entitlement flag** `0.6.4` in AppState + bbh-api user record + endpoint; state
      version bump + converter + tests
- [ ] **8.6.3 Play Billing integration** `0.6.6` + purchase/restore flows + premium gate (build)
- [ ] **8.6.4 🏁 0.7.0**

## 0.8.0 — iOS

> The app is **already published on the App Store**. What is left here is iOS feature
> parity, not the release itself.

- [ ] **8.7.1 App Store Connect setup** `0.7.2` — `ascAppId` into the eas.json submit profile,
      TestFlight build green (build)
- [ ] **8.7.2 Apple ID login** `0.7.4` through the 8.3.3 provider interface (App Store rules
      require it once Google login exists on iOS)
- [ ] **8.7.3 iOS share extension** `0.7.6` — the `expo-share-intent` iOS half that was
      `disableIOS`'d, plus the app-group id
- [ ] **8.7.4 iOS-specific fixes pass** `0.7.8` (safe areas, gestures, notifications)
- [ ] **8.7.5 🏁 0.8.0 — App Store publish**

## 1.0.0 — Finished

- [ ] **8.8.3 Hardening / bug-triage buffer** `0.8.2` — whatever the milestones surfaced
- [ ] **8.8.4 🏁 1.0.0** — both stores, sync + payment live, no major bugs

## Not scheduled

Retired IDs, never to be re-added: **8.5.1** (pluggable text-source interface — bbh-api
serving every translation *is* that interface) and **8.2.9** (layered `t("page.title")`
l10n keys). Also dropped: fresh-install default tags/train-modes (`initials.ts`), and the
standalone error-message-design unification — fix messages where a step already touches
them.

**Ignored on purpose — do not raise it again:** `__tests__/` and `test-utils/` are outside
`tsconfig.json`'s `include` and outside `eslint ./src/`, so they get neither `tsc` nor
`eslint`. That stays. Pulling them in costs a `@types` dependency and a dozen loosely
typed fixtures, and `npm test` already tells us the thing that matters.

The post-1.0 pool lives in `STRATEGY.md`.
