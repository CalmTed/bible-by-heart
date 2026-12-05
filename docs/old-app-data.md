# Old app data on the device

> Where the React Native app (`src/`) keeps its data on an Android phone, and what it looks
> like, for the native app's first-start migration. Checked against the code in `src/`,
> `react-native-storage` 1.0.1 and `@react-native-async-storage/async-storage` 2.2.0. The
> samples below were produced by running the old app's own reducer, not written by hand.

## Where

Both apps are the same Android package (`com.CalmTed.bibleByHeart`), so after the update the
old files are still in the app's private folder and the native app can open them directly.

| What | Where | Notes |
|---|---|---|
| The whole app state | sqlite file `databases/RKStorage`, table `catalystLocalStorage(key TEXT PRIMARY KEY, value TEXT NOT NULL)`, row `key = 'data'` | `context.getDatabasePath("RKStorage")`. AsyncStorage's legacy backend: the "next storage" (Room) flag is not set anywhere. Opened through `android.database.sqlite`, which also reads a pending `-wal` file. |
| Rolling daily backup | same table, `key = 'backup'` | The state as it was at most a day earlier, same shape. |
| Pre-conversion snapshot | same table, `key = 'preConvertBackup'` | Written once, before the first state-version conversion the install ever ran; an older shape. May be missing. |
| Log | same table, `key = 'logs'` | A list of strings. Not user data. |
| API check cache | `apiVersionLastCheck`, `apiVersionStatus` | A number and a boolean. Not user data. |
| Library probe | `__react_native_storage_test` | The bare string `test`, not JSON. Ignore. |
| Login tokens | `shared_prefs/SecureStore.xml` (expo-secure-store), keys `accessToken`, `refreshToken` | Encrypted with a key in the Android Keystore. Not part of the migration. |

Nothing else of the user's is kept inside the app: exports and backup files go to a folder
the user picks, outside the app. Reminders are scheduled with the system by
expo-notifications; `settings.remindersList` holds what they are.

## The value envelope

`react-native-storage` stores every value as JSON text of this envelope:

```json
{"rawData": <the value>}
```

An `expires` field would sit next to `rawData`, but the app sets `defaultExpires: null`, so it
is never written. The state is `rawData` of the `data` row.

## The state, version `0.1.1`

`rawData.version` says the shape. The current shape is `0.1.1` (type `AppStateModel010` in
`src/models.ts`). A phone that never opened a build with this shape can still hold an older
one (`0.0.4` … `0.1.0`); `src/utils/stateVersionConvert.ts` converts them forward.

Everything the migration carries over:

| Field | Meaning |
|---|---|
| `passages[]` | The passages (below). |
| `testsHistory[]` | Every finished test (below). Append-only in practice. |
| `testsActive[]` | The tests of an unfinished training session; empty when none is open. |
| `settings` | Interface language, theme, toggles, reminders, translations, train modes (below). |
| `filters`, `sort`, `statsDateRange` | Passage-list filters, list order and the stats range. |
| `lastBackup`, `lastChange` | Times in ms. |

Not user content: `apiVersion`, `dateSyncTry`, `dateSyncSuccess`, `userData` (account
profile, all `null` without an account), `broadcastMessages`, `updateMessages`,
`feedBackMessages` (empty lists in practice).

### Common rules

- **Times** are milliseconds since the epoch; `0` or `-1` mean "never".
- **Ids** are random integers below one billion (`genId`), unique only within their list.
- **Tags are plain strings** on each passage; there is no tag list of its own. Tag names also
  appear in `filters.tags` (a hide-list), `settings.leftSwipeTag` and each train mode's
  `includeTags` / `excludeTags`. `"Archived"` is the built-in archive tag; `"\u0000NoTags"`
  in `filters.tags` means "passages with no tags".
- **Addresses** are 0-based: `bookIndex` 0 = Genesis, 42 = John; `startChapterNum` 2 is
  chapter 3. `endChapterNum` / `endVerseNum` are `null` for one verse; some older passages
  store one verse as start == end.
- **Levels:** passage levels `1`–`5`; test levels `10, 11, 20, 21, 30, 40, 50`.

### Passage

```json
{
  "id": 898389436,
  "ownerId": null,
  "address": { "bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15,
               "endChapterNum": 2, "endVerseNum": 16 },
  "versesNumber": 2,
  "verseText": "For God so loved the world, that he gave his only Son. Whoever believes in him should not perish but have eternal life.",
  "verseTranslation": 1,
  "dateCreated": 1796029200000,
  "dateEdited": 1796029200000,
  "dateTested": 1796029212000,
  "minIntervalDaysNum": null,
  "selectedLevel": 1,
  "maxLevel": 1,
  "upgradeDates": { "1": 1796029200000, "2": 0, "3": 0, "4": 0, "5": 0 },
  "isNewLevelAwalible": false,
  "tags": ["Favourites"],
  "isReminderOn": false,
  "isCollapsed": false
}
```

