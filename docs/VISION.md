# Bible by Heart — Vision

> Read first, every session. What the app is, what it must never do, and the rules that hold
> on every screen. The present and the destination, never history. Changes only after Fedir
> agrees. Exact colors, springs and screen layouts are in `DESIGNS.md`.

---

## 1. What this is

Bible by Heart helps believers memorize Bible passages: the text **and** its address (book,
chapter, verse), recalled away from the phone. A hobby project of one person (Fedir), no
deadline, built one small task at a time with AI help. Quality and the joy of the work matter
more than speed.

**The current move:** the app is rebuilt as a **native Android app in Kotlin** in `native/`.
It keeps the logic, the learning method and the user flow; architecture, state and design are
new. The React Native app in `src/` is frozen and is the behaviour reference until parity,
then deleted. On its first start the native app **moves all the old app's data over**
(passages, tags, settings, train modes, history) and checks every record arrived.

**iPhone too:** a **native iPhone app in Swift** in `ios/` is the same app: same method,
rules, screens, text, colors, motion, data format and API, ported from `native/`. It updates
the Expo app's App Store record (`com.CalmTed.bibleByHeart`) and moves its data on first start,
as on Android. iPhone only, iOS 16 and newer; layouts stretch sensibly on wider screens. Goal:
the app as it is on Android in the App Store soon, for friends with iPhones; then it grows with
Android. After parity every feature lands on both: its `[ios]` twin task sits right under it.

Android and iPhone. Interface in English and Ukrainian only.

## 2. Product philosophy (non-negotiable)

1. **Real results, not empty hope.** The app shows whether a person *actually knows* a
   passage. No vanity metrics, nothing that rewards time in the app.
2. **Errors are pleasant, and their count is never shown.** Errors are recorded in full and
   used only inside (what to repeat, hard words, test difficulty). The person sees guidance
   ("this passage needs repeating"), never a counter. A test asserts this.
3. **Useful in real life:** graded levels ending in typing by hand, address learning, the
   streak, repetition aimed at weak spots.
4. **For believers.** It serves people who already want to learn scripture.
5. **Common sense before flexibility.** Not "could the model express it" but "would a believer
   memorizing scripture want it". A feature nobody uses is still cost.

## 3. The learning method

- A **passage** is a translation + an address range + its text, with tags.
- **Five levels** (stored as 10/11/20/21/30/40/50), from recognizing to typing the whole text
  exactly. Reference: `src/utils/generateTests/`, `src/components/levels/`.
- **Address tests** train the address separately.
- **Training session:** tests from the chosen passages (by train mode, due first; a
  passage that slipped in its latest tests comes more often, the slips never shown). Results go
  into history; a passage can level up or down.
- **History** keeps every test with its errors; stats, scheduling and difficulty come from it.
- **Streak and daily activity** count days trained; averages count active days only.

## 4. Rules that hold everywhere

These are the rules sessions break by fixing one screen. A change to one of them changes every
place it names, through the one function that holds it.

- **Tags:** a tag shows only while a live passage carries it; the swipe tag always shows, even
  empty. Every list of tags starts from `LiveTags` (editor, swipe choice, tags page, mode
  editor, filter). A hidden tag stays stored; typing its name again brings it back. The
  archive is a tag inside, never shown or picked as one.
- **Archive:** an archived passage is never trained by a train mode and never counted for one;
  only "train this passage" trains it. It stays in history and stats.
- **Deleted passages** are gone from every list but their tests still count in history and
  stats.
- **Suggestions:** a suggested passage that shares verses with a saved or chosen passage is not
  offered: not in the recommendations, the topics or the Bible order. Unchoosing brings it back.
  The dataset itself holds each verse once; only some psalms are there both whole and as their
  main verse (15, 19, 37, 139).
- **Joining passages** is offered only between passages of one translation whose verses follow one
  another (John 3:16 and 3:17, or the end of a chapter and the start of the next); with no such
  neighbor nothing offers it. The two become one new passage with both texts, the tags of both and
  the lower of the two levels; both go to the archive with their history.
