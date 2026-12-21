package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.TestErrorKind
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The samples are the ones the old app's own reducer produced, as the old-data notes list them. */
class OldStateConverterTest {
    private val now = 1_800_000_000_000L

    private fun convert(state: String = sampleState()): OldAppData {
        var next = 0
        return OldStateConverter.convert(Json.decode(state) as JsonObject, now) { "id${++next}" }
    }

    private fun refused(state: String): OldStateException =
        assertThrows(OldStateException::class.java) { convert(state) }

    @Test
    fun aPassageKeepsEverythingTheOldAppHeld() {
        val data = convert()
        val john = data.passages[0]
        assertEquals(Address(42, 3, 16, 3, 17), john.address)
        assertEquals("esv", john.translationId)
        assertEquals("", john.text)
        assertEquals(
            mapOf(john.id to "For God so loved the world, that he gave his only Son. Whoever believes in him should not perish but have eternal life."),
            data.esvTexts,
        )
        assertEquals(1_796_029_200_000, john.createdAt)
        assertEquals(1_796_029_300_000, john.updatedAt)
        assertEquals(PassageLevel.TWO, john.level)
        assertEquals(PassageLevel.THREE, john.maxLevel)
        assertTrue(john.levelUpAvailable)
        assertEquals(
            mapOf(PassageLevel.ONE to 1_796_029_200_000, PassageLevel.TWO to 1_796_100_000_000, PassageLevel.THREE to 1_796_200_000_000),
            john.levelReachedAt,
        )
        assertEquals(3, john.repeatEveryDays)
        assertTrue(john.repeatReminderOn)
        assertTrue(john.collapsed)
        assertEquals(listOf(tagId(data, "Favourites")), john.tagIds)
    }

    @Test
    fun aOneVersePassageWithNoTranslationNamedHasNoEndAndNoTranslation() {
        val psalm = convert().passages[1]
        assertEquals(Address(18, 23, 1), psalm.address)
        assertNull(psalm.translationId)
        assertEquals(emptyList<String>(), psalm.tagIds)
        assertEquals(PassageLevel.ONE, psalm.level)
        assertEquals(emptyMap<PassageLevel, Long>(), psalm.levelReachedAt)
        assertNull(psalm.repeatEveryDays)
    }

    @Test
    fun aPassageInAnotherTranslationKeepsItsOwnText() {
        assertEquals("Господь мій пастир, тож не матиму нестатку.", convert().passages[1].text)
    }

    @Test
    fun aOneVerseRangeStoredAsStartEqualsEndBecomesOneVerse() {
        val state = sampleState().replace(
            """"endChapterNum": null, "endVerseNum": null""",
            """"endChapterNum": 22, "endVerseNum": 0""",
        )
        assertEquals(Address(18, 23, 1), convert(state).passages[1].address)
    }

    @Test
    fun anAddressWithHalfAnEndIsRefused() {
        val state = sampleState().replace(""""endChapterNum": null, "endVerseNum": null""", """"endChapterNum": 22, "endVerseNum": null""")
        assertTrue(refused(state).message.orEmpty().startsWith("passages[1].address"))
    }

    @Test
    fun aRangeEndingBeforeItStartsIsRefused() {
        val state = sampleState().replace(""""endChapterNum": 2, "endVerseNum": 16""", """"endChapterNum": 1, "endVerseNum": 16""")
        assertTrue(refused(state).message.orEmpty().startsWith("passages[0].address"))
    }

    @Test
    fun everyPassageGetsItsOwnNewId() {
        val ids = convert().passages.map { it.id }
        assertEquals(ids.distinct(), ids)
        ids.forEach { assertTrue(it.startsWith("id")) }
    }

    @Test
    fun aPassageIdTwiceIsRefused() {
        refused(sampleState().replace("629046234", "898389436"))
    }

    @Test
    fun eachTagNameBecomesOneTagWhereverItAppears() {
        val data = convert()
        assertEquals(listOf("Favourites", "Archived"), data.tags.map { it.name })
        data.tags.forEach { assertEquals(now, it.updatedAt) }
        val archived = tagId(data, "Archived")
        assertEquals(archived, data.settings.swipeTagId)
        assertEquals(listOf(archived), data.trainModes[0].excludeTagIds)
    }

