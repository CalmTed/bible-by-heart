package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import java.time.LocalDate
import java.time.ZoneId
import java.util.SortedMap
import java.util.TreeMap

/**
 * What was trained on each calendar day, in one time zone: every screen that counts days, time
 * or sessions reads them from here. A test counts for its [day] with all its tries ([timeMs]).
 * Counted from the history rows by [of], or read from the totals stored beside them by
 * `HistoryStore.days`; both give the same.
 */
data class HistoryDays(
    /** Every day with any test, oldest first, with the time its tests took in milliseconds. */
    val time: SortedMap<LocalDate, Long>,
    /** The sessions with a test on each day trained; a session over midnight counts on both days. */
    val sessionsByDay: Map<LocalDate, Int>,
    /** The sessions in all, each once. */
    val sessions: Int,
    /** From this day on, [tests] holds every day trained; null when it holds none. */
    val testsFrom: LocalDate?,
    /** How many tests each passage had on a day, by passage id, for the days from [testsFrom]. */
    val tests: Map<LocalDate, Map<String, Int>>,
) {
    /** The days trained, oldest first. */
    val days: Set<LocalDate> get() = time.keys

    /** The first day trained; null with no training. */
    val first: LocalDate? get() = if (time.isEmpty()) null else time.firstKey()

    /** How many tests each passage had on [day], by passage id; [day] must be one [tests] covers. */
    fun testsOn(day: LocalDate): Map<String, Int> {
        require(testsFrom != null && !day.isBefore(testsFrom)) { "the tests of $day were not read" }
        return tests[day].orEmpty()
    }

    companion object {
        val NONE = HistoryDays(TreeMap(), emptyMap(), 0, null, emptyMap())

        /** The days of [history] in [zone], the tests of every day included. */
        fun of(history: List<HistoryEntry>, zone: ZoneId): HistoryDays {
            val time = TreeMap<LocalDate, Long>()
            val sessions = HashMap<LocalDate, MutableSet<String>>()
            val tests = HashMap<LocalDate, MutableMap<String, Int>>()
            for (entry in history) {
                val day = entry.day(zone)
                time.merge(day, entry.timeMs(), Long::plus)
                sessions.getOrPut(day) { HashSet() } += entry.sessionId
                tests.getOrPut(day) { HashMap() }.merge(entry.passageId, 1, Int::plus)
            }
            return HistoryDays(
                time = time,
                sessionsByDay = sessions.mapValues { it.value.size },
                sessions = history.mapTo(HashSet()) { it.sessionId }.size,
                testsFrom = LocalDate.MIN,
                tests = tests,
            )
        }
    }
}
