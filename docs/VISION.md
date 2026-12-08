# Bible by Heart — Vision

> Read first, every session. The big picture for all three repos: the Android app
> (`c:/Code/bible-by-heart`), the API (`c:/Code/bbh-api`) and the contract package
> (`c:/Code/bbh-shared`). It describes the present and the destination, never history.
> It changes only when a decision changes, and only after Fedir agrees.

---

## 1. What this is

Bible by Heart helps believers memorize Bible passages: learn the text **and** its address
(book, chapter, verse), and recall both away from the phone. It is a hobby project of one
person (Fedir), with no deadline, built one small task at a time with AI help. Quality and
the joy of working on it matter more than speed.

**The current move:** the app is being **rebuilt from scratch as a native Android app in
Kotlin**, in `native/` inside the `bible-by-heart` repo. React Native was too slow and laggy.
The rebuild keeps the logic, the learning method and the user flow; the architecture,
state model and design are new. The React Native app in `src/` is **frozen** (critical fixes
only) and is the reference for behaviour until the native app reaches parity, then it is
deleted. A few people still use the old app, so on its first start the native app **moves all
their data over** (passages, tags, settings, train modes, history) and checks that every record
arrived.

**Platform:** Android only. iOS is dropped; it returns only if the user base justifies paying
for it.

## 2. Product philosophy (non-negotiable)

1. **Real results, not empty hope.** The app shows whether a person *actually knows* a
   passage. No vanity metrics, nothing that rewards time spent in the app. A statistic
   exists only if it serves real memorization.
2. **Errors are pleasant, and their count is never shown.** Every error is recorded in
   detail, and used only internally: which passages need repeating, which words are hard,
   how difficult a test should be. The user sees guidance ("this passage needs repeating"),
   never a counter. Making mistakes is how learning works; a counter teaches people to avoid
   the practice that helps them. A test asserts this so no redesign can leak it.
3. **Useful in real life.** A feature is judged by whether it helps someone recall scripture
   without the phone: graded levels that end in typing by hand, address learning (the
   "black box" method), the streak, repetition aimed at weak spots.
4. **For believers.** The app does not convert or entertain. It serves people who already
   want to learn scripture.
5. **Common sense before flexibility.** The question is never "could the model express it"
   but "would a believer memorizing scripture want it". Cost with no reader is still cost.

## 3. The learning method (carried over unchanged)

- A **passage** is a translation + an address range + its text, with tags.
- **Five levels.** Internally 10/11/20/21/30/40/50: from recognizing to reconstructing to
  typing the whole text exactly. The reference implementation is
  `src/utils/generateTests/` and `src/components/levels/`.
- **Address tests** train the address separately from the text.
- **Training session:** a set of tests generated from the chosen passages (by train mode,
  filters, "due" passages first). Results go into history; a passage can level up or down.
- **History** stores every test with its errors in full. Stats, scheduling and difficulty
  are computed from it.
- **Streak and daily activity** count days trained. Averages count active days only, so a
  skipped day is never punished.

## 4. Product direction (what we are building toward)

In priority order:

1. **Native parity:** everything the current app does, on the new stack, prettier and fast
   on old small phones up to tablets and foldables.
2. **First minutes are fast.** On first launch the app proposes passages in the phone's
   language and a translation to match, and the user picks several in a few taps and starts
   learning immediately. Picking works like an interest picker: each choice shapes the next
   suggestions ("people who learn this also learn…"). The suggestions are meant to be the
   passages *this* person is most likely to want, not only the famous ones. The data
   behind it starts as a bundled, curated dataset (popularity, topics, co-occurrence,
   language) and works offline. The app's suggestions always come from that bundled dataset;
   the server keeps aggregate statistics of which passages people learn together, and they
   feed later versions of the curated dataset. The suggested passages' text is bundled in the
   default translations, so the very first session works without internet.
   The picker follows what a newcomer most likely wants, in that order, and never asks them
   to choose how to look: it opens on **recommendations** (most learned first, each choice
   lifting related passages, a shared theme only gently); **topics** and **the whole list**
   are one switch away for someone looking for a kind of passage or a passage they already
   know. Topics are situational or goal-based (praise, suffering, who I am in Christ,
   purity, devotion), never generic. A passage that is not there is **added by hand** with a
   separate "Add your own" button, not as a view of its own. A card shows the address and the
   part the passage is remembered for (`…so loved the world…`, not always its first words),
   with an add button in thumb reach; tapping the card opens its whole text.
