package com.calmted.biblebyheart.onboarding

import com.calmted.biblebyheart.ui.theme.Motion
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeOpeningTest {
    @Test
    fun theWordsWaitForTheSwordToStartMoving() {
        assertTrue(WelcomeScreen.wordsAfter() > Motion.INTRO_HOLD_MS)
    }

    @Test
    fun theButtonsComeAfterTheLastWords() {
        for (words in 0..12) {
            val lastWords = WelcomeScreen.wordsAfter() + (words - 1).coerceAtLeast(0) * Motion.STEP_MS
            assertTrue("$words words", WelcomeScreen.buttonsAfter(words) > lastWords)
        }
    }

    @Test
    fun theWholeOpeningIsUnderTwoSeconds() {
        // The welcome's title, greeting, two headings and five points.
        assertTrue(WelcomeScreen.buttonsAfter(9) + Motion.STEP_MS < 2000)
    }
}
