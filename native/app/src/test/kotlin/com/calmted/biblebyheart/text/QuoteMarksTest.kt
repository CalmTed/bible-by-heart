package com.calmted.biblebyheart.text

import org.junit.Assert.assertEquals
import org.junit.Test

class QuoteMarksTest {
    private fun unchanged(text: String) = assertEquals(text, textToLearn(text))

    @Test
    fun `speech that only opens or only closes in the text loses its mark`() {
        assertEquals("For God so loved the world.", textToLearn("\"For God so loved the world."))
        assertEquals("For God so loved the world.", textToLearn("For God so loved the world.\""))
        assertEquals("And he said to him, You shall love", textToLearn("And he said to him, \"You shall love"))
        assertEquals("...and they went.", textToLearn("\"...and they went."))
    }

    @Test
    fun `curly and angled marks count as the straight ones`() {
        assertEquals("For God so loved", textToLearn("\u201CFor God so loved"))
        assertEquals("Іди за мною.", textToLearn("Іди за мною.\u00BB"))
        unchanged("Він сказав: \u00ABІди за мною\u00BB\u2026 м\u2019ясо")
    }

    @Test
    fun `paired marks stay`() {
        unchanged("He said, \"Follow me.\" And he rose.")
        unchanged("\"You have heard that it was said, 'You shall love your neighbor.'\"")
        unchanged("Він сказав: -\"Іди за мною\", і той пішов.")
        unchanged("no marks at all")
        unchanged("")
    }

    @Test
    fun `only the mark without a pair goes`() {
        assertEquals("Go. He said, \"Come.\" And", textToLearn("\"Go. He said, \"Come.\" And"))
        assertEquals("it was said, 'Love.' But I say", textToLearn("\"it was said, 'Love.' But I say"))
        assertEquals("\"it was said, Love\" and", textToLearn("\"it was said, 'Love\" and"))
        assertEquals("Love. And then", textToLearn("Love.'\" And then"))
    }

    @Test
    fun `an apostrophe is no quote mark`() {
        unchanged("the LORD's house and the priests' bread, м'ясо")
        assertEquals("the LORD's house", textToLearn("\"the LORD's house"))
    }

    @Test
    fun `a mark standing alone leaves one space`() {
        assertEquals("one two", textToLearn("one \" two"))
    }
}