3. **Train one passage.** Add a passage by hand and train just that one, right away. It
   counts toward history, stats and the daily streak like any other session.
4. **Stats that motivate honestly.** The home screen shows this week's graph with a
   summary line; records and milestones (best streak, passages mastered, recent level-ups) live
   on the stats screen. On the day a milestone is reached, home's summary line celebrates it
   instead, and so does the finish screen. The finish screen shows what was trained, for how
   long, level-ups and what needs repeating, **never error counts**, and offers a level-up
   the moment it is earned.
5. **Accounts** (optional, never required): email/password and Google.
6. **Sync** across devices.
7. **Premium** through Google Play Billing, enough to cover hosting (> $150/year).

**Learning comes first.** Training is the heart of the app and gets the most polish and
robustness. Passage lists only need adding, editing, archiving and deleting, kept simple: no
search or clever filters until later. Stats and settings are extras. The first phone build is
learning end to end; the production release comes at parity with the old app.

**Hearing people, from the first builds:** almost every screen has a report button (a bug
icon) where the person writes what went wrong or what they wish for, and sends it; it needs no
account and waits on the phone while offline. An email for a reply is optional and off until
the person turns it on; it is the only personal data a report carries. The API keeps these reports and a bare-bones
admin page lists them. Kept small on purpose, so it never derails the main work.

**Finished (1.0.0):** a stranger installs it from Google Play and uses it for years without
an account; sync and payment work; no major bugs.

**After 1.0:** a web version of the app, and a web admin panel behind two-factor login to look
after users, passages and the settings the server serves.

**Not goals:** iOS; rewriting the API or leaving sqlite; gamification, leaderboards or
visible error counts; friends/groups/feed before 1.0; a third interface language; books
outside the 66; earning more than hosting.

## 5. Technical philosophy (constitutional)

1. **Offline-first, forever.** Learning, history, stats, backup all work with no internet
   and no account. The server exists only for sync, accounts, support and payments. If the
   server dies, the app does not care.
2. **The device is the source of truth.** The server is a synced copy and relay.
3. **State is built for sync from day one.** The state is split into parts (settings,
   passages, tags, train modes, history). Every record has a stable random id and an
   `updatedAt`; deletions are tombstones. History is append-only. That makes sync
   last-write-wins per record or part, checked by checksum, with history sent
   incrementally. No merge screen, ever. Sync being off or incompatible never breaks the app.
4. **Nothing is ever lost.** The state has a version; every model change ships a migration
   and a test. Before a migration a backup is taken silently; the user can export a backup
   file and restore one, including an older-version one.
5. **Accounts are optional and stack up.** The phone gets an ID token from the provider's
   native SDK; the server verifies it against the provider's published keys and returns the
   same JWT pair as a password login. One endpoint, provider as a parameter. One person,
   one account: matched by provider subject, then linked by verified email; an unverified
   email is refused.
6. **Typeable text.** All passage text is normalized to characters a phone keyboard can
   type, by a whitelist per language, because the top level requires exact typing. A
   character outside the whitelist is reported as a data defect, never silently stripped.
7. **One home per concern.** Address logic, passage-text logic, theme, motion values: one
   definition each, asked, never re-derived. Two copies eventually disagree.
