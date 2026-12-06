package com.calmted.biblebyheart.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RememberedPartTest {
    private val john = "For God so loved the world, that he gave his only begotten Son."

    @Test
    fun aPartInTheMiddleTrailsOffOnBothSides() {
        assertEquals("…God so loved the world…", RememberedPart(john, "God so loved the world").short)
    }

    @Test
    fun aPartThatStartsTheTextHasNoEllipsisBeforeIt() {
        assertEquals("For God so loved the world…", RememberedPart(john, "For God so loved the world").short)
    }

    @Test
    fun onlyPunctuationAfterThePartIsNotGoingOn() {
        assertEquals("…his only begotten Son", RememberedPart(john, "his only begotten Son").short)
    }

    @Test
    fun theWholeTextIsMarkedWhereThePartStands() {
        val part = RememberedPart(john, "so loved the world")
        assertTrue(part.isFound)
        assertEquals("so loved the world", john.substring(part.start, part.end))
    }

    @Test
    fun withNoPartOrAPartNotInTheTextTheWholeTextIsShownUnmarked() {
        for (missing in listOf(null, "", "loved the Word")) {
            val part = RememberedPart(john, missing)
            assertFalse(missing.toString(), part.isFound)
            assertEquals(missing.toString(), john, part.short)
            assertEquals(missing.toString(), part.start, part.end)
        }
    }
}