- `verseTranslation` is the `id` of an entry in `settings.translations`, or `null` for
  "other" (no translation named).
- `verseText` is stored as the user saw it, not normalized: text fetched from the ESV can hold
  a heading line, `\r\n` line breaks and `[13]` verse markers, for example
  `"ESV\r\n[13] But we ought always to give thanks to God for you, …"`.
- `upgradeDates` maps each passage level to the time it was reached, `0` if never.
- `minIntervalDaysNum` + `isReminderOn`: the passage's own "repeat every N days".
- `isCollapsed`: the row is collapsed in the list.
- A one-verse passage with no translation named:

```json
{ "id": 629046234, "ownerId": null,
  "address": { "bookIndex": 18, "startChapterNum": 22, "startVerseNum": 0,
               "endChapterNum": null, "endVerseNum": null },
  "versesNumber": 1, "verseText": "Господь мій пастир, тож не матиму нестатку.",
  "verseTranslation": null, "tags": [], "...": "same fields as above" }
```

### History entry (`testsHistory[]`, same shape in `testsActive[]`)

Short keys, to keep a long history small:

```json
{
  "i": 249182176,
  "si": 9285709,
  "pi": 898389436,
  "ui": null,
  "td": [[1796029200000, 1796029204000], [1796029208000, 1796029212000]],
  "f": true,
  "l": 10,
  "d": {},
  "en": 1,
  "et": ["wrongWord"],
  "wa": [],
  "wp": [],
  "ww": [[1, "lovd"]],
  "errorNumber": null,
  "errorType": null
}
```

| Key | Meaning |
|---|---|
| `i` | test id |
| `si` | training session id (shared by the tests of one session) |
| `pi` | passage id (may point to a passage deleted since) |
| `ui` | user id, always `null` |
| `td` | one `[start, finish]` pair per try, in ms |
| `f` | finished |
| `l` | test level |
| `d` | test data: `addressOptions`, `passagesOptions` (whole passages), `missingWords` (word indexes), `showAddressOrFirstWords`, `sentenceRange` (`[from, to]`); all optional |
| `en` | error count, `null` or `0` when none |
| `et` | error types: `wrongAddressToVerse`, `wrongVerseToAddress`, `wrongWord`, `wrongFirstWord`, `moreThenOneCharacter`, `downgrading`, `other` |
| `wa` | wrong addresses picked |
| `wp` | wrong passage ids picked |
| `ww` | wrong words: `[word index, what was typed]` |
| `errorNumber`, `errorType` | leftovers of an older shape on every entry, always `null`; ignore |

### Settings

```json
{
  "langCode": "en",
  "theme": "auto",
  "devModeEnabled": false,
  "devModeActivationTime": null,
  "chapterNumbering": "vestern",
  "hapticsEnabled": true,
  "soundsEnabled": true,
  "compressOldTestsData": true,
  "autoIncreaseLevel": true,
  "leftSwipeTag": "Archived",
  "remindersEnabled": true,
  "remindersSmartTime": true,
  "remindersList": [],
  "translations": [
    { "id": 6, "editable": false, "name": "Переклад Турконяка", "sourceId": "ukr-turk", "addressLanguage": "ua", "isDefault": false },
    { "id": 1, "editable": false, "name": "ESV®", "sourceId": "esv", "addressLanguage": "en", "isDefault": true },
    { "id": 7, "editable": false, "name": "Синодальный перевод", "sourceId": "rus-syn", "addressLanguage": "ru", "isDefault": false },
    { "id": 3, "editable": false, "name": "Переклад Хоменка", "sourceId": "ukr-hom", "addressLanguage": "ua", "isDefault": false },
    { "id": 4, "editable": false, "name": "Переклад Куліша та Пулюя", "sourceId": "ukr-kul", "addressLanguage": "ua", "isDefault": false },
    { "id": 5, "editable": false, "name": "Переклад Огієнка", "sourceId": "ukr-ogi", "addressLanguage": "ua", "isDefault": false }
  ],
  "homeScreenStatsType": "auto",
  "homeScreenWeeklyMetric": "verses",
  "trainModesList": [
    { "id": 3, "editable": false, "name": "Default training mode", "enabled": true,
      "length": 10, "translation": 0, "includeTags": [], "excludeTags": ["Archived"],
      "testAsLevel": null, "sort": "oldestToTrain" }
  ],
  "activeTrainModeId": 3
}
```

