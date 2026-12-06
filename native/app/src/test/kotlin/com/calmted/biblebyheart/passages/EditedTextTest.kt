package com.calmted.biblebyheart.passages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditedTextTest {
    private val verse = "For God so loved the world"

    @Test
    fun theTranslationsTextIsThePassagesTextUntilChangedByHand() {
        val text = EditedText().arrived(verse)
        assertEquals(verse, text.text)
        assertFalse(text.canPutBack)

        val changed = text.open().typed("$verse, that he gave")
        assertEquals("$verse, that he gave", changed.text)
        assertTrue(changed.canPutBack)
    }

    @Test
    fun typingTheTranslationsTextAgainIsNoHandChange() {
        val text = EditedText().arrived(verse).open().typed("For God").typed(verse)
        assertNull(text.own)
        assertFalse(text.canPutBack)
    }

    @Test
    fun puttingBackReturnsTheTranslationsTextAndKeepsTheFieldOpen() {
        val text = EditedText().arrived(verse).open().typed("Something else").putBack()
        assertEquals(verse, text.text)
        assertTrue(text.editing)
        assertFalse(text.canPutBack)
    }

    @Test
    fun aHandChangeStaysWhenTheTranslationsTextComesLater() {
        val text = EditedText().open().typed("My words").arrived(verse)
        assertEquals("My words", text.text)
        assertTrue(text.canPutBack)
    }

    @Test
    fun aHandChangeEqualToTheTextThatComesIsDropped() {
        val text = EditedText().open().typed(verse).arrived(verse)
        assertNull(text.own)
        assertEquals(verse, text.text)
    }

    @Test
    fun nothingToPutBackWhileTheTranslationsTextHasNotCome() {
        val text = EditedText().open().typed("My words")
        assertFalse(text.canPutBack)
        assertTrue(text.ready)
    }

    @Test
    fun anEmptiedTextCannotBeAdded() {
        assertFalse(EditedText().arrived(verse).open().typed("  ").ready)
        assertFalse(EditedText().ready)
        assertTrue(EditedText().arrived(verse).ready)
    }

    @Test
    fun doneClosesTheFieldAndKeepsTheText() {
        val text = EditedText().arrived(verse).open().typed("Mine").done()
        assertFalse(text.editing)
        assertEquals("Mine", text.text)
    }

    @Test
    fun theTranslationsTextComesFoldedSoTheFieldOpeningItIsNoHandChange() {
        val text = EditedText().arrived("God so\u00A0loved\nthe world").open()
        val field = text.text.orEmpty()

        assertEquals("God so loved the world", field)
        assertFalse(text.typed(field).canPutBack)
    }

    @Test
    fun aHandChangeOrOwnWordsAreTypedByHandSoAnotherAddressAsksFirst() {
        assertTrue(EditedText().arrived(verse).open().typed("$verse, that he gave").typedByHand)
        assertTrue(EditedText(editing = true).typed("My own words").typedByHand)
    }

    @Test
    fun theTranslationsTextOrAnEmptyFieldIsNotTypedByHand() {
        assertFalse(EditedText().typedByHand)
        assertFalse(EditedText().arrived(verse).open().typedByHand)
        assertFalse(EditedText().arrived(verse).open().typed("Mine").typed(verse).typedByHand)
        assertFalse(EditedText(editing = true).typed("").typedByHand)
        assertFalse(EditedText().arrived(verse).open().typed("   ").typedByHand)
        assertFalse(EditedText().arrived(verse).open().typed("Mine").putBack().typedByHand)
    }
}
