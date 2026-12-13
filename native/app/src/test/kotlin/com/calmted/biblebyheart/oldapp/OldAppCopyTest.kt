package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.oldapp.OldAppCopy.DAY_MS
import org.junit.Assert.assertEquals
import org.junit.Test

class OldAppCopyTest {
    private val copiedAt = 1_800_000_000_000L

    @Test
    fun theStreakIsKeptForADayAfterTheCopy() {
        assertEquals(copiedAt..copiedAt + DAY_MS, OldAppCopy.keptSpan(copiedAt, copiedAt + 30 * DAY_MS))
    }

    @Test
    fun theKeptTimeEndsAtTheMove() {
        assertEquals(copiedAt..copiedAt + 1000, OldAppCopy.keptSpan(copiedAt, copiedAt + 1000))
    }

    @Test
    fun aMoveDatedBeforeTheCopyKeepsOnlyTheCopysMoment() {
        assertEquals(copiedAt..copiedAt, OldAppCopy.keptSpan(copiedAt, copiedAt - DAY_MS))
    }
}
