package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.stats.DayTotal
import com.calmted.biblebyheart.stats.HistoryDays
import java.time.LocalDate
import java.util.TreeMap
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeDaysTest {
    private val monday = LocalDate.of(2026, 11, 30)

    private fun week(vararg totals: Int?) = HomeDays(
        DaysForm.WEEK,
        totals.mapIndexed { i, total -> DayTotal(monday.plusDays(i.toLong()), total ?: 0, trained = total != null) },
        WeeklyMetric.VERSES,
        monday.plusDays(6),
    )

    /** The days shown on a Wednesday after [inARow] days trained up to it, a minute each. */
    private fun after(inARow: Int): HomeDays {
        val today = LocalDate.of(2026, 12, 9)
        val time = TreeMap((0L until inARow).associate { today.minusDays(it) to 60_000L })
        return HomeDays.of(HistoryDays.NONE.copy(time = time), emptyList(), WeeklyMetric.MINUTES, today)
    }

    @Test
    fun theDaysShownAddUp() {
        assertEquals(12, week(3, null, 9, null, null, null, 0).total)
    }

    @Test
    fun aDayCountsAsTrainedWhenItHasTestsEvenWithNothingToAdd() {
        assertEquals(3, week(3, null, 9, null, null, null, 0).daysTrained)
    }

    @Test
    fun eachFormShowsItsWholeWeeksUpToThisOne() {
        for ((inARow, form) in mapOf(3 to DaysForm.WEEK, 20 to DaysForm.MONTH, 60 to DaysForm.MONTHS)) {
            val shown = after(inARow)
            assertEquals(form, shown.form)
            assertEquals(form.weeks * 7, shown.days.size)
            assertEquals(LocalDate.of(2026, 12, 13), shown.days.last().date)
        }
    }

    @Test
    fun whatIsCountedFollowsTheMetricAsked() {
        assertEquals(20, after(20).total)
    }
}
