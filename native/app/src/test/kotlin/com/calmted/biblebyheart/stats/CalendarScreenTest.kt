package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.ui.motion.FrameClock
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarScreenTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun time(finishedAt: String): CalendarDays {
        val end = LocalDateTime.parse(finishedAt).atZone(kyiv).toInstant().toEpochMilli()
        val test = HistoryEntry(
            id = "h", createdAt = end, sessionId = "s", passageId = "p", level = TestLevel.L10,
            tries = listOf(TestTry(end - 60_000, end)), question = TestQuestion(), errorCount = 0,
        )
        return CalendarDays(HistoryDays.of(listOf(test), kyiv), emptyList())
    }

    @Test
    fun theCalendarStepsOnlyWhereAMonthWasTrained() {
        val screen = CalendarScreen("calendar", { error("no views") }, FrameClock({}, { 0L }), YearMonth.of(2026, 12), {}, {}, {})
        screen.step(forward = false)
        assertEquals(YearMonth.of(2026, 12), screen.month)
        screen.show(time("2026-10-01T09:00"))
        screen.step(forward = false)
        assertEquals(YearMonth.of(2026, 10), screen.month)
        screen.step(forward = false)
        assertEquals(YearMonth.of(2026, 10), screen.month)
        screen.step(forward = true)
        assertEquals(YearMonth.of(2026, 10), screen.month)
    }
}