- **Topic names** follow the translation's language, not the interface: English for an English
  translation, Ukrainian for Турконяк and the other Ukrainian ones, and Ukrainian for the Synodal
  (no Russian interface).
- **The text to learn** has no quote mark without its pair and no psalm title numbered apart from
  verse 1 (a title printed inside verse 1 stays). The app drops the marks through `textToLearn`
  for every level, the words that slipped and the suggestion cards; bbh-api drops the titles from
  the text it serves. The saved text itself is never changed.
- **Error counts** are stored, never rendered.
- **Durations:** under a minute shows seconds ("45 s"); a minute or more shows minutes and
  seconds ("1 min 5 s"); an hour or more shows hours and minutes ("2 h 5 min"). Stats, finish
  and every other screen.
- **Translations a passage can have:** a shipped translation, or "My own text" (no
  translation). There is no other kind; the old app's named translations are own text.
- **Milestones and records** count whole things (days, months, verses, passages). Never "the
  highest"; a record that can be beaten later is removed. One exception: the longest streak, in
  days, on the stats screen only; home and finish show the current days in a row.
- **Fresh data:** a screen showing stored data reads it again when it comes back into view, or
  the screen that changed it tells it. Nothing shows what was true before a change.
- **Translations:** the Russian Synodal is last in every list. Default by the interface's
  language (the one chosen in settings, else the phone's): Ukrainian → Турконяк; Russian phone
  with no language chosen → Синодальний (interface in Ukrainian); other → KJV, and the ESV right
  after it among the English ones. The translation is chosen before the address (numbering
  depends on it).
- **Interface language:** everything the app says, lists first and picks by default follows the
  interface's language, never the phone's; a passage's own translation decides only its address
  and its text (and, for now, the suggestion topic names, as above).
- **Language:** every string in English and Ukrainian. Ukrainian says «ти», never «ви», and is
  passive or impersonal in form: no «давай», «покажу», «тобі варто», no "let me" or
  "you should" in either language, and no gendered form for the person («ти просив»). Fedir's
  exceptions: «Спробуй пізніше» ("Try again later") and «Забув пароль?». The English says the
  same as the Ukrainian, which Fedir writes.
  The app states what happens; it does not speak of its own acts. In Ukrainian a tag is a
  «категорія», never a «тег» or a «мітка».
  No Russian interface; a Russian phone opens in Ukrainian.
- **Bottom room:** content and buttons at a screen's bottom end one gap above the navigation bar
  (and the open keyboard where a screen types), read through one function; a bottom button not for the
  typing hides while the keyboard is open, never rising above it. On a short screen the
  big picture shrinks first; answers that do not fit scroll, the prompt above them keeps its room.
  At the top, content starts one gap below the status bar and scrolls out of sight at its lower
  edge, never under it, read through one function too.
- **Offline:** nothing in learning, history, stats or backup needs the network or an account.

## 5. Where we are going (priority order)

1. **Native parity**, prettier and fast on old small phones up to tablets and foldables.
2. **First minutes are fast:** on first launch the app suggests passages in the
   interface's language from a curated dataset (popularity, topics, "learned together") the server
   gives, or the bundled copy offline; their text
   comes from the server for the cards in sight, and offline a passage's own text can always be
   typed. The person starts learning in a few taps. It opens on recommendations; topics
   and the whole list are one switch away; "Add your own" adds by hand.
3. **Train one passage** right away; it counts like any session.
4. **Stats that motivate honestly:** home shows this week and a summary line; records and
   milestones on the stats screen; the day's milestone is celebrated on home and the finish
   screen. The finish screen never shows error counts.
5. **Accounts** (optional, never required): a one-time code sent to the email, and Google. The
   server stores no password.
6. **Sync** across devices.
7. **Premium** through Google Play Billing and StoreKit 2 on iPhone, enough to cover hosting;
   one entitlement on the account, so a purchase on one phone unlocks the other when signed in.

**Learning comes first**: training gets the most polish. Passage lists stay simple. Stats and
settings are extras. **Reports:** almost every screen has a bug icon to send a report, no
account needed, queued offline; a reply email is optional.

**1.0.0:** a stranger installs it from Google Play and uses it for years without an account;
sync and payment work; no major bugs. **Before accounts:** a server admin page in bbh-api behind a password and 2FA (logs,
request and disk stats, blocked IPs). **After 1.0:** web version.

**Not goals:** iPad (for now); rewriting the API or leaving sqlite; gamification, leaderboards or visible
error counts; social features before 1.0; a third interface language; books outside the 66.

## 6. Technical principles

1. **Offline-first, forever.** The server exists only for sync, accounts, support, payments.
2. **The device is the source of truth**; the server is a synced copy.
3. **Built for sync:** state in parts (settings, passages, tags, train modes, history), every
   record with a random id and `updatedAt`, deletions as tombstones, history append-only.
   Last write wins per record; no merge screen, ever.
4. **Nothing is ever lost:** every model change ships a migration and its test; a silent
   backup before a migration; export and restore, older versions too.
5. **Accounts are optional**; provider sign-in by a provider's ID token verified on the server,
   one endpoint. On iPhone: email code, Sign in with Apple (App Review asks for it beside
   Google) and Google through the system web sheet with PKCE (no Google package); until the
   provider task, email code only. Deleting an account also revokes its Apple token.
6. **Typeable text:** passage text is normalized to a per-language whitelist (letters,
   digits, space, `. , : ; ! ? - ' "`); anything else is reported, never silently stripped.
7. **One home per concern:** addresses, passage text, theme, motion values, and each rule in
   section 4 have one definition, asked, never re-derived.
8. **Our own code, not libraries:** Kotlin + Android SDK only at runtime; JUnit in tests. Fedir
   allowed two exceptions, each behind one small class: Credential Manager (`androidx.credentials`
   + `googleid`) for Google sign-in only, and Play Billing (`com.android.billingclient`) for
   purchases only. A
   new dependency is Fedir's decision.
9. **Fast, and measured** on a real build, never assumed.

**App:** platform `View`s built in Kotlin (no XML, AndroidX, Compose), our own UI kit,
animation engine and navigator, single activity, sqlite through our own thin layer, our own
HTTP/JSON/executor. Application id `com.CalmTed.bibleByHeart`.
**iPhone app (`ios/`):** Swift 6 and Apple's own frameworks only (UIKit, Foundation, SQLite3,
Security, UserNotifications, AuthenticationServices, StoreKit 2, UniformTypeIdentifiers, Network; XCTest
in tests), no packages, no CocoaPods, no Fastlane. `UIView`s built in code (no storyboards,
XIBs or SwiftUI), our own kit, motion engine and navigator, one Swift twin per Kotlin file with
the same name. Two parts: `ios/Core`, a Swift package on Foundation only (rules, models, JSON,
API, storage behind a protocol, screen state), built and tested on Windows and the Mac; and
`ios/App`, the thin UIKit layer, an Xcode project with folder references (new files need no
project edit), built only on the Mac. Bundle id `com.CalmTed.bibleByHeart`, team `78UUZH378R`,
App Store app `6751531075`.
**One rule, two platforms:** `fixtures/` at the repo root holds JSON cases written by the Kotlin
tests' exporter (addresses, text normalization, test generation with a fixed seed, spaced gaps,
streaks, durations, live tags, daily mix); the Kotlin and Swift tests both read them, and both
apps use the same small seeded random. A rule changed on one side only fails the other's tests.
A backup made on one platform restores on the other.
**API (`bbh-api`):** Express + TS + sqlite, route → zod → controller → service. Serves every
translation; ESV is proxied and its key stays on the server. **Contract (`bbh-shared`):** wire
types; the native app mirrors them in its `api` package and the iPhone app in `ios/Core`, all
changed in the same task.

