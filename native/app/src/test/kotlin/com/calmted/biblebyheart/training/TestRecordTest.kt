package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.TestErrorKind
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestRecordTest {
    private val john = passage("john", Address(42, 3, 16))
    private val standing = LevelStanding(john, perfectRun = 0)
    private val tries = listOf(TestTry(1L, 2L), TestTry(3L, 7L))
    private val addresses = listOf(Address(42, 3, 16), Address(0, 1, 1), Address(18, 23, 1), Address(44, 8, 28))

    @Test
    fun aRightAnswerWithNoErrorsIsRecordedClean() {
        val test = AskedTest.addressOf(PlannedTest("john", TestLevel.L10, TestQuestion(addressOptions = addresses)), john, john.text, BookNameLanguage.ENGLISH, standing)
        val entry = TestRecord.of("e", "s", test, emptyList(), tries)
        assertEquals(0, entry.errorCount)
        assertTrue(entry.errorKinds.isEmpty())
        assertEquals(7L, entry.createdAt)
        assertEquals("john", entry.passageId)
        assertEquals("s", entry.sessionId)
        assertEquals(TestLevel.L10, entry.level)
        assertEquals(tries, entry.tries)
    }

    @Test
    fun aWrongAddressIsRecordedWithTheAddressGiven() {
        val test = AskedTest.addressOf(PlannedTest("john", TestLevel.L10, TestQuestion(addressOptions = addresses)), john, john.text, BookNameLanguage.ENGLISH, standing)
        val entry = TestRecord.of("e", "s", test, listOf(Answer.Option(1), Answer.At(Address(18, 23, 1))), tries)
        assertEquals(2, entry.errorCount)
        assertEquals(listOf(TestErrorKind.WRONG_ADDRESS_FOR_TEXT, TestErrorKind.WRONG_ADDRESS_FOR_TEXT), entry.errorKinds)
        assertEquals(listOf(Address(0, 1, 1), Address(18, 23, 1)), entry.wrongAddresses)
    }

    @Test
    fun aWrongPassageIsRecordedByItsId() {
        val entry = TestRecord.of("e", "s", AskedTest.placeOf(PlannedTest("john", TestLevel.L21, TestQuestion()), john, john.text, BookNameLanguage.ENGLISH, standing), listOf(Answer.Found("romans")), tries)
        assertEquals(listOf(TestErrorKind.WRONG_TEXT_FOR_ADDRESS), entry.errorKinds)
        assertEquals(listOf("romans"), entry.wrongPassageIds)
    }

    @Test
    fun aWrongWordInAPartIsCountedFromThePassagesStart() {
        val planned = PlannedTest("john", TestLevel.L40, TestQuestion(showsAddress = true, sentences = 1..1))
        val test = AskedTest.typingOf(planned, john, john.text, BookNameLanguage.ENGLISH, standing)
        assertEquals("It has two sentences.", test.typing?.text)
        val entry = TestRecord.of("e", "s", test, listOf(Answer.Taken("It ha", "hat"), Answer.Typed("It has to")), tries)
        assertEquals(listOf(WrongWord(4, "hat"), WrongWord(5, "to")), entry.wrongWords)
        assertEquals(listOf(TestErrorKind.WRONG_WORD, TestErrorKind.WRONG_WORD), entry.errorKinds)
    }

    @Test
    fun aWrongGapWordIsRecordedWhereItsGapStands() {
        val planned = PlannedTest("john", TestLevel.L30, TestQuestion(missingWords = listOf(2, 5)))
        val test = AskedTest.gapsOf(planned, john, john.text, BookNameLanguage.ENGLISH, standing)
        val entry = TestRecord.of("e", "s", test, listOf(Answer.Word(0, 5)), tries)
        assertEquals(listOf(WrongWord(2, "two")), entry.wrongWords)
    }

    @Test
    fun pastingAndSteppingBackAreErrorsOfTheirOwn() {
        val planned = PlannedTest("john", TestLevel.L50, TestQuestion(showsAddress = true))
        val test = AskedTest.typingOf(planned, john, john.text, BookNameLanguage.ENGLISH, standing)
        val entry = TestRecord.of("e", "s", test, listOf(Answer.Pasted("Text")), tries, steppedBack = true)
        assertEquals(listOf(TestErrorKind.MORE_THAN_ONE_CHARACTER, TestErrorKind.LEVEL_DOWN), entry.errorKinds)
        assertEquals(2, entry.errorCount)
        assertTrue(entry.wrongWords.isEmpty())
    }
}
