package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.ui.motion.FrameClock
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DayScreenTest {
    private val december3 = LocalDate.of(2026, 12, 3)
    private val november20 = LocalDate.of(2026, 11, 20)

    private fun summary(day: LocalDate, before: LocalDate?, after: LocalDate?) =
        DaySummary(day, 0, 0, 0, emptyList(), before, after, 0, emptySet(), emptyList(), emptyList())

    @Test
    fun theDayStepsOnlyToADayTrainedAndTellsWhere() {
        val loads = mutableListOf<LocalDate>()
        val turned = mutableListOf<LocalDate>()
        val screen = DayScreen(
            "calendar_day", { error("no views") }, FrameClock({}, { 0L }), december3,
            load = { day, _ -> loads += day }, onDay = { turned += it }, repeat = {}, report = {},
        )
        screen.step(forward = false)
        assertEquals(december3, screen.day)
        screen.show(summary(december3, before = november20, after = null))
        screen.step(forward = true)
        assertEquals(december3, screen.day)
        screen.step(forward = false)
        assertEquals(november20, screen.day)
        assertEquals(listOf(november20), turned)
        assertEquals(listOf(november20), loads)
        // Until the new day is loaded the old day's neighbors say nothing about it.
        screen.step(forward = false)
        assertEquals(november20, screen.day)
    }

    @Test
    fun anAnswerForAnotherDayIsNotShown() {
        val screen = DayScreen(
            "calendar_day", { error("no views") }, FrameClock({}, { 0L }), december3,
            load = { _, _ -> }, onDay = {}, repeat = {}, report = {},
        )
        screen.show(summary(november20, before = null, after = december3))
        assertEquals(null, screen.summary)
    }
}
