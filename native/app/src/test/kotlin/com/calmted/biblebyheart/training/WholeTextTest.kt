package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import org.junit.Assert.assertEquals
import org.junit.Test

class WholeTextTest {
    private val text = "One is here. Two follows. Three ends it."

    private fun asked(whole: WholeText) = whole.text.substring(whole.askedFrom, whole.askedUntil)

    @Test
    fun theAskedSentencesStandInTheWholeText() {
        val whole = WholeText.of(text, 1..1)
        assertEquals(WholeText("One is here.", "Two follows.", "Three ends it."), whole)
        assertEquals(text, whole.text)
        assertEquals("Two follows.", asked(whole))
    }

    @Test
    fun aPartAtEitherEndHasNothingPastIt() {
        val start = WholeText.of(text, 0..1)
        assertEquals(WholeText("", "One is here. Two follows.", "Three ends it."), start)
        assertEquals("One is here. Two follows.", asked(start))
        val end = WholeText.of(text, 1..5)
        assertEquals(WholeText("One is here.", "Two follows. Three ends it.", ""), end)
        assertEquals(text, end.text)
    }

    @Test
    fun aPartIsAskedWhenSentencesAreLeftOnEitherSide() {
        assertEquals(listOf(true, true, true), listOf(0..1, 1..1, 1..5).map { WholeText.of(text, it).isPartAsked })
        assertEquals(listOf(false, false, false), listOf(0..2, 3..3, null).map { WholeText.of(text, it).isPartAsked })
    }

    @Test
    fun withoutAPartOrWithOnePastAnEditedTextAllOfItWasAsked() {
        assertEquals(WholeText("", text, ""), WholeText.of(text, null))
        assertEquals(WholeText("", text, ""), WholeText.of(text, 3..3))
    }

    @Test
    fun anOptionThatShowsAllOfAShortPartsTextWasAskedWhole() {
        val text = "Deliver us from evil, for thine is the kingdom for ever. Amen."
        val prayer = passage("prayer", Address(39, 6, 13), text = text)
        val planned = PlannedTest("prayer", TestLevel.L11, TestQuestion(passageOptionIds = listOf("prayer"), sentences = 1..1))
        val test = AskedTest.textFor(planned, prayer, listOf(prayer), { it.text }, BookNameLanguage.ENGLISH, LevelStanding(prayer, perfectRun = 0))
        assertEquals("Deliver us from evil, for thine is the kingdom fo...", test.options.single())
        assertEquals(WholeText("", text, ""), test.whole)
    }

    @Test
    fun aTestOfEveryLevelKnowsTheWholeTextItsPartIsFrom() {
        val address = Address(42, 3, 16)
        val john = passage("john", address, text = LONG_TEXT)
        val standing = LevelStanding(john, perfectRun = 0)
        val language = BookNameLanguage.ENGLISH
        for (level in TestLevel.entries) {
            val question = TestQuestion(
                addressOptions = listOf(address), passageOptionIds = listOf("john"), missingWords = listOf(14), sentences = 1..1,
            )
            val planned = PlannedTest("john", level, question)
            val test = when (level) {
                TestLevel.L10 -> AskedTest.addressOf(planned, john, LONG_TEXT, language, standing)
                TestLevel.L11 -> AskedTest.textFor(planned, john, listOf(john), { it.text }, language, standing)
                TestLevel.L20 -> AskedTest.placeOf(planned, john, LONG_TEXT, language, standing)
                TestLevel.L21 -> AskedTest.firstWordsOf(planned, john, listOf(john), { it.text }, language, standing)
                TestLevel.L30, TestLevel.L32 -> AskedTest.gapsOf(planned, john, LONG_TEXT, language, standing)
                TestLevel.L40, TestLevel.L50 -> AskedTest.typingOf(planned, john, LONG_TEXT, language, standing)
            }
            assertEquals("$level", LONG_TEXT, test.whole.text)
            assertEquals("$level", "That whosoever believeth in him should not perish, but have everlasting life.", test.whole.asked)
        }
    }
}
