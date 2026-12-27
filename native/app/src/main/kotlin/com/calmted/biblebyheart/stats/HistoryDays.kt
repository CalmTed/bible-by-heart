package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import java.time.LocalDate
import java.time.ZoneId
import java.util.SortedMap
import java.util.TreeMap

/**
 * What was trained on each calendar day, in one time zone: every screen that counts days, time
 * or sessions reads them from here. A test counts for its day ([testDay]) with all its tries ([timeMs]).
 * Counted from the history rows by [of], or read from the totals stored beside them by
 * `HistoryStore.days`; both give the same.
 */
data class HistoryDays(
    /** Every day with any test, oldest first, with the time its tests took in milliseconds. */
    val time: SortedMap<LocalDate, Long>,
    /** How many tests each day trained had, every day included. */
    val testCounts: Map<LocalDate, Int>,
    /** The sessions with a test on each day trained; a session over midnight counts on both days. */
    val sessionsByDay: Map<LocalDate, Int>,
    /** The sessions in all, each once. */
    val sessions: Int,
    /** From this day on, [tests] holds every day trained; null when it holds none. */
    val testsFrom: LocalDate?,
    /** How many tests each passage had on a day, by passage id, for the days from [testsFrom]. */
    val tests: Map<LocalDate, Map<String, Int>>,
    /** When the last test of each day that ran past midnight finished; a day that ended in time is left out. */
    val lateUntil: Map<LocalDate, Long> = emptyMap(),
) {
    /** The days trained, oldest first. */
    val days: Set<LocalDate> get() = time.keys

    /** The first day trained; null with no training. */
    val first: LocalDate? get() = if (time.isEmpty()) null else time.firstKey()

    /** The first moment after [day] in [zone]: midnight, or the end of the training that ran past it. */
    fun endOf(day: LocalDate, zone: ZoneId): Long = lateUntil[day]?.plus(1) ?: startOf(day.plusDays(1), zone)

    /** The day the moment [at] counts for in [zone], such as a level reached then. */
    fun dayOf(at: Long, zone: ZoneId): LocalDate {
        val day = dateOf(at, zone)
        val before = day.minusDays(1)
        return if (before in lateUntil && at < endOf(before, zone)) before else day
    }

    /** How many tests each passage had on [day], by passage id; [day] must be one [tests] covers. */
    fun testsOn(day: LocalDate): Map<String, Int> {
        require(testsFrom != null && !day.isBefore(testsFrom)) { "the tests of $day were not read" }
        return tests[day].orEmpty()
    }

    /**
     * These days as if the tests [removed], every one counted here, never happened. [testsFrom]
     * covers each of their days. [sessionOf] gives every test of a session, so a session keeps a
     * day while another of its tests is on it.
     */
    fun without(removed: List<HistoryEntry>, zone: ZoneId, sessionOf: (String) -> List<HistoryEntry>): HistoryDays {
        if (removed.isEmpty()) return this
        val testDays = TestDays(zone, sessionOf)
        val keptTime = TreeMap(time)
        val keptTests = HashMap<LocalDate, MutableMap<String, Int>>()
        val keptCounts = HashMap(testCounts)
        for ((day, byPassage) in tests) keptTests[day] = HashMap(byPassage)
        for (entry in removed) {
            val day = testDays.of(entry)
            require(testsFrom != null && !day.isBefore(testsFrom)) { "the tests of $day were not read" }
            val byPassage = keptTests.getValue(day)
            val left = byPassage.getValue(entry.passageId) - 1
            if (left == 0) byPassage.remove(entry.passageId) else byPassage[entry.passageId] = left
            keptTime.merge(day, -entry.timeMs(), Long::plus)
            val testsLeft = keptCounts.getValue(day) - 1
            if (testsLeft == 0) keptCounts.remove(day) else keptCounts[day] = testsLeft
            if (byPassage.isEmpty()) {
                keptTests.remove(day)
                keptTime.remove(day)
            }
        }
        val keptByDay = HashMap(sessionsByDay)
        val keptLate = HashMap(lateUntil)
        var keptSessions = sessions
        val removedIds = removed.mapTo(HashSet()) { it.id }
        for ((sessionId, gone) in removed.groupBy { it.sessionId }) {
            val kept = sessionOf(sessionId).filter { it.id !in removedIds }
            if (kept.isEmpty()) keptSessions--
            for ((day, goneOnDay) in gone.groupBy(testDays::of)) {
                val keptOnDay = kept.filter { testDays.of(it) == day }
                if (goneOnDay.any { it.finishedAt() == lateUntil[day] }) {
                    val late = keptOnDay.map { it.finishedAt() }.filter { dateOf(it, zone) != day }.maxOrNull()
                    if (late != null) keptLate[day] = late else keptLate.remove(day)
                }
                if (keptOnDay.isNotEmpty()) continue
                val left = keptByDay.getValue(day) - 1
                if (left == 0) keptByDay.remove(day) else keptByDay[day] = left
            }
        }
        return HistoryDays(keptTime, keptCounts, keptByDay, keptSessions, testsFrom, keptTests, keptLate)
    }

    companion object {
        val NONE = HistoryDays(TreeMap(), emptyMap(), emptyMap(), 0, null, emptyMap())

        /** The days of [history], which holds every test of its sessions, in [zone], the tests of every day included. */
        fun of(history: List<HistoryEntry>, zone: ZoneId): HistoryDays {
            val time = TreeMap<LocalDate, Long>()
            val sessions = HashMap<LocalDate, MutableSet<String>>()
            val tests = HashMap<LocalDate, MutableMap<String, Int>>()
            val lateUntil = HashMap<LocalDate, Long>()
            val testDays = TestDays.within(history, zone)
            for (entry in history) {
                val day = testDays.of(entry)
                if (day != dateOf(entry.finishedAt(), zone)) lateUntil.merge(day, entry.finishedAt(), ::maxOf)
                time.merge(day, entry.timeMs(), Long::plus)
                sessions.getOrPut(day) { HashSet() } += entry.sessionId
                tests.getOrPut(day) { HashMap() }.merge(entry.passageId, 1, Int::plus)
            }
            return HistoryDays(
                time = time,
                testCounts = tests.mapValues { (_, byPassage) -> byPassage.values.sum() },
                sessionsByDay = sessions.mapValues { it.value.size },
                sessions = history.mapTo(HashSet()) { it.sessionId }.size,
                testsFrom = LocalDate.MIN,
                tests = tests,
                lateUntil = lateUntil,
            )
        }
    }
}