## 7. Design

**Design is function:** the likely next action is already in front; no needless taps, menus or
confirmations. **Motion explains structure**, follows the finger, is interruptible and
settles on springs; every movement has a reason; nothing makes the person wait. **One hand
first:** inputs and main buttons low, near the thumb; on screens with little content
(sign-in, password reset) the inputs sit in the centre and the main button at the bottom, and
the empty space carries the background image, never a placeholder picture. Every control has a
TalkBack (VoiceOver) label, and every screen works at the largest system font. Warm "honey" colors, one sans font,
scripture larger and airier. Screens replicate the old app unless Fedir approved a redesign
(`DESIGNS.md`). Look and feel: the AI proposes, Fedir decides.

## 8. Delivery

`staging` is where work happens; `production` is the store. Nothing is pushed by the AI; Fedir
pushes. A push to `staging` builds and uploads to the Play internal track. Debug builds and the
staging build talk to staging.biblebyheart.app; only the production build talks to
biblebyheart.app (one Gradle value, `bbh.server`); a report names the build that sent it. The keystore never
enters git. Versions continue the existing line (0.3.x); milestones in the plan carry the
version.

**iPhone:** the Mac mini at home builds and publishes through a GitHub Actions self-hosted
runner (its own macOS user, `push` only, never pull requests); GitHub's hosted macOS runners
are only a fallback. A push to `staging` uploads to **TestFlight** (internal testers: Fedir's
friends; Fedir has no iPhone); a push to `production` uploads and submits for App Review with
"What's new" in English and Ukrainian, and Fedir presses "Release". Build numbers follow Play's.
Xcode's automatic signing with the App Store Connect key, which lives only on the Mac. Sessions
reach the Mac only through `scripts/mac.ps1` over SSH (`bbh-mac`); a UI flow is checked in
XCUITest on its simulator and looked at in screenshots.

