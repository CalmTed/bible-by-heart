package com.calmted.biblebyheart.ui.theme

import com.calmted.biblebyheart.data.ScriptureSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextSizeTest {
    private val everyStyle = listOf(
        TextStyle.OVERLINE, TextStyle.DISPLAY, TextStyle.TITLE, TextStyle.HEADING, TextStyle.BODY,
        TextStyle.BODY_STRONG, TextStyle.CAPTION, TextStyle.CAPTION_STRONG, TextStyle.BUTTON,
        TextStyle.SCRIPTURE, TextStyle.SCRIPTURE_CARD, TextStyle.ADDRESS, TextStyle.ADDRESS_LARGE,
        TextStyle.SCRIPTURE_INPUT,
    )

    @Test
    fun mediumKeepsEveryStyleAsItWas() {
        for (style in everyStyle) {
            assertEquals(style.sizeSp, style.sizeSp(ScriptureSize.MEDIUM), 0.001f)
        }
    }

    @Test
    fun theChosenSizeScalesEveryStyleTheSameWay() {
        val large = ScriptureSize.LARGE
        for (style in everyStyle) {
            assertEquals(style.sizeSp * large.sp / 19f, style.sizeSp(large), 0.001f)
        }
    }

    @Test
    fun scriptureReadsLargerAndItsSmallerStylesKeepTheirOrderAtEverySize() {
        for (size in ScriptureSize.entries) {
            assertTrue(TextStyle.SCRIPTURE_CARD.sizeSp(size) < TextStyle.SCRIPTURE.sizeSp(size))
            assertTrue(TextStyle.SCRIPTURE_INPUT.sizeSp(size) < TextStyle.SCRIPTURE.sizeSp(size))
            assertTrue(TextStyle.CAPTION.sizeSp(size) < TextStyle.BODY.sizeSp(size))
        }
    }
}
