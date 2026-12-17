# App Store listing (draft for Fedir)

The texts, privacy answers and screenshots for the App Store record `6751531075`
(`com.CalmTed.bibleByHeart`). Fedir edits and pastes them into App Store Connect; nothing here
is uploaded by a script except "What's new" (`whats-new/<locale>.txt`, sent with every push to
`production`).

## Texts

### English (en-US)

- **Name** (30): Bible by Heart
- **Subtitle** (30): Learn Bible verses by heart
- **Keywords** (100): bible,verses,scripture,memorize,memory,learn,psalms,gospel,christian,study
- **Promotional text** (170): Learn the passages you choose, with their address, step by step
  from the first word to typing the whole text yourself.
- **Description**:

  Bible by Heart helps you memorize Bible passages: the text and its address, so you can
  recall them away from the phone.

  - Choose passages from recommended topics or add your own, in several translations.
  - Learn each one in five levels, from recognizing it to typing the whole text exactly.
  - Train the address on its own.
  - Passages you already know come back less often; the ones that slip come back sooner.
  - See your days in a row, your levels and your progress, never a count of mistakes.
  - Reminders at a time that suits you.
  - Works offline, without an account. An account is only for keeping your data across
    devices.

  The app does not replace reading the Bible: it keeps only the passages you chose to learn.

### Українська (uk)

- **Назва** (30): Біблія напам'ять
- **Підзаголовок** (30): Вивчай вірші з Біблії напам'ять
- **Ключові слова** (100): біблія,вірші,писання,напам'ять,вивчати,псалми,євангеліє,християнин
- **Рекламний текст** (170): Вивчай уривки, які обираєш, разом з їхньою адресою: крок за
  кроком від першого слова до того, щоб надрукувати весь текст самому.
- **Опис**:

  «Біблія напам'ять» допомагає вивчати уривки з Біблії: текст і його адресу, щоб ти міг
  згадати їх і без телефона.

  - Обирай уривки з рекомендованих тем або додавай свої, у кількох перекладах.
  - Вивчай кожен на п'яти рівнях: від того, щоб упізнати, до того, щоб точно надрукувати
    весь текст.
  - Тренуй адресу окремо.
  - Те, що вже знаєш, повертається рідше; те, що забувається, повертається раніше.
  - Бач дні поспіль, рівні та поступ, але ніколи не кількість помилок.
  - Нагадування в зручний для тебе час.
  - Працює без інтернету й без акаунта. Акаунт потрібен лише щоб зберігати дані на кількох
    пристроях.

  Застосунок не замінює читання Біблії: у ньому лише уривки, які ти обрав вивчати.

The Ukrainian name is a proposal: the Play listing and the app itself are named "Bible by
Heart" in both languages so far; keep it the same if Fedir prefers.

## Privacy ("App Privacy" in App Store Connect)

No tracking; no third-party analytics or advertising SDKs. Data collected, none used for
tracking:

| Data type | Linked to the person | Purpose | When |
|---|---|---|---|
| Contact Info → Email Address | Yes | App Functionality | Only with an account (email code, Apple or Google) |
| Identifiers → User ID | Yes | App Functionality | Only with an account |
| User Content → Customer Support | Yes when an email is added, else No | App Functionality | Only when the person sends a report |
| Diagnostics → Other Diagnostic Data | No | App Functionality | A report carries the screen name and the app and iOS versions |

Not collected: passages, history and settings stay on the phone (until sync exists; then
"User Content → Other User Content", linked, App Functionality, is added). Bible text is
fetched by address only, with no account attached.

## Screenshots

App Store Connect needs the 6.9" iPhone set (1320 × 2868; it scales them for smaller
iPhones); no iPad set, as the app is iPhone only.

Plan: the same five screens as the Play listing (`docs/store/<language>/`: passages, levels,
training mode, stats, reminders), in both languages, from the simulator through the Tour UI
test with sample data (`scripts/mac.ps1 seed 6`, then `scripts/mac.ps1 tour Tour en|uk`), framed
by a variant of `scripts/storeScreenshots.mjs` at 1320 × 2868. A session does this after the
first build on the Mac.