8. **Our own code, not libraries.** The app depends on the Kotlin language and the Android
   SDK, and nothing else at runtime. Storage, networking, JSON, navigation, the UI kit and
   the animation engine are our own small code, written little by little. Libraries change,
   break and get abandoned on their own schedule; our code changes only when we change it.
   Test-only tools (JUnit) are allowed because they never ship. A new dependency of any kind
   is a decision for Fedir.
9. **Fast, and measured.** Speed is a feature: cold start, every screen and every animation
   frame have a budget, and benchmarks prove them on a real build. "Feels fast" is checked
   by numbers and by watching the emulator, never assumed.

## 5a. Design and motion

**Design is part of function.** An ugly or confusing screen is a barrier: the user hesitates,
mis-taps, gives up. A screen polished for its own sake is a barrier too. The goal is the
balance where nothing stands between the person and what they came to do:

- **The next thing they want is already in front of them.** Each screen guesses the most
  likely action (train what is due, continue where they stopped, add the suggested passage)
  and puts it in the primary position. No unnecessary taps, menus or confirmations.
- **Motion explains structure.** Transitions are spatial and continuous, not screen swaps:
  parts of the screen move one by one, an element the user touched grows into its details,
  a card lifts up to reveal more, a horizontal swipe moves to the next item and, past the last
  one, to its settings. The user always knows where they came from and how to go back.
  (Reference Fedir likes: the Monobank app's card flow.)
- **Motion follows the finger.** Gestures drive animations directly, can be interrupted and
  reversed mid-way, and settle with physics (springs), never with fixed-length fades.
- **Motion is precise and reasonable, never decoration.** Every movement has a reason (where
  something came from, where it went, what belongs together). Durations are short; nothing
  makes the user wait. Motion values live in one place.
- Works on everything from an old small Android to tablets and foldables, at full frame rate.

**Colors: warm "honey".** Light: white background, warm off-white cards (#F8F3EA), a
gold→amber gradient (#FFD66E→#FFA94D) on filled buttons and marks, dark-amber text marks
(#9A5A00), dark warm text (#3A322A). Dark: warm brown-black (#2A2622, cards #332E28), an
amber→burnt-orange gradient (#B07318→#B35A1C, deep enough for light button text), amber text
marks (#E8A23A). "Needs repeating" and danger are reds kept apart from the amber. Empty
marks (such as untrained days) are a light warm gray that stays visible on white.

**The rest of the look carries over from the old app:** 2 px gradient outlines on
secondary buttons and inputs, corners of 20 (inputs 22), bold uppercase headings. The whole app is set in
one sans; scripture stands apart by a larger size and airy lines, never by a serif. Springs: quick (stiffness 700, damping 0.85) for small
controls, move (380, 0.8) for cards and screens, gentle (200, 1.0) for large settles.

**One hand first.** The home menu is a bottom toolbar, in reach of the thumb holding the phone:
a floating pill (warm card color) with Passages, a wide gradient Train in the middle, and
Stats. Settings and the report button are small icons at the top of home. With more than one
train mode, Train grows up into a sheet listing them. The toolbar rises in on the move spring;
its items sink on the quick spring when pressed. The line of days trained in a row stays.
Between the manger and the toolbar, this week's bars fill the room: one bar per day with its
number, today in bold, no heading, and a summary line under them (total, days trained, best
day). What the bars count is set in settings (verses by default), never switched on home.
Later a heatmap of training days comes as the other choice to the bars: one or the other, never
both together.

**Screens replicate the old app by default,** changed only where they need it:
- The home illustration changes with the season: the manger in the Christmas season, the
  crown of thorns from several weeks before Easter and the empty tomb until several days after
  it (by the Western date), a sword the rest of the year, each drawn as our own artwork and
  approved by Fedir. Every picture is an outline until today is trained, then in color. No
  movement for now. From Good Friday to Easter Sunday the theme's amber turns red.
- Login and the address picker's look are kept; the address picker's flow is
  rethought with Fedir before it is built. Stats and the day screen are redesigned as Fedir
  approved.
- The passage editor, the training screens and their wrapper, the finish screen and settings
  get a redesign proposed to Fedir before they are built.
- What Fedir approved or changed in each proposed screen is recorded in `DESIGNS.md`; a screen
  is built from there.

## 6. System overview

```
┌──────────────────────────────┐        ┌──────────────────────────────┐
│ bible-by-heart/native        │ HTTPS  │ bbh-api (VPS)                │
│ Kotlin · Android SDK only    │◄──────►│ Express · TS · sqlite        │
│ own UI kit · sqlite · offline│  JWT   │ Docker, staging + production │
└──────────────────────────────┘        └──────────────────────────────┘
        │ GitHub Actions (Gradle)                │ GitHub Actions → Docker
        ▼                                        ▼
  Google Play internal / production        VPS staging / production
```

**Android app (`native/`):**
- Kotlin + the Android SDK only (see the "own code" principle). The UI is built from the
  platform's `View` classes in Kotlin code (no XML, no AndroidX, no Compose): they ship with
  the OS, never need updating, start fast, and give full control over drawing and animation.
  On top of them sits our own small UI kit and animation engine (springs, gesture tracking,
  shared-element moves).
- Single activity; our own navigator, which animates between screens part by part.
- One immutable UI state per screen; events go up, state comes down.
- Storage on the platform's `android.database.sqlite` with our own thin layer, one table per
  part — this is what makes partial and incremental sync natural.
- Networking with `HttpURLConnection`, JSON with our own small encoder/decoder, threads with
  a small executor of our own. Plain constructors, no DI.
- Application id `com.CalmTed.bibleByHeart` (the existing Play listing).
- Interface languages: English and Ukrainian, never a third. A phone set to Russian opens
  in Ukrainian; any other non-Ukrainian phone opens in English. There is no Russian
  interface. The interface speaks informally: Ukrainian addresses the person as «ти», never
  «ви»; English stays plain and friendly.

**API (`bbh-api`, unchanged by the rebuild):** route → zod validation → thin controller →
service → sqlite. Data access only through the service layer. Serves all translations through
one call: the bundled Ukrainian four and the Russian Synodal, and ESV as a proxy that stores
no text and keeps its key on the server. Static pages: privacy, terms, account deletion,
`assetlinks.json`.

**Contract (`bbh-shared`):** TypeScript types for the API wire and the version-compatibility
table. Kotlin cannot import it; the native app mirrors it in one package
(`api` models). An API version change updates both in the same task.

## 7. Translations and addresses

- A translation numbers its own chapters and verses; no shared table. Every translation
  carries the 66 books and their canonical chapters only.
- The translation is chosen **before** the address, because numbering depends on it.
- The Russian Synodal translation is offered for reading and learning, always at the bottom of
  every list of translations.
- **Default translation by phone language:** Ukrainian phone → Турконяк; Russian phone →
  Синодальний (the interface still in Ukrainian); any other phone → ESV, or the bundled
  public-domain KJV when there is no network. The KJV is a translation like the others.
- The address picker names books in the translation's language. Book-name variants for
  recognizing shared text are a bundled table, so recognition works offline.
- Typeable whitelist: per language (Ukrainian letters *or* Latin), digits, space,
  `. , : ; ! ? - ' "`.

## 8. Delivery

- **Branches:** `production` (store releases) and `staging` (development). Work happens on
  `staging`. Nothing is pushed by the AI: Fedir pushes when he wants a build published.
- A push to `staging` builds the native app with Gradle and uploads it to the Play
  **internal** track; a push to `production` goes to the store. The production workflow
  stays on Expo until the native app reaches parity, then a Gradle workflow replaces it.
- **Signing:** the keystore never enters the repo. Passwords live in local environment
  variables and GitHub secrets.
- **Versions:** the existing version line continues (now 0.3.x). Milestones in the plan carry
  the version; between milestones the version moves only when Fedir publishes. Device
  testing is Fedir's, at milestones.

## 9. How we work together: who is strong at what

Fedir and the AI have different strengths and different blind spots. Each leads where they
are strong and checks the other where the other is weak.

**Fedir leads on:** what the product is and feels like. Intuitive interface, flow, wording,
taste, what users of other apps expect, what believers actually want, priorities, what goes
in the plan, and every decision listed below. He tests on a real phone and decides releases.
*His weak spots:* he cannot review every technical detail; he may not see a security or data
risk hidden in a technical choice.

**The AI leads on:** technical design, code quality, tests, performance, security analysis,
store and platform rules, and finding risks before they ship. It explains technical
decisions in plain words so Fedir can follow and veto them.
*Its weak spots:* it cannot see or feel the app on a device, has no real taste of using it
daily, can misread intent, can state things confidently without checking, forgets
everything between sessions except these docs, and can drift out of scope.

**So:**
- On feel, look and flow, the AI proposes and Fedir decides; it never ships a UX change he
  has not seen.
- On technical and security matters, the AI decides within these docs, but always says what
  it chose and why, and raises anything risky before doing it.
- When either one is unsure, the AI stops and asks. Asking is never the expensive option.
- Security rules are shared (`CODING_RULES.md`, Security): both follow them, and the AI
  explains any new one in plain words before relying on it.

## 10. Open decisions (ask Fedir; do not decide alone)

None right now.

## 11. Locked decisions (do not re-ask)

| Topic | Decision |
|---|---|
| Platform | Android only, native Kotlin. iOS dropped. |
| Dependencies | Kotlin + Android SDK at runtime, nothing else. Our own storage, network, JSON, UI kit, animation. JUnit for tests only. |
| Design | Design is function: no barriers, the likely next action in front, spatial part-by-part motion driven by the finger. |
| Look | Warm "honey" colors, white background in light; the old app's gradient outlines and corners carry over; one sans font, scripture larger and airier. Screens replicate the old ones unless a redesign is approved. |
| Old app data | Migrated on the native app's first start: all passages and history, checked record by record. New state model. If any record is missing, a calm screen says nothing is lost and offers "Try again" and "Send a report" (through the share sheet); the old data is never deleted. If only the old app's day-old copy could be read, it is moved, the day streak is kept, and a short calm note names the copy's date with "Send a report". |
| Suggestions | From the bundled curated dataset; the server keeps aggregate "learned together" statistics for later dataset versions, fed only by phones whose person turned on anonymous statistics in settings (off by default; no account needed). Suggested passages' text bundled for an offline first launch. |
| Default translation | Ukrainian phone → Турконяк; Russian phone → Синодальний; other → ESV, offline the bundled KJV. |
| Old app | Frozen until parity, then deleted. |
| Git | The AI never commits or pushes by hand; only `scripts/commit-task.ps1` commits, and nobody but Fedir pushes. |
| Backup | Silent snapshot before every migration; export through the system share sheet; restore accepts older versions. No Android cloud backup (`allowBackup` off). |
| Android SDK | Compile and target SDK 36. |
| Stats day-average | Over days actually trained. |
| Text sources | bbh-api serves every translation; the app never holds the ESV key. The phone keeps fetched ESV text for at most 500 verses and at most half of any one book; past that it fetches, or frees room by dropping archived passages' ESV text. The limit covers all ESV text on the phone, fetched and typed by hand alike: a verse the person typed by hand is flagged and kept as its own text, and counts toward the same 500 verses. Otherwise an ESV passage keeps no text of its own (its text lives in that cache), and sync carries an ESV passage's address, never its fetched text. |
| Interface languages | English and Ukrainian only, informal (Ukrainian «ти»). No Russian interface; the Russian translation sits last in translation lists. |
| Provider login | Native SDK token, verified server-side; one endpoint. |
| API version | Moves only when an existing call changes shape; additive endpoints do not bump it. |
| Payments | Digital subscription only through Google Play Billing. |
