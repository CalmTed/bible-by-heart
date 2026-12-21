package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import org.junit.Assert.assertEquals
import org.junit.Test

class OldTestIdsTest {
    private fun test(at: Long, level: TestLevel) = HistoryEntry(
        id = "",
        createdAt = at,
        sessionId = "s",
        passageId = "p",
        level = level,
        tries = listOf(TestTry(at - 1, at)),
        question = TestQuestion(),
        errorCount = 0,
        errorKinds = emptyList(),
        wrongAddresses = emptyList(),
        wrongPassageIds = emptyList(),
        wrongWords = emptyList(),
    )

    /** The same list as the database's migration is given in its device test, with the same ids. */
    @Test
    fun anIdIsWhenTheTestFinishedAndItsLevelCountedOnWhenTheyRepeat() {
        val first = TestLevel.entries.first { it.code == 10 }
        val other = TestLevel.entries.first { it.code == 20 }
        val ids = OldTestIds.of(listOf(test(1, first), test(5, first), test(5, first), test(5, other), test(5, first))).map { it.id }
        assertEquals(
            listOf("old-1-${first.code}", "old-5-${first.code}", "old-5-${first.code}-1", "old-5-${other.code}", "old-5-${first.code}-2"),
            ids,
        )
    }
}