    @Test
    fun theTrainModesKeepTheirSettings() {
        val (default, own) = convert().trainModes
        assertEquals("Default training mode", default.name)
        assertTrue(default.builtIn)
        assertEquals(10, default.sessionLength)
        assertNull(default.translationId)
        assertEquals(PassageOrder.OLDEST_TRAINED, default.order)
        assertNull(default.testAsLevel)

        assertEquals("Ukrainian", own.name)
        assertEquals(false, own.builtIn)
        assertEquals(false, own.enabled)
        assertEquals(7, own.sessionLength)
        assertEquals("ukr-turk", own.translationId)
        assertEquals(PassageLevel.FOUR, own.testAsLevel)
        assertEquals(PassageOrder.RECENTLY_CREATED, own.order)
        assertEquals(now, own.updatedAt)
    }

    @Test
    fun aTrainModeIdTwiceIsRefused() {
        assertTrue(refused(sampleState().replace(""""id": 41,""", """"id": 3,""")).message.orEmpty().contains("id 3 appears twice"))
    }

    @Test
    fun aLengthOfInfinityOrNothingMeansEveryPassage() {
        fun lengthOf(json: String): Int? = convert(sampleState().replace(""""length": "7"""", """"length": $json""")).trainModes[1].sessionLength
        assertNull(lengthOf("\"Infinity\""))
        assertNull(lengthOf("null"))
        assertNull(lengthOf("0"))
        assertNull(lengthOf("\"\""))
        assertEquals(19, lengthOf("\"19\""))
        assertEquals(12, lengthOf("12"))
        refused(sampleState().replace(""""length": "7"""", """"length": "many""""))
    }

    @Test
    fun everyOldOrderHasItsCounterpart() {
        val orders = mapOf(
            "address" to PassageOrder.ADDRESS,
            "resentlyCreated" to PassageOrder.RECENTLY_CREATED,
            "oldestToTrain" to PassageOrder.OLDEST_TRAINED,
            "selectedLevel" to PassageOrder.LEVEL,
            "maxLevel" to PassageOrder.MAX_LEVEL,
        )
        orders.forEach { (old, order) ->
            assertEquals(order, convert(sampleState().replace("\"resentlyCreated\"", "\"$old\"")).trainModes[1].order)
        }
        refused(sampleState().replace("\"resentlyCreated\"", "\"byColour\""))
    }

    @Test
    fun theSettingsCarryOver() {
        val data = convert()
        assertEquals(
            Settings(
                language = AppLanguage.UKRAINIAN,
                appearance = Theme.Appearance.DARK,
                haptics = false,
                autoLevelUp = false,
                levelTarget = LevelTarget.WORDS,
                swipeTagId = tagId(data, "Archived"),
                reminders = true,
                smartReminderTime = false,
                weeklyMetric = WeeklyMetric.MINUTES,
                activeTrainModeId = data.trainModes[1].id,
                developerMode = true,
            ),
            data.settings,
        )
    }

    @Test
    fun levelsEarnedInTheOldAppKeepRisingAsFarAsTheyHad() {
        val state = sampleState()
        fun targetAt(highest: Int) = convert(state.replace(Regex("\"maxLevel\": ?\\d"), "\"maxLevel\": $highest")).settings.levelTarget
        assertNull(targetAt(2))
        assertEquals(LevelTarget.WORDS, targetAt(3))
        assertEquals(LevelTarget.WHOLE, targetAt(5))
    }

    @Test
    fun englishAndTheSystemThemeCarryOver() {
        val settings = convert(sampleState().replace("\"ua\",", "\"en\",").replace("\"dark\"", "\"auto\"")).settings
        assertEquals(AppLanguage.ENGLISH, settings.language)
        assertEquals(Theme.Appearance.SYSTEM, settings.appearance)
    }

    @Test
    fun aPassageOfATranslationWithNoTextSourceBecomesOwnTextAndKeepsItsText() {
        val data = convert()
        assertNull(data.passages[2].translationId)
        assertTrue(data.passages[2].text.isNotEmpty())
    }

    @Test
    fun aTranslationWithNoTextSourceInAnyLanguageStillConverts() {
        val data = convert(sampleState().replace(""""sourceId": null, "addressLanguage": "ua"""", """"sourceId": null, "addressLanguage": "de""""))
        assertNull(data.passages[2].translationId)
    }

    @Test
    fun aTranslationNoLongerListedBecomesNone() {
        assertNull(convert(sampleState().replace(""""verseTranslation": 1,""", """"verseTranslation": 99,""")).passages[0].translationId)
    }

    @Test
    fun aTestKeepsItsTriesErrorsAndQuestion() {
        val data = convert()
        val test = data.history[0]
        assertEquals(data.passages[0].id, test.passageId)
        assertEquals(TestLevel.L10, test.level)
        assertEquals(listOf(TestTry(1_796_029_200_000, 1_796_029_204_000), TestTry(1_796_029_208_000, 1_796_029_212_000)), test.tries)
        assertEquals(1_796_029_212_000, test.createdAt)
        assertEquals(1, test.errorCount)
        assertEquals(listOf(TestErrorKind.WRONG_WORD), test.errorKinds)
        assertEquals(listOf(WrongWord(1, "lovd")), test.wrongWords)
        assertEquals(TestQuestion(), test.question)
    }

    @Test
    fun testsOfOneSessionShareTheirNewSessionId() {
        val (first, second, third) = convert().history
        assertEquals(first.sessionId, second.sessionId)
        assertNotEquals(first.sessionId, third.sessionId)
        assertEquals(listOf(first.id, second.id, third.id).distinct().size, 3)
    }

    @Test
    fun oneOldHistoryMovedTwiceHasTheSameTestIdsSoTwoPhonesNeverCountItTwice() {
        val once = OldStateConverter.convert(Json.decode(sampleState()) as JsonObject, now) { "a${java.util.UUID.randomUUID()}" }
        val twice = OldStateConverter.convert(Json.decode(sampleState()) as JsonObject, now + 1000) { "b${java.util.UUID.randomUUID()}" }
        assertNotEquals(once.passages.map { it.id }, twice.passages.map { it.id })
        assertEquals(once.history.map { it.id }, twice.history.map { it.id })
        once.history.forEach { assertTrue(it.id, it.id.startsWith("old-${it.createdAt}-${it.level.code}")) }
    }

    @Test
    fun aQuestionPointsToTheNewIds() {
        val data = convert()
        val test = data.history[1]
        assertEquals(0, test.errorCount)
        assertEquals(
            TestQuestion(
                addressOptions = listOf(Address(42, 3, 16, 3, 17), Address(18, 23, 1)),
                passageOptionIds = listOf(data.passages[0].id, data.passages[1].id),
                missingWords = listOf(2, 5),
                showsAddress = true,
                sentences = 1..2,
            ),
            test.question,
        )
        assertEquals(listOf(Address(0, 1, 1)), test.wrongAddresses)
        assertEquals(listOf(data.passages[1].id), test.wrongPassageIds)
        assertEquals(listOf(TestErrorKind.WRONG_ADDRESS_FOR_TEXT, TestErrorKind.LEVEL_DOWN), test.errorKinds)
    }

    @Test
    fun theTestsOfADeletedPassageShareOneIdOfTheirOwn() {
        val data = convert()
        val (_, _, third) = data.history
        assertTrue(third.passageId !in data.passages.map { it.id })
        assertEquals(third.passageId, third.wrongPassageIds.single())
    }

    @Test
    fun anEmptySentenceRangeMeansTheWholePassage() {
        assertNull(convert(sampleState().replace("[1, 3]", "[]")).history[1].question.sentences)
    }

    @Test
    fun everyOldErrorTypeHasItsCounterpart() {
        val kinds = mapOf(
            "wrongAddressToVerse" to TestErrorKind.WRONG_ADDRESS_FOR_TEXT,
            "wrongVerseToAddress" to TestErrorKind.WRONG_TEXT_FOR_ADDRESS,
            "wrongWord" to TestErrorKind.WRONG_WORD,
            "wrongFirstWord" to TestErrorKind.WRONG_FIRST_WORD,
            "moreThenOneCharacter" to TestErrorKind.MORE_THAN_ONE_CHARACTER,
            "downgrading" to TestErrorKind.LEVEL_DOWN,
            "other" to TestErrorKind.OTHER,
        )
        kinds.forEach { (old, kind) ->
            assertEquals(listOf(kind), convert(sampleState().replace("[\"wrongWord\"]", "[\"$old\"]")).history[0].errorKinds)
        }
        assertTrue(refused(sampleState().replace("[\"wrongWord\"]", "[\"typo\"]")).message.orEmpty().startsWith("testsHistory[0].et[0]"))
    }

    @Test
    fun aTestWithNoTriesIsRefused() {
        refused(sampleState().replace("[[1796029200000, 1796029204000], [1796029208000, 1796029212000]]", "[]"))
    }

    @Test
    fun anUnknownTestLevelIsRefused() {
        refused(sampleState().replace(""""l": 10,""", """"l": 60,"""))
    }

    @Test
    fun aStateVersionTheOldAppNeverWroteIsRefused() {
        assertTrue(refused(sampleState().replace("\"0.1.1\"", "\"0.0.3\"")).message.orEmpty().contains("0.0.3"))
    }

    @Test
    fun anEmptyStateGivesOnlyTheTrainModesTagsAndSettings() {
        val data = convert(
            sampleState()
                .replace(Regex("\"passages\": \\[.*?\\n  ],", RegexOption.DOT_MATCHES_ALL), "\"passages\": [],")
                .replace(Regex("\"testsHistory\": \\[.*?\\n  ],", RegexOption.DOT_MATCHES_ALL), "\"testsHistory\": [],"),
        )
        assertEquals(emptyList<Any>(), data.passages)
        assertEquals(emptyList<Any>(), data.history)
        assertEquals(2, data.trainModes.size)
        assertEquals(listOf("Archived"), data.tags.map { it.name })
        assertEquals(TrainMode.DEFAULT_SESSION_LENGTH, data.trainModes[0].sessionLength)
    }

    private fun tagId(data: OldAppData, name: String): String = data.tags.single { it.name == name }.id

    private fun sampleState(): String = """
{
  "version": "0.1.1",
  "passages": [
    {
      "id": 898389436,
      "ownerId": null,
      "address": { "bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15, "endChapterNum": 2, "endVerseNum": 16 },
      "versesNumber": 2,
      "verseText": "For God so loved the world, that he gave his only Son. Whoever believes in him should not perish but have eternal life.",
      "verseTranslation": 1,
      "dateCreated": 1796029200000,
      "dateEdited": 1796029300000,
      "dateTested": 1796029212000,
      "minIntervalDaysNum": 3,
      "selectedLevel": 2,
      "maxLevel": 3,
      "upgradeDates": { "1": 1796029200000, "2": 1796100000000, "3": 1796200000000, "4": 0, "5": 0 },
      "isNewLevelAwalible": true,
      "tags": ["Favourites", "Favourites"],
      "isReminderOn": true,
      "isCollapsed": true
    },
    {
      "id": 629046234,
      "ownerId": null,
      "address": { "bookIndex": 18, "startChapterNum": 22, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null },
      "versesNumber": 1,
      "verseText": "Господь мій пастир, тож не матиму нестатку.",
      "verseTranslation": null,
      "dateCreated": 1796029200000,
      "dateEdited": 1796029200000,
      "dateTested": 0,
      "minIntervalDaysNum": null,
      "selectedLevel": 1,
      "maxLevel": 1,
      "upgradeDates": { "1": 0, "2": 0, "3": 0, "4": 0, "5": 0 },
      "isNewLevelAwalible": false,
      "tags": [],
      "isReminderOn": false,
      "isCollapsed": false
    },
    {
      "id": 5551,
      "ownerId": null,
      "address": { "bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null },
      "versesNumber": 1,
      "verseText": "На початку",
      "verseTranslation": 912345678,
      "dateCreated": 1796029200000,
      "dateEdited": 1796029200000,
      "dateTested": 0,
      "minIntervalDaysNum": null,
      "selectedLevel": 1,
      "maxLevel": 1,
      "upgradeDates": { "1": 0, "2": 0, "3": 0, "4": 0, "5": 0 },
      "isNewLevelAwalible": false,
      "tags": [],
      "isReminderOn": false,
      "isCollapsed": false
    }
  ],
  "testsHistory": [
    {
      "i": 249182176, "si": 9285709, "pi": 898389436, "ui": null,
      "td": [[1796029200000, 1796029204000], [1796029208000, 1796029212000]],
      "f": true, "l": 10, "d": {}, "en": 1, "et": ["wrongWord"], "wa": [], "wp": [], "ww": [[1, "lovd"]],
      "errorNumber": null, "errorType": null
    },
    {
      "i": 249182177, "si": 9285709, "pi": 629046234, "ui": null,
      "td": [[1796029213000, 1796029220000]],
      "f": true, "l": 21,
      "d": {
        "addressOptions": [
          { "bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15, "endChapterNum": 2, "endVerseNum": 16 },
          { "bookIndex": 18, "startChapterNum": 22, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null }
        ],
        "passagesOptions": [ { "id": 898389436 }, { "id": 629046234 } ],
        "missingWords": [2, 5],
        "showAddressOrFirstWords": true,
        "sentenceRange": [1, 3]
      },
      "en": null, "et": ["wrongAddressToVerse", "downgrading"],
      "wa": [ { "bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null } ],
      "wp": [629046234], "ww": [],
      "errorNumber": null, "errorType": null
    },
    {
      "i": 249182178, "si": 777, "pi": 123, "ui": null,
      "td": [[1796000000000, 1796000005000]],
      "f": true, "l": 50, "d": {}, "en": 0, "et": [], "wa": [], "wp": [123], "ww": [],
      "errorNumber": null, "errorType": null
    }
  ],
  "testsActive": [],
  "settings": {
    "langCode": "ua",
    "theme": "dark",
    "devModeEnabled": true,
    "devModeActivationTime": null,
    "chapterNumbering": "vestern",
    "hapticsEnabled": false,
    "soundsEnabled": true,
    "compressOldTestsData": true,
    "autoIncreaseLevel": false,
    "leftSwipeTag": "Archived",
    "remindersEnabled": true,
    "remindersSmartTime": false,
    "remindersList": [],
    "translations": [
      { "id": 6, "editable": false, "name": "Переклад Турконяка", "sourceId": "ukr-turk", "addressLanguage": "ua", "isDefault": false },
      { "id": 1, "editable": false, "name": "ESV®", "sourceId": "esv", "addressLanguage": "en", "isDefault": true },
      { "id": 912345678, "editable": true, "name": "Моя", "sourceId": null, "addressLanguage": "ua", "isDefault": false }
    ],
    "homeScreenStatsType": "auto",
    "homeScreenWeeklyMetric": "minutes",
    "trainModesList": [
      { "id": 3, "editable": false, "name": "Default training mode", "enabled": true,
        "length": 10, "translation": 0, "includeTags": [], "excludeTags": ["Archived"],
        "testAsLevel": null, "sort": "oldestToTrain" },
      { "id": 41, "editable": true, "name": "Ukrainian", "enabled": false,
        "length": "7", "translation": 6, "includeTags": [], "excludeTags": [],
        "testAsLevel": 4, "sort": "resentlyCreated" }
    ],
    "activeTrainModeId": 41
  },
  "filters": { "tags": ["Archived"], "selectedLevels": [], "maxLevels": [], "translations": [] },
  "sort": "address",
  "statsDateRange": { "from": 0, "to": -1 },
  "lastBackup": 0,
  "lastChange": 1796029300000
}
"""
}
