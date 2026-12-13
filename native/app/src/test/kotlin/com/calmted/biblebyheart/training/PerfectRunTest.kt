package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.training.GeneratorFixtures.entry
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import org.junit.Assert.assertEquals
import org.junit.Test

class PerfectRunTest {
    private val john = passage("j", Address(42, 3, 16), maxLevel = PassageLevel.TWO)

    @Test
    fun countsTheLatestErrorlessTestsAtTheHighestLevelUntilTheFirstThatIsNot() {
        val history = listOf(
            entry("j", 4, TestLevel.L21),
            entry("j", 1, TestLevel.L20),
            entry("j", 3, TestLevel.L20),
            entry("j", 2, TestLevel.L20, errorCount = 1),
        )
        assertEquals(2, PerfectRun.of(history, john))
    }

    @Test
    fun aTestBelowTheHighestLevelEndsTheRun() {
        val history = listOf(entry("j", 1, TestLevel.L20), entry("j", 2, TestLevel.L11))
        assertEquals(0, PerfectRun.of(history, john))
    }

    @Test
    fun aTestAboveTheHighestLevelCounts() {
        assertEquals(1, PerfectRun.of(listOf(entry("j", 1, TestLevel.L30)), john))
    }

    @Test
    fun otherPassagesTestsDoNotCountOrBreakTheRun() {
        val history = listOf(entry("j", 1, TestLevel.L20), entry("x", 2, TestLevel.L10, errorCount = 3))
        assertEquals(1, PerfectRun.of(history, john))
    }

    @Test
    fun noHistoryIsNoRun() {
        assertEquals(0, PerfectRun.of(emptyList(), john))
    }
}
