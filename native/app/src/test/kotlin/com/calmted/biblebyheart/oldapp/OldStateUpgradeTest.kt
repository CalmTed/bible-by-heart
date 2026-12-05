package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.TestErrorKind
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The samples are the old app's own test fixtures for its oldest shapes (`0.0.6` and `0.0.7`),
 * written out as the JSON a device holds, and the results are what the old app's converters give.
 */
class OldStateUpgradeTest {
    private val now = 1_800_000_000_000L

    private fun convert(state: String): OldAppData {
        var next = 0
        return OldStateConverter.convert(Json.decode(state) as JsonObject, now) { "id${++next}" }
    }

    private fun upgrade(state: String): JsonObject = OldStateUpgrade.toCurrent(Json.decode(state) as JsonObject, now)

    private fun refused(state: String): OldStateException = assertThrows(OldStateException::class.java) { convert(state) }

    private fun OldAppData.tagId(name: String): String = tags.single { it.name == name }.id

    /** The passage whose old text starts with [text]; an ESV passage's old text is in [OldAppData.esvTexts]. */
    private fun OldAppData.passageWith(text: String) = passages.single { (esvTexts[it.id] ?: it.text).startsWith(text) }

    // A state from before 0.0.7

    @Test
    fun everyShapeBefore007ReachesTheCurrentOne() {
        listOf("0.0.4", "0.0.5", "0.0.6").forEach { version ->
            val state = upgrade(state006(version))
            assertEquals(JsonString("0.1.1"), state["version"])
            val data = convert(state006(version))
            assertEquals(4, data.passages.size)
            assertEquals(5, data.history.size)
        }
    }

    @Test
    fun aPassageFromBefore007KeepsItsContent() {
        val data = convert(state006())
        val john = data.passageWith("For God")
        assertEquals("For God so loved the world...", data.esvTexts[john.id])
        assertEquals(Address(42, 4, 17), john.address)
        assertEquals("esv", john.translationId)
        assertEquals(PassageLevel.TWO, john.level)
        assertTrue(john.repeatReminderOn)
        assertEquals(listOf(data.tagId("Gospel")), john.tagIds)
        val psalm = data.passageWith("The Lord")
        assertEquals(14, psalm.repeatEveryDays)
        assertTrue(psalm.collapsed)
        assertTrue(psalm.levelUpAvailable)
        assertEquals(listOf(data.tagId("Archived"), data.tagId("Psalms")), psalm.tagIds)
    }

    @Test
    fun aPassageFromBefore007KeepsNamingTheTranslationsA007InstallShippedWith() {
        val data = convert(state006())
        val ucvntr = data.namedTranslations.single()
        assertEquals("UCVNTR", ucvntr.name)
        assertEquals(BookNameLanguage.UKRAINIAN, ucvntr.bookNames)
        assertEquals(ucvntr.id, data.passageWith("The Lord").translationId)
    }

    @Test
    fun levelDatesComeFromTheTestBeforeTheFirstTestAtThatLevel() {
        val data = convert(state006())
        assertEquals(
            mapOf(PassageLevel.ONE to T0, PassageLevel.TWO to T0 + 2 * DAY + 40_000),
            data.passageWith("For God").levelReachedAt,
        )
        // It never trained at level 2, so that level has no date.
        assertEquals(
            mapOf(PassageLevel.ONE to T0 + DAY / 2, PassageLevel.THREE to T0 + 4 * DAY + 40_000),
            data.passageWith("The Lord").levelReachedAt,
        )
        assertEquals(mapOf(PassageLevel.ONE to T0 + DAY), data.passageWith("And we know").levelReachedAt)
    }

    @Test
    fun theHighestLevelWithNoTestShowingItIsDatedNow() {
        val phil = convert(state006()).passageWith("Do not be anxious")
        assertEquals(mapOf(PassageLevel.ONE to T0 + 2 * DAY, PassageLevel.FOUR to now), phil.levelReachedAt)
    }

