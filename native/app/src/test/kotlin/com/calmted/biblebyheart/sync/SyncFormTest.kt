package com.calmted.biblebyheart.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TestErrorKind
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncFormTest {
    private val john = SyncCases.johnPassage.copy(repeatEveryDays = 30, repeatReminderOn = true, levelUpAvailable = true)

    @Test
    fun aPassageComesBackAsItWentWithoutWhatStaysOnThePhone() {
        val sent = SyncForm.passage(john.copy(collapsed = true), null)
        assertNull(sent.json["collapsed"])
        assertEquals(john, SyncForm.passage(sent, null))
        assertEquals(john.copy(collapsed = true), SyncForm.passage(sent, john.copy(collapsed = true)))
    }

    @Test
    fun anAddressGoesInTheNamesOfTheContractWithNullEndsForOneVerse() {
        val range = john.copy(address = Address(42, 3, 16, 3, 17))
        val words = SyncForm.passage(range, null).json["words"] as JsonObject
        assertEquals("""{"bookIndex":42,"startChapterNum":3,"startVerseNum":16,"endChapterNum":3,"endVerseNum":17}""", Json.encode(words.members.getValue("address")))
        assertEquals(range, SyncForm.passage(SyncForm.passage(range, null), null))
        val one = SyncForm.passage(john.copy(address = Address(18, 23, 1)), null).json["words"] as JsonObject
        assertEquals("""{"bookIndex":18,"startChapterNum":23,"startVerseNum":1,"endChapterNum":null,"endVerseNum":null}""", Json.encode(one.members.getValue("address")))
    }

    @Test
    fun aDeletedPassageKeepsItsAddressAndLosesItsText() {
        val sent = SyncForm.passage(john.copy(deleted = true), null)
        val words = sent.json["words"] as JsonObject
        assertNull(words["text"])
        assertEquals(john.address, SyncForm.passage(sent, null).address)
    }

    @Test
    fun anEsvTextNeverLeavesThePhoneAndATypedOneStaysWhileItsAddressStays() {
        val typed = john.copy(translationId = TranslationText.ESV, ownText = true)
        val sent = SyncForm.passage(typed, null)
        assertNull((sent.json["words"] as JsonObject)["text"])
        assertEquals(typed, SyncForm.passage(sent, typed))
        val moved = SyncForm.passage(typed.copy(address = Address(43, 3, 17)), null)
        assertEquals("", SyncForm.passage(moved, typed).text)
    }

    @Test
    fun aMemberANewerAppAddedIsPassedOn() {
        val copy = SyncForm.tag(Tag("t", 1, name = "Church"), null).with("color", JsonString("red"))
        val sent = SyncForm.tag(Tag("t", 2, name = "Home"), copy)
        assertEquals(JsonString("red"), sent.json["color"])
        assertEquals(JsonString("Home"), sent.json["name"])
    }

    @Test
    fun aJoinedRecordSaysWhereItWent() {
        val sent = SyncForm.passage(john.copy(deleted = true, joinedInto = "p-other"), null)
        assertEquals("p-other", sent.into)
        assertEquals("p-other", SyncForm.passage(sent, null).joinedInto)
        assertEquals(john.text, SyncForm.passage(sent, null).text)
    }

    @Test
    fun aModeATagAndATestComeBackAsTheyWent() {
        val mode = TrainMode(
            "m", 5, name = "Psalms", enabled = false, sessionLength = null, translationId = "kjv",
            includeTagIds = listOf("a"), excludeTagIds = listOf("b"), testAsLevel = PassageLevel.THREE, order = PassageOrder.LEVEL,
        )
        assertEquals(mode, SyncForm.trainMode(SyncForm.trainMode(mode, null)))
        val tag = Tag("t", 3, name = "Church")
        assertEquals(tag, SyncForm.tag(SyncForm.tag(tag, null)))
        val test = HistoryEntry(
            id = "h", createdAt = 9, sessionId = "s", passageId = "p", level = TestLevel.L32,
            tries = listOf(TestTry(1, 2), TestTry(3, 4)), question = TestQuestion(missingWords = listOf(1, 3), showsAddress = true),
            errorCount = 2, errorKinds = listOf(TestErrorKind.WRONG_WORD), wrongAddresses = listOf(Address(1, 1, 1)),
            wrongPassageIds = listOf("q"), wrongWords = listOf(WrongWord(1, "x")),
        )
        assertEquals(test, SyncForm.test(SyncForm.test(test)))
    }

    @Test
    fun settingsOfThePhoneStayOnIt() {
        assertNull(SyncForm.setting("haptics", JsonBoolean(false), 1, null))
        assertNull(SyncForm.setting("developer-mode", JsonBoolean(true), 1, null))
        val sent = SyncForm.setting("appearance", JsonString("dark"), 1, null)
        assertEquals(JsonString("dark"), sent?.let(SyncForm::settingValue))
    }

    @Test
    fun aValueOnlyANewerAppKnowsIsNotReadableAndANewMemberIs() {
        val mode = SyncCases.mode("m")
        assertTrue(SyncForm.readable(mode.with("mood", JsonString("calm"))))
        assertFalse(SyncForm.readable(mode.with("order", JsonString("by-mood"))))
        assertFalse(SyncForm.readable(SyncCases.john.with("levels", JsonObject(mapOf("level" to JsonInteger(9))))))
        assertTrue(SyncForm.readable(SyncCases.setting("appearance", JsonString("dark"))))
        assertFalse(SyncForm.readable(SyncCases.setting("appearance", JsonString("sepia"))))
        assertTrue(SyncForm.readable(SyncCases.setting("a-newer-setting", JsonString("sepia"))))
        val test = SyncForm.test(HistoryEntry(id = "h", createdAt = 1, sessionId = "s", passageId = "p", level = TestLevel.L10, tries = listOf(TestTry(0, 1)), question = TestQuestion(), errorCount = 0))
        assertTrue(SyncForm.readable(test))
        assertFalse(SyncForm.readable(test.with("level", JsonInteger(99))))
    }
}