## 9. Working together

**Fedir leads** on what the product is and feels like: flow, wording, taste, priorities, the
plan. He tests on his phone. He cannot review every technical detail.
**The AI leads** on technical design, code quality, tests, speed, security, finding risks. It
cannot feel the app, can misread intent, forgets everything but these docs, and tends to fix
the one screen it was told about instead of the rule behind it.

- Feel, look and flow: the AI proposes, Fedir decides. Proposing is part of the job, not only
  when asked: a barrier to understanding, needless taps, a nicer look, a missing kind of test, a
  new level variant. A proposal is never built before Fedir says yes.
- Technical and security: the AI decides within these docs and says what and why.
- When unsure: ask. When Fedir's request clashes with a rule here or is likely a mistake,
  say so plainly; that is not a refusal.

## 10. Locked decisions (do not re-ask)

| Topic | Decision |
|---|---|
| Platform | Android in native Kotlin; iPhone (iOS 16+) in native Swift, UIKit in code. No Kotlin Multiplatform: shared JSON fixtures keep the rules equal. |
| Dependencies | Kotlin + Android SDK at runtime only; JUnit in tests. Exceptions: Credential Manager for Google sign-in, Play Billing for purchases. iPhone: Swift + Apple's own frameworks only; XCTest in tests. |
| Old app data | Moved on first start, checked record by record. Missing records: a calm screen, "Try again" and "Send a report"; old data never deleted. Only the day-old copy readable: moved, streak kept, a calm note with its date. |
| Suggestions | Curated dataset served by bbh-api, changed on its admin page (add, remove, reorder); the app shows its bundled copy only when the server does not answer. The server keeps aggregate "learned together" stats only from phones that turned on anonymous statistics (off by default). The suggested passages' text is not bundled: bbh-api serves it, many passages a request, fetched only for the cards near sight. |
| Backup | Silent snapshot before every migration; export through the share sheet; restore accepts older versions. No Android cloud backup. |
| Android SDK | Compile and target SDK 36. |
| Text sources | bbh-api serves every translation, and the suggested passages' text with its remembered part; the app ships no Bible text and never holds the ESV key. ESV text kept on the phone: at most 500 verses and half of any book, typed-by-hand ESV verses included; archived passages' ESV text is dropped first. Sync carries an ESV passage's address, never its text. |
| Provider login | Native SDK token, verified server-side; one endpoint. |
| API version | Moves only when an existing call changes shape. |
| Git | Only `scripts/commit-task.ps1` commits; only Fedir pushes. |
