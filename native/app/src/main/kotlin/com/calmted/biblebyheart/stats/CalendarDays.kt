package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.StoredDataException
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * What the calendar shows: the [time] trained on each day, and each month's totals from the
 * [history] of every day, its tests included, and the [passages], deleted ones too (null when
 * they could not be read).
 */
class CalendarDays(private val history: HistoryDays, private val passages: List<Passage>?) {
    val time: TrainedTime = TrainedTime.of(history)

    /** What was trained in [month]. */
    fun totals(month: YearMonth): MonthTotals = MonthTotals.of(history, passages, month)

    companion object {
        /** Reads the calendar's days in [zone]. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, zone: ZoneId): CalendarDays {
            val history = parts.history.days(zone, testsFrom = LocalDate.MIN)
            // When a stored passage cannot be read, the verses are left out rather than the calendar.
            val passages = try {
                parts.passages.allWithDeleted()
            } catch (_: StoredDataException) {
                null
            }
            return CalendarDays(history, passages)
        }
    }
}
