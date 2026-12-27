package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.sync.SyncChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.Executor

/** Which days the phone still has to send, as it keeps them. */
class AnonymousStatisticsDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }

    private fun storage(name: String) = Storage(newFile(name), inline) { 1L }

    private fun at(day: Int, hour: Int = 12): Long = Instant.parse("2026-12-%02dT%02d:00:00Z".format(day, hour)).toEpochMilli()

    private fun Storage.Parts.test(at: Long) = history.append(
        HistoryEntry(
            id = "t$at", createdAt = at, sessionId = "s$at", passageId = "p", level = TestLevel.L10,
            tries = listOf(TestTry(at - 1, at)), question = TestQuestion(), errorCount = 0,
        ),
    )

    private fun Storage.Parts.due(now: Long) = AnonymousStatistics.take(this, now)?.days?.map { it.day.dayOfMonth }

    @Test
    fun offAtFirstNothingIsDue() = storage("statistics-off").runHere { parts ->
        parts.test(at(20))
        assertFalse(AnonymousStatistics.isOn(parts))
        assertNull(parts.due(at(22)))
    }

    @Test
    fun turnedOnADayGoesOnceWhenItIsOverAndNoDayBefore() = storage("statistics-on").runHere { parts ->
        for (day in 19..22) parts.test(at(day))
        AnonymousStatistics.turn(parts, true, at(20))
        assertNull("the day is not over", parts.due(at(20, 23)))
        assertEquals(listOf(20, 21), parts.due(at(22)))
        assertNull("sent already", parts.due(at(22, 23)))
        AnonymousStatistics.turn(parts, true, at(23))
        assertEquals("on already, so nothing is skipped", listOf(22), parts.due(at(23)))
        AnonymousStatistics.turn(parts, false, at(23))
        parts.test(at(23))
        assertNull(parts.due(at(24)))
    }

    @Test
    fun daysThatCouldNotGoWaitForTheNextTryUnlessTurnedOffMeanwhile() = storage("statistics-back").runHere { parts ->
        parts.test(at(20))
        AnonymousStatistics.turn(parts, true, at(20))
        val taken = requireNotNull(AnonymousStatistics.take(parts, at(21)))
        AnonymousStatistics.giveBack(parts, taken)
        assertEquals(listOf(20), parts.due(at(21)))
        AnonymousStatistics.turn(parts, false, at(21))
        AnonymousStatistics.giveBack(parts, taken)
        assertFalse(AnonymousStatistics.isOn(parts))
    }

    @Test
    fun noDayOfSyncIsSentAlsoOnceSyncIsOffAgain() = storage("statistics-sync").runHere { parts ->
        for (day in 20..23) parts.test(at(day))
        AnonymousStatistics.turn(parts, true, at(20))
        parts.device.setSyncChoice(SyncChoice.ON)
        assertNull(parts.due(at(22)))
        assertTrue("the answer stays for when sync is off", AnonymousStatistics.isOn(parts))
        parts.device.setSyncChoice(SyncChoice.NOT_NOW)
        assertNull("the account counts the day sync was on", parts.due(at(23)))
        assertEquals(listOf(23), parts.due(at(24)))
    }

    @Test
    fun aClockThatWasAheadStopsNothingOnceItIsRight() = storage("statistics-clock").runHere { parts ->
        parts.test(at(21))
        AnonymousStatistics.turn(parts, true, at(20) + 1_000L * 86_400_000)
        assertNull(parts.due(at(21)))
        assertEquals(listOf(21), parts.due(at(22)))
    }

    @Test
    fun aRestoredBackupKeepsThisPhonesAnswerNotItsOwn() {
        val said = newFile("statistics-backup-on")
        Storage(said, inline) { 1L }.runHere { AnonymousStatistics.turn(it, true, at(20)) }
        val quiet = storage("statistics-restore-off")
        quiet.runHere { }
        quiet.restore(said) { assertTrue(it.isSuccess) }
        assertFalse(quiet.runHere(AnonymousStatistics::isOn))

        val plain = newFile("statistics-backup-off")
        Storage(plain, inline) { 1L }.runHere { it.passages.isEmpty() }
        val telling = storage("statistics-restore-on")
        telling.runHere { AnonymousStatistics.turn(it, true, at(20)) }
        telling.restore(plain) { assertTrue(it.isSuccess) }
        assertEquals(LocalDate.of(2026, 12, 20), telling.runHere { it.device.statisticsFrom() })
    }
}
