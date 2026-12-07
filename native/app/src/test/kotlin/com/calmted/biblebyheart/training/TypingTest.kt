package com.calmted.biblebyheart.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingTest {
    private val typing = Typing("In the beginning God created the heaven - and the earth.")

    @Test
    fun theRowOffersThePassagesOwnWordsFromHereOnThatStartWithWhatIsTyped() {
        assertEquals(listOf("the"), typing.row("In the beginning God created th"))
        assertEquals(listOf("heaven"), typing.row("In the beginning God created h"))
        assertEquals(listOf("created"), typing.row("In the beginning God c"))
        assertTrue(typing.row("In the beginning God created the heaven - and the earth. In").isEmpty())
    }

    @Test
    fun theRowOffersEachWordOnceTheLikestFirst() {
        assertEquals(listOf("the", "then"), Typing("in the heaven and then the earth").row("in th"))
    }

    @Test
    fun theRowIsEmptyBeforeAWordIsStartedAndOnceItIsTypedOut() {
        assertTrue(typing.row("").isEmpty())
        assertTrue(typing.row("In the ").isEmpty())
        assertTrue(typing.row("In the").isEmpty())
        assertEquals(listOf("the"), typing.row("In th"))
    }

    @Test
    fun theRowForgivesCaseAndLookalikes() {
        assertEquals(listOf("Господь"), Typing("Господь мій Пастир").row("гос"))
        assertEquals(listOf("created"), typing.row("In the beginning God CREА"))
    }

    @Test
    fun aRightWordGoesInAsThePassageWritesItWithASpace() {
        assertTrue(typing.isRight("In the beg", "beginning"))
        assertEquals("In the beginning ", typing.take("In the beg", "BEGINNING"))
    }

    @Test
    fun aLoneMarkComesAlongWithTheWordBeforeIt() {
        assertEquals("In the beginning God created the heaven - ", typing.take("In the beginning God created the he", "heaven"))
    }

    @Test
    fun aWordTakenWhereAnotherStandsIsWrong() {
        assertFalse(typing.isRight("In the beginning God created th", "heaven"))
        assertEquals("In the beginning God created heaven ", typing.take("In the beginning God created th", "heaven"))
    }

    @Test
    fun fittingCountsTheTypedLettersThatMatchTheStart() {
        assertEquals(6, typing.fitting("In the"))
        assertEquals(8, typing.fitting("In the bx"))
        assertEquals(5, typing.fitting("IN thx"))
        assertEquals(0, typing.fitting("x"))
    }

    @Test
    fun fittingForgivesPunctuationLeftOutOrAdded() {
        val typing = Typing("Behold, the days come - saith the Lord.")
        assertEquals(10, typing.fitting("Behold the"))
        assertEquals(12, typing.fitting("Behold, the,"))
        assertEquals(20, typing.fitting("Behold the days come"))
        assertEquals(26, typing.fitting("Behold the days come saith"))
        assertEquals(6, typing.fitting("Behold,the"))
    }

    @Test
    fun theTextIsDoneWhenTheWholeOfItIsTypedPunctuationForgiven() {
        assertFalse(typing.done("In the beginning God created the heaven - and the"))
        assertTrue(typing.done("in the beginning God created the heaven and the earth"))
    }

    @Test
    fun theWordBeingTypedIsCountedBySpaces() {
        assertEquals(0, typing.at(""))
        assertEquals(1, typing.at("In t"))
        assertEquals(2, typing.at("In the "))
    }

    private val checked = typing.copy(cuts = 5)

    @Test
    fun aCheckedTypingHasNoRow() {
        assertFalse(typing.checked)
        assertTrue(checked.checked)
        assertTrue(checked.row("In th").isEmpty())
    }

    @Test
    fun aCutKeepsTheRightPartAndAddsTheNextLetter() {
        assertEquals("In the be", checked.cut("In the bx"))
        assertEquals("In the be", checked.cut("in THE bx and more"))
        assertEquals("I", checked.cut(""))
        assertEquals("I", checked.cut("On"))
    }

    @Test
    fun aCutSkipsSpacesAndMarksOnTheWayToTheNextLetter() {
        assertEquals("In the b", checked.cut("In the"))
        assertEquals("In the beginning God created the heaven - and t", checked.cut("In the beginning God created the heaven and"))
    }

    @Test
    fun aCutOfTheWholeTextIsTheWholeText() {
        assertEquals("In the beginning God created the heaven - and the earth.", checked.cut("In the beginning God created the heaven - and the earth."))
    }

    @Test
    fun theWrongWordIsTheFirstThatIsNotThePassages() {
        assertEquals(Typing.WrongWord(2, "beginnin"), checked.wrongWord("In the beginnin God"))
        assertEquals(Typing.WrongWord(2, null), checked.wrongWord("In the"))
        assertEquals(Typing.WrongWord(1, "tha"), checked.wrongWord("In tha beginning"))
        assertEquals(Typing.WrongWord(0, null), checked.wrongWord(""))
        assertEquals(Typing.WrongWord(10, "More"), checked.wrongWord("In the beginning God created the heaven - and the earth. More"))
    }

    @Test
    fun aLoneMarkLeftOutDoesNotMoveTheWrongWord() {
        assertEquals(Typing.WrongWord(10, "erth"), checked.wrongWord("In the beginning God created the heaven and the erth"))
        assertEquals(Typing.WrongWord(9, "tha"), checked.wrongWord("In the beginning God created the heaven - - and tha earth"))
    }
}