    @Test
    fun aTestFromBefore007KeepsItsTimesAndMistakes() {
        val data = convert(state006())
        val john = data.passageWith("For God")
        val psalm = data.passageWith("The Lord")
        val l11 = data.history.single { it.level == TestLevel.L11 }
        assertEquals(john.id, l11.passageId)
        assertEquals(listOf(TestTry(T0 + 2 * DAY, T0 + 2 * DAY + 40_000)), l11.tries)
        assertEquals(1, l11.errorCount)
        assertEquals(listOf(TestErrorKind.WRONG_WORD), l11.errorKinds)
        assertEquals(listOf(WrongWord(3, "loveed")), l11.wrongWords)
        val l20 = data.history.single { it.level == TestLevel.L20 }
        assertEquals(listOf(TestErrorKind.WRONG_ADDRESS_FOR_TEXT), l20.errorKinds)
        assertEquals(listOf(Address(18, 24, 2, 24, 7)), l20.wrongAddresses)
        assertEquals(listOf(psalm.id), l20.wrongPassageIds)
        val l30 = data.history.single { it.level == TestLevel.L30 }
        assertEquals(listOf(TestTry(T0 + 5 * DAY, T0 + 5 * DAY + 120_000)), l30.tries)
    }

    @Test
    fun testsOfADeletedPassageAndTheUnfinishedSessionAreNotCarried() {
        val data = convert(state006())
        assertTrue(data.passages.map { it.id }.containsAll(data.history.map { it.passageId }))
        assertFalse(data.history.any { it.tries.first().startedAt == T0 + 6 * DAY || it.tries.first().startedAt == T0 + 7 * DAY })
    }

    @Test
    fun theFlatSettingsBefore007AreKeptAndTheRestAre007Defaults() {
        val data = convert(state006())
        val s = data.settings
        assertEquals(AppLanguage.UKRAINIAN, s.language)
        assertEquals(Theme.Appearance.DARK, s.appearance)
        assertTrue(s.haptics)
        assertFalse(s.autoLevelUp)
        assertEquals(data.tagId("Archived"), s.swipeTagId)
        assertTrue(s.reminders)
        assertTrue(s.smartReminderTime)
        assertEquals(WeeklyMetric.VERSES, s.weeklyMetric)
        // 0.0.9 turned developer mode off for everyone.
        assertFalse(s.developerMode)
    }

    @Test
    fun aStateWithNoLanguageFollowsThePhone() {
        val state = state006().replace(""""langCode": "ua",""", "")
        assertNull(convert(state).settings.language)
    }

