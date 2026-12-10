package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.stats.HistoryDays
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The day totals the history store keeps beside its entries, on the phone's own sqlite. */
class HistoryDaysDeviceTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val newYork = ZoneId.of("America/New_York")
    private val start = LocalDate.of(2026, 3, 20).atStartOfDay(kyiv).toInstant().toEpochMilli()

    private fun open(name: String): Storage.Parts = Storage.Parts(Database.open(newFile(name), AppSchema.schema)) { 0L }

    /**
     * Tests over [days] days from [start], one session after another, some running past midnight,
     * several passages and a daylight-saving change, each test with one or two tries.
     */
    private fun history(random: Random, days: Int, from: Int = 0): List<HistoryEntry> = buildList {
        for (day in from until from + days) {
            repeat(random.nextInt(0, 3)) { session ->
                var at = start + day * 86_400_000L + 20 * 3_600_000L + session * 100 * 60_000L + random.nextLong(10 * 60_000L)
                val sessionId = "s$day-$session"
                repeat(random.nextInt(1, 8)) { test ->
                    val tries = (0 until random.nextInt(1, 3)).map {
                        val begin = at
                        at += random.nextLong(5_000, 400_000)
                        TestTry(begin, at)
                    }
                    add(HistoryEntry("h$day-$session-$test", at, sessionId, "p${random.nextInt(5)}", TestLevel.L10, tries, TestQuestion(), random.nextInt(2)))
                }
            }
        }
    }

    private fun Storage.Parts.allDays(zone: ZoneId) = history.days(zone, testsFrom = LocalDate.MIN)

    @Test
    fun theStoredTotalsAreThoseCountedFromEveryEntry() {
        val parts = open("days-counted")
        history(Random(1), 60).forEach(parts.history::append)
        assertEquals(HistoryDays.of(parts.history.all(), kyiv), parts.allDays(kyiv))
    }

    @Test
    fun testsAddedAfterTheTotalsWereCountedAreCountedIn() {
        val parts = open("days-appended")
        val random = Random(2)
        history(random, 30).forEach(parts.history::append)
        parts.allDays(kyiv)
        history(random, 30, from = 30).forEach(parts.history::append)
        assertEquals(HistoryDays.of(parts.history.all(), kyiv), parts.allDays(kyiv))
    }

    @Test
    fun anotherTimeZoneCountsTheDaysAnew() {
        val parts = open("days-zone")
        val random = Random(3)
        history(random, 40).forEach(parts.history::append)
        parts.allDays(kyiv)
        assertEquals(HistoryDays.of(parts.history.all(), newYork), parts.allDays(newYork))
        history(random, 10, from = 40).forEach(parts.history::append)
        assertEquals(HistoryDays.of(parts.history.all(), kyiv), parts.allDays(kyiv))
    }

    @Test
    fun onlyTheTestsOfTheDaysAskedForAreRead() {
        val parts = open("days-window")
        history(Random(4), 20).forEach(parts.history::append)
        val from = LocalDate.of(2026, 4, 1)
        val counted = HistoryDays.of(parts.history.all(), kyiv)
        val read = parts.history.days(kyiv, testsFrom = from)
        assertEquals(counted.copy(testsFrom = from, tests = counted.tests.filterKeys { !it.isBefore(from) }), read)
        assertEquals(counted.copy(testsFrom = null, tests = emptyMap()), parts.history.days(kyiv, testsFrom = null))
    }

    @Test
    fun anEntryRefusedAsATwiceAddedOneAddsNothingToTheTotals() {
        val parts = open("days-twice")
        val entries = history(Random(5), 5)
        entries.forEach(parts.history::append)
        val before = parts.allDays(kyiv)
        assertThrows(Exception::class.java) { parts.history.append(entries.first()) }
        assertEquals(before, parts.allDays(kyiv))
    }

    @Test
    fun eachPassagesLatestSessionIsReadWhole() {
        val parts = open("days-latest")
        val entries = history(Random(6), 30)
        entries.forEach(parts.history::append)
        val expected = entries.sortedBy { it.createdAt }.groupBy { it.passageId }.mapValues { (_, tests) ->
            tests.filter { it.sessionId == tests.maxBy { test -> test.createdAt }.sessionId }
        }
        assertEquals(expected, parts.history.latestSessions(listOf("p0", "p1", "p2", "p3", "p4", "unknown")))
    }

    @Test
    fun aLatestSessionWithManyTestsOfAPassageIsReadWhole() {
        val parts = open("days-latest-long")
        val test = { id: String, at: Long, session: String ->
            HistoryEntry(id, at, session, "p", TestLevel.L10, listOf(TestTry(at - 1_000, at)), TestQuestion(), 0)
        }
        val earlier = (1..20).map { test("e$it", start + it * 10_000L, "s1") }
        val latest = (1..40).map { test("l$it", start + 1_000_000L + it * 10_000L, "s2") }
        (earlier + latest).forEach(parts.history::append)
        assertEquals(mapOf("p" to latest), parts.history.latestSessions(listOf("p")))
    }

    @Test
    fun anOlderEntryAddedLaterLeavesTheLatestSessionAndTheLastTrainedTime() {
        val parts = open("days-latest-shuffled")
        val entries = history(Random(8), 30)
        entries.shuffled(Random(9)).forEach(parts.history::append)
        val sorted = entries.sortedBy { it.createdAt }
        val expected = sorted.groupBy { it.passageId }.mapValues { (_, tests) ->
            tests.filter { it.sessionId == tests.maxBy { test -> test.createdAt }.sessionId }
        }
        assertEquals(expected, parts.history.latestSessions(listOf("p0", "p1", "p2", "p3", "p4")))
        assertEquals(sorted.groupBy { it.passageId }.mapValues { (_, tests) -> tests.maxOf { it.createdAt } }, parts.history.lastTrainedAt())
    }

    @Test
    fun ofTestsMadeAtTheSameTimeTheOneAddedLastIsTheNewest() {
        val parts = open("days-latest-same-time")
        val at = start + 60_000L
        parts.history.append(HistoryEntry("a", at, "s1", "p", TestLevel.L10, listOf(TestTry(at - 1_000, at)), TestQuestion(), 0))
        val later = HistoryEntry("b", at, "s2", "p", TestLevel.L10, listOf(TestTry(at - 1_000, at)), TestQuestion(), 0)
        parts.history.append(later)
        assertEquals(mapOf("p" to listOf(later)), parts.history.latestSessions(listOf("p")))
    }

    @Test
    fun theEntriesSinceATimeAreTheLatestOnes() {
        val parts = open("days-since")
        val entries = history(Random(7), 20)
        entries.forEach(parts.history::append)
        val from = entries[entries.size / 2].createdAt
        assertEquals(entries.sortedBy { it.createdAt }.filter { it.createdAt >= from }, parts.history.since(from))
    }
}
