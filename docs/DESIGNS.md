# DESIGNS — screens Fedir approved

**Scripture font:** no serif anywhere. Scripture is set in the interface's sans, larger and with
airier lines. Where a note below says "serif", read it as the scripture style.

What Fedir decided about each proposed screen, so the session that builds it follows the
approved design, not the first proposal. Demos are made in `native/build/screenshots/`, which is
not in git and is cleaned now and then, so this file is the only record. A screen marked **build from these notes** has Fedir's changes and
no new demo: it is built straight from here, and Fedir checks it on his phone.

**Action buttons at the bottom:** changed by Fedir after trying 0.3.20. On every screen the
action buttons sit at the bottom in thumb reach, also when the content is short and leaves room
above them. That room carries the background image or stays empty, never a placeholder picture
(changed by Fedir: no placeholder pictures anywhere). Repeated
by Fedir many times: everything the person touches (inputs too, not only buttons) sits low, near
the thumb; when a screen has little text, the text stands in the middle of the screen, not at the
top. This holds for the API's web pages (the password reset) as well. **The one exception:** the
passage list keeps its search, sort and filter at the top, above the list (decided by Fedir:
search is not a priority there); its add button stays at the bottom.

**The top of every screen:** the first content starts one gap (24 dp) below the status bar, and
content that scrolls goes out of sight at the status bar's lower edge, never under it.

**Big pictures sit above the content:** decided by Fedir. A screen's big picture (the finish
screen's cup, any later illustration) goes at the top, above the title and the content, as the
eye's anchor, never in the room between the content and the buttons. Its size is about the old
app's (the finish cup was 195 × 187 dp): not so big it pushes the content down, not so small it
reads as an icon. A picture the old app already has is ported from `src/svg/`, not redrawn.
Until a screen has its own picture it has none, and its content stands in the middle of the
screen (as much room above it as below), the main button at the bottom: every form screen's column
does this (report, both sign-in steps, the old-data notes; changed by Fedir from
"lower than the middle"). The account forms (the email and the code from it)
carry the account backdrop in the empty space. The report screen has no picture (changed by Fedir).

**Greeting picture:** decided by Fedir. The whole sword in color (as home's trained-today one),
on the screen's own background with no card behind it, taking at most 40% of the screen's height
from the top; the buttons stay at the bottom. One greeting screen, no second step: "What it is
for" (offline first, an account only for syncing; gradual learning from the address to every
word; a few minutes a day) and "What it is not" (not a game, not a Bible reader).

## Onboarding picker — build from these notes (`picker-views`)

Approved:
- The three views (For you, Topics, All) lie side by side; a sideways swipe anywhere on the list
  moves between them on a spring. The switch is **variant A**: a pill with the three names under
  the translations, a gradient plate under the current name following the swipe.
- Translations in one row that scrolls sideways.
- Start shows how many are chosen: "Start learning · 2".
- Topics: each topic a heading with its three most learned passages and "All 31 ›" that opens
  the whole topic.

Changed by Fedir:
- **Card:** the address and the passage part closer to the old app's card, the text a little
  smaller. The round add button stays, but its icons are our own, in the app's style, and can
  take gradients (for example on outlines). The opened whole text shows the remembered part
  **without amber**.
- **Topics** are situational or goal-based, not generic. Approved, fifteen, one per passage:
  Sharing my faith, Forgiveness, Who I am in Christ, Fear and worry, Suffering, Purity, Devotion,
  Learning to pray, Praise, The Word in my heart, Loving others, Wisdom for every day, Work and
  money, Christmas and Easter, Heaven and Christ's return.
- **All:** in Bible order, with no book headings (each address already names its book) and no
  "in Bible order" label (it is obvious).
