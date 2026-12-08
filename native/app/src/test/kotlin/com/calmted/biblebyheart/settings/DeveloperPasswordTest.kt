package com.calmted.biblebyheart.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DeveloperPasswordTest {
    @Test
    fun theAnswerIsSeventeenTimesTheNumberModuloNineNineNineNine() {
        assertEquals(0, DeveloperPassword.answerFor(0))
        assertEquals(17, DeveloperPassword.answerFor(1))
        assertEquals(17, DeveloperPassword.answerFor(10000))
    }

    @Test
    fun theTypedAnswerIsAcceptedWithSpacesAroundIt() {
        assertTrue(DeveloperPassword.isAnswer(1, "17"))
        assertTrue(DeveloperPassword.isAnswer(1, " 17 "))
    }

    @Test
    fun anotherNumberOrAPaddedAnswerIsRefused() {
        assertFalse(DeveloperPassword.isAnswer(1, "18"))
        assertFalse(DeveloperPassword.isAnswer(1, "017"))
        assertFalse(DeveloperPassword.isAnswer(1, ""))
    }

    @Test
    fun aNewNumberStaysInItsRange() {
        val random = Random(7)
        repeat(1000) {
            val number = DeveloperPassword.newNumber(random)
            assertTrue(number in 0..DeveloperPassword.LARGEST_NUMBER)
        }
    }
}
