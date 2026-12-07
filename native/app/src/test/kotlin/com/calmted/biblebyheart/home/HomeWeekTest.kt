package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.stats.DayTotal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeWeekTest {
    private val monday = LocalDate.of(2026, 11, 30)

    private fun week(vararg totals: Int?) = HomeWeek(
        totals.mapIndexed { i, total -> DayTotal(monday.plusDays(i.toLong()), total ?: 0, trained = total != null) },
        WeeklyMetric.VERSES,
        monday.plusDays(6),
    )

    @Test
    fun theWeekAddsUpEveryDay() {
        assertEquals(12, week(3, null, 9, null, null, null, 0).total)
    }

    @Test
    fun aDayCountsAsTrainedWhenItHasTestsEvenWithNothingToAdd() {
        assertEquals(3, week(3, null, 9, null, null, null, 0).daysTrained)
    }

    @Test
    fun theBestDayIsTheOneWithMoreThanAnyOther() {
        assertEquals(monday.plusDays(2), week(3, null, 9, 4, null, null, 0).bestDay?.date)
    }

    @Test
    fun whenTheMostIsSharedNoDayIsTheBest() {
        assertNull(week(3, null, 9, 9, null, null, 0).bestDay)
    }

    @Test
    fun aWeekWithNothingHasNoBestDay() {
        assertNull(week(null, null, null, null, null, null, 0).bestDay)
        assertNull(week(null, null, null, null, null, null, null).bestDay)
    }
}