- **Add your own** is a separate button, set apart; no "Not here?" line.
- Changed by Fedir after trying 0.3.20: **no hint line over For you** ("Найчастіше вивчають —
  угорі…" / "Most learned first…" goes entirely), and the topic **Sharing my faith is renamed
  "Основи віри"** (English "Foundations of faith").

## Address picker — build from these notes (`address-picker`)

The old app's look stays (round cells, the picked ones in the gradient). Approved:
- The translation in one sideways row above the books; tapping another renames the books at once;
  after the book, the translation's name stays under the title.
- A range by a second tap: one tap picks a verse and the Add button rises; a tap on a later verse
  makes the range (ends filled, the verses between ringed); a tap on a picked verse starts again
  from it. The old "Extend range" button, its extra steps and the long press go.
- Across chapters: once a verse is picked, "Go on into chapter 4 ›" moves on and keeps the start.
- The title and the Add button say what is picked so far ("John 3:16-18"), in the translation's
  language; the old Done tick goes.
- Too long (over 500 verses, or across chapters more than half the book): Add stays dim and one
  line says "Too long to learn as one passage."
- Each step slides in from the side it comes from; back slides it back.

Changed by Fedir:
- **Everything always fits on the screen** (books, chapters, verses: no scrolling).
- **No Old and New Testament headings.**
- **No whole-chapter button** (not a popular option for now).

## Passage editor — build from these notes (`passage-editor`)

Approved: one screen for a new and a saved passage.
- The address is the title (tap opens the address picker); the translation a chip under it.
- The text reads as scripture in a card with Edit at its corner; Edit turns it into a field with
  Done and "Put back the KJV text" (asks only when the text was changed by hand). An empty text
  is fetched by itself; "My own text" opens straight in the field.
- Repeat every N days with − and +, and the next date under it.
- Tags as chips: the passage's filled with ×, the others plain to tap, "+ New tag".
- No error counts: the words that slip most are softly marked in the text, and one line says
  "Often mixed up with John 3:18", no numbers.
- About this passage at the end: added, last trained, how often and how long in all, when each
  level was reached.
- The bottom button in thumb reach: "Add John 3:16-17" for a new passage, "Train this passage"
  for a saved one. Archive at the end; Delete only for an archived passage, after a confirm.

Changed by Fedir:
- **No "changes are kept as you make them":** a saved passage keeps the old app's Save in the
  header and the "discard changes?" question on back.
- **The level selector** (five round steps, "Level 3 is ready ›") goes lower on the screen, or
  behind an extra label or button.
- **"My own text"** is the last choice in the address picker's row of translations; with an
  address it opens the editor with an empty field. Book names and verse numbers follow the
  interface language (Ukrainian → Турконяк's numbering, otherwise the KJV's); the passage is saved
  with no translation.
- **An ESV passage has no Edit**: its text is not stored (the ESV limit); own wording goes through
  "My own text".
- **Untypeable characters** in a typed or pasted text: the common ones are turned quietly into
  their typeable twins (’ → ', “ ” → ", — → -), any other is pointed out softly under the field
  before Done.
- **Picking another address after a hand change** asks first: "Drop the text you typed?".

## Training: the frame and level 1 — approved (`training`)

- Top row: ✕ to leave, the progress in the middle, the report bug on the right.
- Progress without wrong marks: one dot per test, done ones filled, the current one a wide pill,
  the rest empty; tapping a done dot looks back at it. Past 13 tests, a thin bar that fills
  **non-linearly: a little faster at the start and slower later**. No red, no numbers.
- A level chip under the top row opens a sheet with the five round steps. "Perfect tests 2/5"
  becomes a plain sentence.
- Changed by Fedir: **picking another level replaces this test once with a new one at that level,
  and its answer counts.** The note says the test will change ("завдання зміниться"), not that it
  is asked again or not counted.
  Changed by Fedir after trying 0.3.20: the note in Ukrainian reads **"Зміна рівня генерує
  завдання заново"** (English: "Changing the level makes the test anew").
- Changed by Fedir after trying 0.3.20: **the dots move gradually**: going on to the next test,
  the wide pill eases down to a normal dot (and the next one widens) instead of jumping.
- The prompt at the top, the answers at the bottom in thumb reach. Level 11's options are set in
  the scripture serif.
- A right answer fills with the gradient and a check, a short vibration, then the next test
  slides in from the right.
- A wrong answer, no red: the picked one quiet and crossed out, the others quiet, the right one
  outlined with a check, one calm line ("It is John 3:16."), **without "Have another look."**;
  Continue asks the same test again.
- Leaving (✕ or back) opens a sheet: "Keep training" on top, "Leave" under it.
- Changed by Fedir after trying it:
  - **A sideways swipe opens the previous test.** While looking back, only the shown test's dot
    is wide; the unfinished test's dot is only outlined, not wide.
  - **No "It is …" line for simple errors** (level 1 and the like at other levels): the marked
    answers say it already. Helper lines are not overused.
  - **A missed test moves one or more tests ahead** instead of being asked again right away
    (unless it is the last), since answering right just after seeing the answer is too easy.
- Changed by Fedir for the passage list: adding a passage after onboarding goes
  through one Add button with two ways, **from the suggestions** and **by hand**. Built as the plus
  opening a two-row choice; the suggestions are onboarding's picker with "Add · N", without the
  passages saved already (not yet seen by Fedir).

## Training: levels 2 and 3 — approved (`training-l2-3`)

Same frame and same calm wrong answer (no "Have another look." anywhere in training).
- Level 2: the verse in the scripture card, one button "Pick the address ›". The address picker
  rises as a sheet, without the translation row; its button "Check John 3:16" checks at once.
- A wrong address: the right one outlined with a check, the picked one crossed out, one calm line.
- After the same test is missed a third time, a quiet amber line under Continue: "Too hard for
  now? Step back to level 1". No count shown.
- Level 2 by first words: the address large on top, the field right above the keyboard, the
  matching passages rising above it (at most three, from two letters), the typed part in bold amber.
- Level 3: gaps drawn as lines of the word's width, the next gap a thick amber line; the words as
  serif chips at the bottom in alphabetical order; a right tap flies the word into its gap.
- A wrong word: the right word shown in its gap in an amber ring, the chip crossed out, one calm
  line, Continue; the words already put back are kept.
- Once every word is back, "Pick the address ›" follows, as at level 2.

## Training: levels 4 and 5 — approved (`training-l4-5`)

- Level 4: the address large on top, the field in the scripture serif, the word row just above
  the keyboard (only the passage's own words that start with what is typed; Enter takes the
  first; a lone dash or colon comes along by itself). No "Press Enter to select…" line.
- Letters that don't fit turn quiet over a dotted amber line, with "This does not fit the
  passage yet." Nothing counted.
- A wrong word: the right word ringed in place, the picked one crossed out, Continue starts again.
- A part of a longer passage: the sentences around it quiet with "…", its first words already in
  the field.
- With the address given, the test ends by itself on the last right word; without it, the text
  settles into the card and "Pick the address ›" follows.
- Level 5: no word row, a plain "Check" button (no tries-left number). A missed check cuts the
  text back to the right part plus the next letter in bold amber ("Almost. It goes on with “b”;
  carry on from there."). When the tries run out, the right word ringed and Continue.
- Pasting or whole-word suggestions are refused: a calm line the first time, a slip the next.
  Gboard shows suggestions even when asked not to, so this guard is needed.
- Step back: the same quiet amber line after 5 minutes on one test (10 at level 5).
- Decided by Fedir: **glide (swipe) typing and autocorrect are refused like pasting**, since they
  put in a whole word at once; retyping by gesture is not allowed.
- Decided by Fedir: **a test left unfinished (✕ → Leave) stores nothing**; only finished tests and
  step backs go into the history.

## Finish screen — approved (`finish`)

- Top: "WELL DONE", one line "12 min 5 s · 3 passages" (durations as VISION says), the days in
  a row in amber.
- Decided by Fedir: **the milestone cup** (`ui.art.TrophyCup`), minimal and filled in one flat
  yellow (`Palette.trophy`: light #F0B400, dark #FFC814; no brown, no gradient), sits above
  "WELL DONE" at 140 × 140 dp. The room above the buttons keeps no picture.
  The confetti still bursts only on a tap on the celebration block.
- A level earned is offered at once in a gradient-outlined card: the five round steps, one line
  why (counts clean runs, never slips), **Train at level 3** / **Not yet**. Several at once: one
  card, a row per passage, one **Train at the new levels**. When levels rise by themselves, the
  card only says so.
- Trained: one row per passage with its level as five small dots and the minutes; a tap opens it.
- A passage with any slip gets "Worth repeating soon" in the repeat red, and the words that
  slipped in the serif. No numbers.
- Bottom: **Continue**, and above it, only when something needs repeating, **Repeat … now**.
- Changed by Fedir after trying 0.3.20, Ukrainian wording: the title **"Чудова робота"** (was
  "Молодець"), the trained rows' heading **"Повторено"** (was "Натреновано"), the repeat button
  **"Повторити ці три ще раз"** (was "Повтори ці 3 зараз"). English stays "Well done" and
  "Trained"; its repeat button follows as "Repeat these three again".

## Stats and day screen — approved (`stats-redesign`)

Built as the demo shows (its code in `stats-redesign/src/StatsDemo.kt.txt`). No error counts
anywhere.

- **Stats page**, top to bottom: the score with "ⓘ"; one line under it ("34 verses by heart ·
  8 passages at level 5"); **Days** card: days in a row, best streak, days trained, a heatmap of
  about four months (a deeper amber for more verses), a big **Open the calendar** button in place
  of the clock icon; **Where your passages are**: one bar per level (verses), "8 · 34 verses"
  beside it, level 5 in the gradient, a tap on a level opens its passages (the per-level tiles
  go); **Milestones** (in place of the records, which named "the highest"): the next whole-number
  milestone of each kind, named by its goal alone ("10 days in a row", no "Next:"; «Віхи» in Ukrainian) (days in a row, verses learned, passages learned, hours of training,
  repetitions), each with a bar and "34 of 50"; **Recent level-ups**; **Worth repeating soon** with
  "Repeat these two"; **Time** at the end: per day trained (with its change), all together,
  sessions. Dropped: per week, average test, average session.
- **Motion, top to bottom:** the score opens at last month's value, "+96" rises into place beside
  it, then the number counts up on a gentle spring; then the heatmap's cells pop in, each growing
  a little past its size and settling, **in order**: a sweep from the oldest week to today (not
  random); then the level bars grow out one after another.
- **Day screen** (from the calendar): a week strip on top (trained days filled, the shown day
  ringed; tap or swipe to move: everything under the title follows the finger, past halfway or
  flicked it slides out and the next trained day slides in on the move spring, with no day that way
  it moves a third as far and bounces back; the month calendar moves the same way, its next month
  sliding in beside it as it is dragged, the month's name sliding inside its own room), the date and "Day 12 in a row", one card with the day's score,
  minutes and verses, the milestones reached that day, "Rose a level", then each session ("Morning ·
  7:40–7:52") with its passages, level and minutes; a passage that slipped gets "Worth repeating
  soon" and the slipped words, and one button at the bottom repeats it.

## Passage list — changed by Fedir after trying 0.3.20

- **The level filter is a range, from … to**, instead of tapping each level on and off.
- Decided by Fedir: **one range picker only**, for the level; the highest-level filter goes.
- **A long press that expands a passage is animated a little**, not instant.
- Search, sort and filter stay at the top, the exception to "low near the thumb" (see the top of
  this file).

## Report form — changed by Fedir after trying 0.3.20

- The title is **"Зворотний зв'язок"** (was "Напиши нам"); English "Feedback" (was "Write to us").
- The intro loses its ending **"без акаунта, нічого більше"** (English: "no account, nothing
  else"); it still says what goes with the text.

## Home illustration — decided

- By season: the **manger in the Christmas season**, the **crown of thorns and the empty tomb at
  Easter**, a **sword the rest of the year**. Until the production release it is as in the old
  app: the manger in December, the sword (the old app's mark) the other months. The Easter
  pictures come after the release, drawn as our own artwork and approved first.
- **No movement for now** (none of the proposed manger motions).
- Every picture is an **outline until today is trained**, then in color, so it shows the day's
  state at a glance.
- Easter (not a priority), by the **Western date**: the **crown of thorns** for his death through
  Holy Week (Palm Sunday to Saturday), then a **dove** in place of the empty tomb (changed by
  Fedir) from Easter Sunday for 40 days to Ascension. From **Good Friday to Easter Sunday** the
  app's theme turns **red in place of the amber**. Drawn and proposed (`ui/art` CrownOfThorns
  and Dove; demo `easter-sheet.png`): woven brown branches with thorns and its shadow; a white
  dove after Fedir's reference picture (wings raised high, long tail, olive branch in its beak, fine
  feather lines) in a soft gold glow; Fedir's verdict pending.

## Home: milestones of the day — decided by Fedir

- On a day a milestone is reached, home's summary line under the week bars becomes a
  **celebration block** naming it ("100 verses learned!"); the next day the usual summary is back.
- **A tap on it bursts confetti with a happy vibration**, again on every tap that day. The confetti
  flies out from where the finger touched (the block's middle when no finger did: keyboard,
  TalkBack), on home and on the finish screen.
- The block's icon is the same milestone cup as on the finish screen, 28 dp high.
- **The finish screen celebrates it too**, when the training reached it.
- Milestones count whole things only (VISION, "Milestones and records"): days in a row (10 days,
  1 month, 6 months, 1 year, 500 days, 2 years, 1000 days, then every year), verses learned (5, 20,
  50, 100, 200, 500, 1000, 2000, 5000, 10 000, 20 000, 30 000), passages learned (5, 20, 50, 100,
  200, 500, 1000), hours of training (1, 5, 10, 20, 50, 100, 200, 500, 1000), repetitions (100,
  500, 1000, 2000, 5000, 10 000, 20 000, 50 000, 100 000). Nothing that names "the highest" or "the
  most in a day" is a milestone. The day screen names the milestones reached that day.

## Settings — approved with changes (`settings`, second pass `settings-2`)

Decided by Fedir:
- **One page (A)**, not the old app's list of pages: groups under an overline heading, each a
  card. On/off settings switch right in the row, a few choices are chips in the row, only lists
  open a page of their own.
- **Every row has an icon** at its start: our own line icons in the amber text-mark color.
- The order, dropping the passages-only export and import (only the whole backup stays),
  developer mode and the log behind the password in About: as proposed, no objection.
- Fedir left the **set of settings** open to rethink: drop what is not needed, add what would
  serve better. He approved the second pass's set below, with his wording.

Second pass, approved: Training (train modes ›, level up without asking, vibration, text size
as three "A" chips, scaling all text, not only scripture), Reminders (remind me, not on a day already trained; When ›:
the usual time or one set time, in place of the old list of times with days), Home (what the
week's bars count), Passages (translation for new passages ›, in place of the old list of the
person's own translations; the tag a swipe puts ›), Look (language ›, theme chips), Backup
(save, with the date last saved; restore, also an old-app file), Account (sign in ›, share
anonymous statistics, off), About (feedback ›, version, privacy, terms).

Wording changed by Fedir (Ukrainian; English follows the same sense):
- **«Автоматичне підвищення рівня»**, no line under it (English "Automatic level up").
- **«Увімкнути сповіщення»** in place of «Нагадувати тренуватись» (English "Turn on
  notifications").
- **«Автоматичне визначення зручного часу»** for the usual-time choice (English "Find a good
  time automatically"); off, one time set by hand.
- The Home group is **«Головний екран»** (English "Home screen"); its row is **«Графік
  відображає»** (English "The chart shows"), chips Вірші / Хвилини / Заняття.
- Sign in: the line under it is **«Для збереження історії онлайн»** (English "To keep your
  history online"); «Не обов'язково…» goes.
- Anonymous statistics: the line ends **«…для налаштування рекомендацій»** (English "…to tune
  the suggestions"), in place of «щоб краще радити».

## Sign-in — look approved (`login-register`)

Fedir approved the general look of the account pictures, not their colors or exact styles: a vector
background (an accent stripe at the top left, soft surface bands at the top right and the bottom)
and an icon at the start of the email field (an envelope). Fields are centered in the space above
the buttons, lower than the middle, so they sit in thumb reach. Not built: the Facebook button.
**Sign-in by email code** (Fedir chose it in place of passwords): the first screen asks the email
(Send the code), the second the six digits from the email, which sign in as soon as they are whole,
with Send a new code under Sign in; there is no register or password reset form. **Google:** one
outlined button with Google's mark under Send the code, labelled **«Увійти через Google»** (Fedir;
English "Sign in with Google"); it hides while the keyboard is open. The agreement is the line under
the buttons, «Вхід означає згоду з документами: …» (English "Signing in means agreement with the
Privacy policy and the Terms of use"), for the code and for Google alike, since the first sign-in
makes the account; the register form's agreement switch went with that form.

## Look values — decided

- **Colors, light:** white background, warm off-white cards #F8F3EA, gold→amber gradient
  #FFD66E→#FFA94D on filled buttons and marks, dark-amber text marks #9A5A00, text #3A322A.
  **Dark:** background #2A2622, cards #332E28, gradient #B07318→#B35A1C, text marks #E8A23A.
  "Needs repeating" and danger are reds kept apart from the amber. Empty marks (untrained
  days) are a light warm gray that stays visible on white.
- From the old app: 2 px gradient outlines on secondary buttons and inputs, corners 20
  (inputs 22), bold uppercase headings. One sans font.
- **Springs:** quick (stiffness 700, damping 0.85) for small controls, move (380, 0.8) for
  cards and screens, gentle (200, 1.0) for large settles. Reference Fedir likes: the Monobank
  app's card flow (parts move one by one, a touched element grows into its details, a
  horizontal swipe moves to the next item and past the last one to its settings).
- **First-open motion** (asked by Fedir; values to try on the phone): on the first start the
  welcome's sword rests 300 ms in the middle of the screen, where the starting window's icon
  stood, at 60% of its size, then settles into its place on the gentle spring; 150 ms later the
  words arrive one after another (each fades in and rises 18 dp on the move spring, 90 ms apart),
  and the buttons 150 ms after the last words, then the bug: the whole opening under 2 s. Every
  other screen barely moves: the passage list's first cards rise in one after another as the
  suggestions do (each from 32 dp further down than the one before); a session's first test shows
  its answers 250 ms after the question, rising in in turn; home's picture settles from 112% of
  its size on the gentle spring while this week's bars grow from an empty day's height one after
  another; the toolbar rises on the move spring. Each plays once per screen opened, not when coming
  back to it.
- **Home:** a floating bottom toolbar pill (Passages, a wide gradient Train, Stats); settings
  and the report icon small at the top. With more than one train mode, Train grows into a
  sheet of them. The toolbar rises on the move spring, its items sink on the quick spring. The
  days-in-a-row line stays. This week's bars fill the room between the picture and the
  toolbar, one bar a day with its number, today bold, a summary line under them; what they
  count is set in settings (verses by default). A heatmap may later be the other choice,
  never both.
- **Seasons:** the manger at Christmas, the crown of thorns through Holy Week and the dove from
  Easter Sunday to Ascension (Western date), a sword the rest of the year;
  our own drawings, approved by Fedir; an outline until today is trained, then in color. From
  Good Friday to Easter Sunday the amber turns red.
- Screens replicate the old app unless redesigned here. Login and the address picker's look
  are kept.
