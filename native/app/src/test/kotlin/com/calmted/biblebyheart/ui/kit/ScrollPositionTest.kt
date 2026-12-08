package com.calmted.biblebyheart.ui.kit

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollPositionTest {
    @Test
    fun aPositionStillWaitingForItsRowsIsSavedAsItIs() {
        // A page saved before its rows arrive reads zero from the view; the waiting position is kept.
        assertEquals(640, savedScrollY(pending = 640, current = 0))
    }

    @Test
    fun onceAppliedTheCurrentPositionIsSaved() {
        assertEquals(120, savedScrollY(pending = 0, current = 120))
    }

    @Test
    fun aPageNeverScrolledIsSavedAtTheTop() {
        assertEquals(0, savedScrollY(pending = 0, current = 0))
    }
}
