package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsSummaryTest {
    private fun passage(id: String, address: Address, level: PassageLevel = PassageLevel.ONE) = Passage(
        id = id, updatedAt = 1L, createdAt = 1L, translationId = "kjv", address = address, text = "", level = level,
    )

    private val john = passage("john", Address(42, 3, 16, 3, 18))
    private val psalm = passage("psalm", Address(18, 23, 1, 23, 6), PassageLevel.THREE)
    private val romans = passage("romans", Address(44, 8, 28), PassageLevel.THREE)

    private fun totals(vararg trained: Pair<PassageLevel, LevelTotal>) = AppTotals(
        timeMs = 0, tests = 0, sessions = 0, averageTestMs = 0, averageSessionMs = 0,
        byLevel = PassageLevel.entries.associateWith { LevelTotal(0, 0) } + trained.toMap(),
        dayAverage = Average(0, 0), weekAverage = Average(0, 0), score = 0, scoreChange = 0,
    )

    @Test
    fun allPassagesAreCountedWithTheirVerses() {
        val summary = StatsSummary.of(totals(), listOf(john, psalm, romans))
        assertEquals(PassageCount(3, 3 + 6 + 1), summary.all)
    }

    @Test
    fun onlyLevelsTrainedAtAreListedEachWithThePassagesSetToItNow() {
        val summary = StatsSummary.of(
            totals(PassageLevel.ONE to LevelTotal(4, 1000), PassageLevel.THREE to LevelTotal(2, 500), PassageLevel.FIVE to LevelTotal(1, 9)),
            listOf(john, psalm, romans),
        )
        assertEquals(
            mapOf(
                PassageLevel.ONE to PassageCount(1, 3),
                PassageLevel.THREE to PassageCount(2, 7),
                PassageLevel.FIVE to PassageCount(0, 0),
            ),
            summary.atLevel,
        )
    }

    @Test
    fun timeIsWrittenAsHoursMinutesAndSeconds() {
        assertEquals("00:00:00", clockTime(0))
        assertEquals("00:00:00", clockTime(-5000))
        assertEquals("01:05:09", clockTime((3600 + 5 * 60 + 9) * 1000L + 999))
        assertEquals("100:00:00", clockTime(100 * 3600 * 1000L))
    }

    @Test
    fun aChangeAlwaysShowsItsSign() {
        assertEquals("+3", signed(3))
        assertEquals("+0", signed(0))
        assertEquals("-2", signed(-2))
    }
}
