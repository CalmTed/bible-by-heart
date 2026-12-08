package com.calmted.biblebyheart.ui.theme

import com.calmted.biblebyheart.data.ScriptureSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptureSizeTest {
    @Test
    fun mediumKeepsEveryScriptureStyleAsItWas() {
        for (style in listOf(TextStyle.SCRIPTURE, TextStyle.SCRIPTURE_CARD, TextStyle.SCRIPTURE_INPUT)) {
            assertEquals(style.sizeSp, style.sizeSp(ScriptureSize.MEDIUM), 0.001f)
        }
    }

    @Test
    fun theChosenSizeScalesScriptureToReadAndItsSmallerStyles() {
        val large = ScriptureSize.LARGE
        assertEquals(large.sp, TextStyle.SCRIPTURE.sizeSp(large), 0.001f)
        assertEquals(16f * large.sp / 19f, TextStyle.SCRIPTURE_CARD.sizeSp(large), 0.001f)
        assertEquals(18f * large.sp / 19f, TextStyle.SCRIPTURE_INPUT.sizeSp(large), 0.001f)
    }

    @Test
    fun theOrderOfScriptureStylesHoldsAtEverySize() {
        for (size in ScriptureSize.entries) {
            assertTrue(TextStyle.SCRIPTURE_CARD.sizeSp(size) < TextStyle.SCRIPTURE.sizeSp(size))
            assertTrue(TextStyle.SCRIPTURE_INPUT.sizeSp(size) < TextStyle.SCRIPTURE.sizeSp(size))
        }
    }

    @Test
    fun textThatIsNotScriptureKeepsItsSize() {
        for (size in ScriptureSize.entries) {
            assertEquals(TextStyle.BODY.sizeSp, TextStyle.BODY.sizeSp(size), 0.001f)
            assertEquals(TextStyle.BUTTON.sizeSp, TextStyle.BUTTON.sizeSp(size), 0.001f)
        }
    }
}