    @Test
    fun theBuiltInTrainModeArrivesNamedInThePersonsLanguage() {
        val data = convert(state006())
        val mode = data.trainModes.single()
        assertEquals("Звичайний режим", mode.name)
        assertTrue(mode.builtIn)
        assertTrue(mode.enabled)
        assertEquals(10, mode.sessionLength)
        assertNull(mode.translationId)
        assertEquals(listOf(data.tagId("Archived")), mode.excludeTagIds)
        assertEquals(PassageOrder.OLDEST_TRAINED, mode.order)
        assertEquals(mode.id, data.settings.activeTrainModeId)
        val english = convert(state006().replace(""""langCode": "ua"""", """"langCode": "en""""))
        assertEquals("Default training mode", english.trainModes.single().name)
    }

    @Test
    fun aTestFromBefore007WithNoTimesIsRefusedWithItsPlace() {
        val state = state006().replace(""""dateStarted": ${T0 + DAY},""", "")
        assertTrue(refused(state).message.orEmpty().contains("testsHistory[0]"))
    }

    // A 0.0.7 state

    @Test
    fun a007StateKeepsFinishedTestsWithAllTheirTriesAndNoQuestionData() {
        val data = convert(state007())
        assertEquals(3, data.passages.size)
        assertEquals(3, data.history.size)
        val l50 = data.history.single { it.level == TestLevel.L50 }
        assertEquals(data.passageWith("But seek").id, l50.passageId)
        assertEquals(
            listOf(TestTry(T0 + 15 * DAY, T0 + 15 * DAY + 90_000), TestTry(T0 + 15 * DAY + 120_000, T0 + 15 * DAY + 210_000)),
            l50.tries,
        )
        assertEquals(listOf(WrongWord(2, "sek"), WrongWord(5, "kindom")), l50.wrongWords)
        assertEquals(TestQuestion(), l50.question)
        val l21 = data.history.single { it.level == TestLevel.L21 }
        assertEquals(listOf(TestErrorKind.WRONG_FIRST_WORD), l21.errorKinds)
        assertEquals(listOf(data.passageWith("But seek").id), l21.wrongPassageIds)
    }

    @Test
    fun a007StateKeepsTheSettingsThePersonChose() {
        val data = convert(state007())
        val s = data.settings
        assertEquals(AppLanguage.UKRAINIAN, s.language)
        assertEquals(Theme.Appearance.DARK, s.appearance)
        assertFalse(s.haptics)
        assertEquals(data.tagId("Boxed"), s.swipeTagId)
        assertFalse(s.smartReminderTime)
        assertEquals(WeeklyMetric.MINUTES, s.weeklyMetric)
    }

    @Test
    fun theAutoLevelUpChoiceUnderItsOldSpellingIsKept() {
        assertTrue(convert(state007()).settings.autoLevelUp)
        assertFalse(convert(state007().replace(""""autoIncreeseLevel": true""", """"autoIncreeseLevel": false""")).settings.autoLevelUp)
    }

    @Test
    fun a007StateKeepsItsTranslations() {
        val data = convert(state007())
        assertEquals(listOf("UCVNTR" to BookNameLanguage.UKRAINIAN, "Огієнко" to BookNameLanguage.UKRAINIAN), data.namedTranslations.map { it.name to it.bookNames })
        assertEquals("esv", data.passageWith("Fear not").translationId)
        assertEquals(data.namedTranslations[0].id, data.passageWith("Count it all joy").translationId)
    }

    @Test
    fun a007StateDatesItsLevels() {
        val data = convert(state007())
        assertEquals(
            mapOf(PassageLevel.ONE to T0 + 10 * DAY, PassageLevel.TWO to T0 + 13 * DAY + 45_000),
            data.passageWith("Fear not").levelReachedAt,
        )
        // Its one test is at level 5, so level 5 is dated by that test itself.
        assertEquals(
            mapOf(PassageLevel.ONE to T0 + 11 * DAY, PassageLevel.FIVE to T0 + 15 * DAY + 90_000),
            data.passageWith("But seek").levelReachedAt,
        )
    }

    @Test
    fun a007TestWithNoTriesListGetsItsStartAndFinishAsOneTry() {
        val state = state007().replace(
            """"triesDuration": [[${T0 + 13 * DAY}, ${T0 + 13 * DAY + 45_000}]],""",
            """"dateStarted": ${T0 + 13 * DAY}, "dateFinished": ${T0 + 13 * DAY + 45_000},""",
        )
        val l10 = convert(state).history.single { it.level == TestLevel.L10 }
        assertEquals(listOf(TestTry(T0 + 13 * DAY, T0 + 13 * DAY + 45_000)), l10.tries)
    }

    @Test
    fun anUnfinishedTestWithNoTriesIsDroppedWithoutStoppingTheRest() {
        val state = state007().replace("\"0.0.7\"", "\"0.0.8\"").replace(
            """"triesDuration": [[${T0 + 17 * DAY}, ${T0 + 17 * DAY + 20_000}]]""",
            """"triesDuration": []""",
        )
        assertEquals(3, convert(state).history.size)
    }

    // A 0.1.0 state

    @Test
    fun only010TranslationOneBuiltInIsTheEsv() {
        fun translations(state: String): String =
            Json.encode((upgrade(state.replace("\"0.0.7\"", "\"0.1.0\""))["settings"] as JsonObject)["translations"] as JsonArray)
        val builtIn = translations(state007())
        assertTrue(builtIn.contains(""""id":1,"editable":false,"isDefault":false,"name":"ESV®","addressLanguage":"en","sourceId":"esv""""))
        assertEquals(2, Regex(""""sourceId":null""").findAll(builtIn).count())
        val named = translations(state007().replace(""""id": 1, "editable": false""", """"id": 1, "editable": true"""))
        assertEquals(3, Regex(""""sourceId":null""").findAll(named).count())
    }

    private fun state006(version: String = "0.0.6"): String = """
{
  "version": "$version",
  "apiVersion": "0.0.1",
  "lastChange": ${T0 + 6 * DAY},
  "dateSyncTry": ${T0 + 5 * DAY},
  "dateSyncSuccess": ${T0 + 5 * DAY},
  "passages": [
    { "id": 1001, "ownerId": null,
      "address": { "bookIndex": 42, "startChapterNum": 3, "startVerseNum": 16, "endChapterNum": 3, "endVerseNum": 16 },
      "versesNumber": 1, "verseText": "For God so loved the world...", "verseTranslation": 1,
      "dateCreated": $T0, "dateEdited": $T0, "dateTested": ${T0 + 3 * DAY}, "minIntervalDaysNum": null,
      "selectedLevel": 2, "maxLevel": 2, "isNewLevelAwalible": false, "tags": ["Gospel"], "isReminderOn": true, "isCollapsed": false },
    { "id": 1002, "ownerId": null,
      "address": { "bookIndex": 18, "startChapterNum": 23, "startVerseNum": 1, "endChapterNum": 23, "endVerseNum": 6 },
      "versesNumber": 6, "verseText": "The Lord is my shepherd; I shall not want...", "verseTranslation": 2,
      "dateCreated": ${T0 + DAY / 2}, "dateEdited": ${T0 + DAY / 2 + DAY}, "dateTested": ${T0 + 5 * DAY}, "minIntervalDaysNum": 14,
      "selectedLevel": 3, "maxLevel": 3, "isNewLevelAwalible": true, "tags": ["Archived", "Psalms"], "isReminderOn": false, "isCollapsed": true },
    { "id": 1003, "ownerId": 42,
      "address": { "bookIndex": 44, "startChapterNum": 8, "startVerseNum": 28, "endChapterNum": null, "endVerseNum": null },
      "versesNumber": 1, "verseText": "And we know that for those who love God all things work together for good...", "verseTranslation": 1,
      "dateCreated": ${T0 + DAY}, "dateEdited": ${T0 + DAY}, "dateTested": 0, "minIntervalDaysNum": null,
      "selectedLevel": 1, "maxLevel": 1, "isNewLevelAwalible": false, "tags": [], "isReminderOn": false, "isCollapsed": false },
    { "id": 1004, "ownerId": null,
      "address": { "bookIndex": 49, "startChapterNum": 4, "startVerseNum": 6, "endChapterNum": 4, "endVerseNum": 7 },
      "versesNumber": 2, "verseText": "Do not be anxious about anything...", "verseTranslation": 1,
      "dateCreated": ${T0 + 2 * DAY}, "dateEdited": ${T0 + 2 * DAY}, "dateTested": 0, "minIntervalDaysNum": null,
      "selectedLevel": 4, "maxLevel": 4, "isNewLevelAwalible": false, "tags": ["Gospel"], "isReminderOn": false, "isCollapsed": false }
  ],
  "testsActive": [
    ${test006(2007, 1003, 10, T0 + 7 * DAY)}
  ],
  "testsHistory": [
    ${test006(2001, 1001, 10, T0 + DAY)},
    ${test006(2002, 1001, 11, T0 + 2 * DAY, extra = """"errorNumber": 1, "errorType": "wrongWord", "wrongWords": [[3, "loveed"]],""")},
    ${test006(
        2003, 1001, 20, T0 + 3 * DAY,
        extra = """"errorNumber": 2, "errorType": "wrongAddressToVerse",
          "wrongAddress": [{ "bookIndex": 18, "startChapterNum": 23, "startVerseNum": 1, "endChapterNum": 23, "endVerseNum": 6 }],
          "wrongPassagesId": [1002],""",
    )},
    ${test006(2004, 1002, 10, T0 + 4 * DAY)},
    ${test006(2005, 1002, 30, T0 + 5 * DAY, seconds = 120)},
    ${test006(2006, 1999, 10, T0 + 6 * DAY)}
  ],
  "langCode": "ua",
  "theme": "dark",
  "chapterNumbering": "eastern",
  "devMode": true,
  "reminderTimes": [28800, 72000],
  "userId": 42,
  "filters": { "tags": ["Archived", "Gospel"], "selectedLevels": [1, 2], "maxLevels": [3] },
  "sort": "resentlyCreated"
}
"""

    /** A 0.0.6 test; fields in [extra] come first and win, as the old fixture's spread does. */
    private fun test006(id: Int, passageId: Int, level: Int, startedAt: Long, seconds: Int = 40, extra: String = ""): String {
        val fields = linkedMapOf(
            "id" to "$id",
            "sessionId" to "${(startedAt - T0) / DAY + 1}",
            "passageId" to "$passageId",
            "userId" to "null",
            "dateStarted" to "$startedAt",
            "dateFinished" to "${startedAt + seconds * 1000}",
            "level" to "$level",
            "testData" to "{}",
            "errorNumber" to "0",
            "errorType" to "null",
            "wrongAddress" to "[]",
            "wrongPassagesId" to "[]",
            "wrongWords" to "[]",
        )
        val overridden = Regex(""""(\w+)":""").findAll(extra).map { it.groupValues[1] }.toSet()
        return "{ $extra " + fields.filterKeys { it !in overridden }.entries.joinToString(", ") { (k, v) -> "\"$k\": $v" } + " }"
    }

    private fun state007(): String = """
{
  "version": "0.0.7",
  "apiVersion": "0.0.1",
  "lastChange": ${T0 + 17 * DAY},
  "dateSyncTry": ${T0 + 16 * DAY},
  "dateSyncSuccess": ${T0 + 16 * DAY},
  "passages": [
    { "id": 3101, "ownerId": 7,
      "address": { "bookIndex": 22, "startChapterNum": 41, "startVerseNum": 10, "endChapterNum": 41, "endVerseNum": 10 },
      "versesNumber": 1, "verseText": "Fear not, for I am with you...", "verseTranslation": 1,
      "dateCreated": ${T0 + 10 * DAY}, "dateEdited": ${T0 + 10 * DAY}, "dateTested": ${T0 + 14 * DAY}, "minIntervalDaysNum": 7,
      "selectedLevel": 2, "maxLevel": 2, "isNewLevelAwalible": false, "tags": ["Comfort"], "isReminderOn": true, "isCollapsed": false },
    { "id": 3102, "ownerId": null,
      "address": { "bookIndex": 39, "startChapterNum": 6, "startVerseNum": 33, "endChapterNum": 6, "endVerseNum": 34 },
      "versesNumber": 2, "verseText": "But seek first the kingdom of God...", "verseTranslation": 1,
      "dateCreated": ${T0 + 11 * DAY}, "dateEdited": ${T0 + 12 * DAY}, "dateTested": ${T0 + 15 * DAY}, "minIntervalDaysNum": null,
      "selectedLevel": 5, "maxLevel": 5, "isNewLevelAwalible": false, "tags": ["Gospel", "Boxed"], "isReminderOn": false, "isCollapsed": false },
    { "id": 3103, "ownerId": null,
      "address": { "bookIndex": 58, "startChapterNum": 1, "startVerseNum": 2, "endChapterNum": 1, "endVerseNum": 4 },
      "versesNumber": 3, "verseText": "Count it all joy, my brothers...", "verseTranslation": 2,
      "dateCreated": ${T0 + 12 * DAY}, "dateEdited": ${T0 + 12 * DAY}, "dateTested": 0, "minIntervalDaysNum": null,
      "selectedLevel": 1, "maxLevel": 1, "isNewLevelAwalible": false, "tags": ["Archived"], "isReminderOn": false, "isCollapsed": true }
  ],
  "testsActive": [
    { "id": 4006, "sessionId": 19, "passageId": 3103, "userId": 7, "triesDuration": [[${T0 + 18 * DAY}, ${T0 + 18 * DAY + 15_000}]],
      "isFinished": false, "level": 10, "testData": {}, "errorNumber": 0, "errorType": null, "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [] }
  ],
  "testsHistory": [
    { "id": 4001, "sessionId": 14, "passageId": 3101, "userId": 7, "triesDuration": [[${T0 + 13 * DAY}, ${T0 + 13 * DAY + 45_000}]],
      "isFinished": true, "level": 10,
      "testData": { "addressOptions": [{ "bookIndex": 22, "startChapterNum": 41, "startVerseNum": 10, "endChapterNum": 41, "endVerseNum": 10 }], "showAddressOrFirstWords": true },
      "errorNumber": 0, "errorType": null, "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [] },
    { "id": 4002, "sessionId": 15, "passageId": 3101, "userId": 7, "triesDuration": [[${T0 + 14 * DAY}, ${T0 + 14 * DAY + 60_000}]],
      "isFinished": true, "level": 21, "testData": {},
      "errorNumber": 1, "errorType": "wrongFirstWord", "wrongAddress": [], "wrongPassagesId": [3102], "wrongWords": [] },
    { "id": 4003, "sessionId": 16, "passageId": 3102, "userId": 7,
      "triesDuration": [[${T0 + 15 * DAY}, ${T0 + 15 * DAY + 90_000}], [${T0 + 15 * DAY + 120_000}, ${T0 + 15 * DAY + 210_000}]],
      "isFinished": true, "level": 50, "testData": { "missingWords": [2, 5], "sentenceRange": [0, 1] },
      "errorNumber": 3, "errorType": "wrongWord", "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [[2, "sek"], [5, "kindom"]] },
    { "id": 4004, "sessionId": 17, "passageId": 3999, "userId": 7, "triesDuration": [[${T0 + 16 * DAY}, ${T0 + 16 * DAY + 80_000}]],
      "isFinished": true, "level": 30, "testData": {},
      "errorNumber": 0, "errorType": null, "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [] },
    { "id": 4005, "sessionId": 18, "passageId": 3103, "userId": 7, "triesDuration": [[${T0 + 17 * DAY}, ${T0 + 17 * DAY + 20_000}]],
      "isFinished": false, "level": 10, "testData": {},
      "errorNumber": null, "errorType": null, "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [] }
  ],
  "userId": 7,
  "filters": { "tags": ["Archived"], "selectedLevels": [5], "maxLevels": [], "translations": [1, 3] },
  "sort": "oldestToTrain",
  "settings": {
    "langCode": "ua", "theme": "dark", "devMode": true, "chapterNumbering": "eastern",
    "hapticsEnabled": false, "soundsEnabled": false, "compressOldTestsData": false, "autoIncreeseLevel": true,
    "leftSwipeTag": "Boxed", "remindersEnabled": true, "remindersSmartTime": false,
    "remindersList": [{ "id": 5001, "enabled": true, "timeInSec": 25200,
      "days": { "dayMO": true, "dayTU": false, "dayWE": true, "dayTH": false, "dayFR": true, "daySA": false, "daySU": false } }],
    "translations": [
      { "id": 1, "editable": false, "isDefault": false, "name": "ESV®", "addressLanguage": "en" },
      { "id": 2, "editable": false, "isDefault": true, "name": "UCVNTR", "addressLanguage": "ua" },
      { "id": 3, "editable": true, "isDefault": false, "name": "Огієнко", "addressLanguage": "ua" }
    ],
    "homeScreenStatsType": "dayStreak", "homeScreenWeeklyMetric": "minutes", "trainModesList": []
  }
}
"""

    private companion object {
        /** 2024-01-01 09:00 UTC, the old fixtures' anchor. */
        const val T0 = 1_704_099_600_000L
        const val DAY = 86_400_000L
    }
}
