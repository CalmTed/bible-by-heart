package com.calmted.biblebyheart.feedback

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BuildTimeTest {
    @Test
    fun theBuildNumberSaysWhenItWasBuilt() {
        assertEquals(Instant.parse("2026-12-21T12:30:00Z").toEpochMilli(), BuildTime.of(261221123))
        assertEquals(Instant.parse("2027-01-01T00:00:00Z").toEpochMilli(), BuildTime.of(270101000))
    }

    @Test
    fun aNumberThatIsNoTimeSaysNothing() {
        assertNull(BuildTime.of(1))
        assertNull(BuildTime.of(261321123))
        assertNull(BuildTime.of(261221126))
        assertNull(BuildTime.of(2612211230))
    }
}
