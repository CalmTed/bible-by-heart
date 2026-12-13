package com.calmted.biblebyheart.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstWordsTest {
    private val words = FirstWords(
        listOf(
            FirstWords.Found("fear", "For God hath not given us the spirit of fear."),
            FirstWords.Found("john", "For God so loved the world."),
            FirstWords.Found("romans", "But God commendeth his love toward us."),
            FirstWords.Found("isaiah", "For unto us a child is born."),
            FirstWords.Found("jeremiah", "For I know the thoughts that I think toward you."),
        ),
    )

    @Test
    fun nothingRisesBeforeTwoLetters() {
        assertTrue(words.found("").isEmpty())
        assertTrue(words.found("F").isEmpty())
    }

    @Test
    fun findsThePassagesThatStartWithWhatIsTypedIgnoringCase() {
        assertEquals(listOf("fear", "john"), words.found("for god").map { it.passageId })
        assertEquals(listOf("romans"), words.found("BUT").map { it.passageId })
        assertTrue(words.found("God").isEmpty())
    }

    @Test
    fun atMostThreeRiseInTheirOrder() {
        assertEquals(listOf("fear", "john", "isaiah"), words.found("Fo").map { it.passageId })
    }

    @Test
    fun knowsTheTextOfItsPassagesOnly() {
        assertEquals("For God so loved the world.", words.textOf("john"))
        assertEquals(null, words.textOf("nowhere"))
    }

    @Test
    fun showsAShortTextWholeAndCutsALongOne() {
        assertEquals("For God so loved the world.", FirstWords.shown("For God so loved the world."))
        assertEquals("For God so loved the world, that he gave his onl...", FirstWords.shown(GeneratorFixtures.LONG_TEXT))
    }

    @Test
    fun neverCutsInsideWhatIsTyped() {
        val typed = GeneratorFixtures.LONG_TEXT.take(60)
        val shown = FirstWords.shown(GeneratorFixtures.LONG_TEXT, typed)
        assertTrue(shown.startsWith(typed))
        assertTrue(shown.endsWith("..."))
    }
}