- `langCode`: `en` or `ua` (Ukrainian is `ua`, not `uk`). `theme`: `auto`, `dark`, `light`.
- `translations`: the shipped ones have fixed ids (`esv` 1, `ukr-hom` 3, `ukr-kul` 4,
  `ukr-ogi` 5, `ukr-turk` 6, `rus-syn` 7). A translation the user named has `editable: true`,
  `sourceId: null` and a random id. `addressLanguage` is `en`, `ua` or `ru`. Id 2 is the
  Ukrainian name older installs shipped with (`"UCVNTR"`, `editable: false`); it has no text
  source, so in `0.1.1` it carries `sourceId: null`. In `0.1.0` no entry has `sourceId` at all:

```json
"translations": [
  { "id": 1, "editable": false, "name": "ESV®", "addressLanguage": "en", "isDefault": true },
  { "id": 2, "editable": false, "name": "UCVNTR", "addressLanguage": "ua", "isDefault": false }
]
```
- `remindersList[]`: `{ "id", "enabled", "timeInSec" (seconds from midnight),
  "days": { "dayMO" … "daySU": boolean } }`.
- Train mode: `length` is the number `10` until the user changes it; the settings screen then
  stores a **string**, `"5"` … `"19"`, or `"Infinity"` for all passages (a falsy value also
  means all, up to 100). `translation` is a translation id,
  `0` for "any"; `testAsLevel` a passage level or `null` for each passage's own; `sort` one of
  `address`, `resentlyCreated`, `oldestToTrain`, `selectedLevel`, `maxLevel`. The default mode
  (id 3) is not editable; its name is in the interface language of the install.
- `chapterNumbering`, `soundsEnabled`, `compressOldTestsData`, `homeScreenStatsType` are never
  read by the old app.

### Filters, sort, stats range

```json
"filters": { "tags": ["Archived"], "selectedLevels": [], "maxLevels": [], "translations": [] },
"sort": "address",
"statsDateRange": { "from": 0, "to": -1 }
```

`statsDateRange` is never read by the old app.

## Files the user exported

The old app also writes two kinds of file to a folder the user picks. They are not read by the
first-start migration, but a user may bring one to the native app later.

**Backup file** (`BibleByHeartBackup_<state version>_<date>.bbhbackup`; older copies end in
`.json`): the whole state in an envelope, written by `serializeBackup` in
`src/utils/backupFile.ts` as JSON indented by one space.

```json
{
 "app": "bible-by-heart",
 "exportedAt": 1787962771058,
 "stateVersion": "0.1.0",
 "state": { "version": "0.1.0", "passages": [ … ], "testsHistory": [ … ], "settings": { … }, "…": "…" }
}
```

`state` has exactly the shape of the `data` row's `rawData`, in whatever version it was saved.
The old app's restore also accepts a bare state with no envelope (its developer export).

**Passage export** (`BibleByHeartPassages_<date>.txt`, `passagesToLSV` in
`src/utils/handlePassageExport.ts`): passages only, no ids, levels or history. One line per
passage, `|` between cells, a header line first:

```
address|verseText|verseTranslation|tags
Даниїла 8:9|Ьажаєвївєцбцьі ч чдвжсєчжібц в чґієвє|UCVNTR|
```

- `address` is the formatted address (1-based, book named in the translation's address
  language), `verseTranslation` the translation's name, `tags` comma-joined.
- A `|` inside a cell is written as `_`; a line break inside a cell as `%2F`.

## Points for the migration

- Read the `data` row only; never write to `RKStorage` and never delete it, so the old data
  stays as a fallback. If `data` cannot be read or parsed, `backup` is the next candidate.
- The native app's own database must not be named `RKStorage`.
- One sqlite row is read through a `CursorWindow` of 2 MB by default. The old app reads the
  same row the same way, so a state it can open fits; reading the value in pieces with
  `substr` keeps a very long history safe anyway.
- The text is JSON as `JSON.stringify` writes it: UTF-8 text, any Unicode, no `NaN`.
- Records in older shapes (`0.0.4` … `0.1.0`) differ in field names (for example
  `autoIncreeseLevel`, long history keys `dateStarted` / `errorNumber`); the converters in
  `src/utils/stateVersionConvert.ts` and the fixtures `__tests__/fixtures/state006.ts`,
  `state007.ts` show them.
