package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestTry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** How long before midnight a training still counts for the day it began on, as a whole. */
internal const val LATE_START_MS = 5 * 60_000L

/**
 * How long after its start a late training keeps the day it began on. A training left open and
 * gone on with later than that counts for the day it went on.
 */
internal const val LATE_TRAINING_MS = 3 * 3_600_000L

/**
 * The calendar day, in the person's own time zone [zone], a test finished at [finishedAt] counts
 * for: the day it finished on, or the day before when its training began in the last
 * [LATE_START_MS] of that day, for [LATE_TRAINING_MS] from its start. [sessionStart] gives when the
 * training began; it is asked only for a test finished soon after midnight. Days are dates, never
 * spans of milliseconds: a day around a daylight-saving change lasts 23 or 25 hours, and a test
 * late in the evening counts for that evening wherever the phone is.
 */
internal fun testDay(finishedAt: Long, zone: ZoneId, sessionStart: () -> Long): LocalDate {
    val day = dateOf(finishedAt, zone)
    if (finishedAt - startOf(day, zone) >= LATE_TRAINING_MS) return day
    val start = sessionStart()
    if (finishedAt - start >= LATE_TRAINING_MS) return day
    return lateDay(start, zone) ?: day
}

/** The day a training begun at [start] counts for as a whole; null when it did not begin just before midnight. */
internal fun lateDay(start: Long, zone: ZoneId): LocalDate? =
    dateOf(start, zone).takeIf { startOf(it.plusDays(1), zone) - start <= LATE_START_MS }

/** When a test with [tries], stored at [createdAt], began. */
internal fun startedAt(tries: List<TestTry>, createdAt: Long): Long = tries.firstOrNull()?.startedAt ?: createdAt

/** When a test with [tries], stored at [createdAt], finished: its last try's end. */
internal fun finishedAt(tries: List<TestTry>, createdAt: Long): Long = tries.lastOrNull()?.finishedAt ?: createdAt

internal fun HistoryEntry.startedAt(): Long = startedAt(tries, createdAt)

internal fun HistoryEntry.finishedAt(): Long = finishedAt(tries, createdAt)

/**
 * When the training of the tests [session] began: the earliest first try among them. A missed test
 * comes back later in its training, so the first one finished is not always the first one asked.
 */
internal fun sessionStart(session: List<HistoryEntry>): Long = session.minOf { it.startedAt() }

/** The days tests count for in [zone], by [testDay]; [sessionOf] gives every test of a session. */
internal class TestDays(private val zone: ZoneId, private val sessionOf: (String) -> List<HistoryEntry>) {
    private val starts = HashMap<String, Long>()

    fun of(test: HistoryEntry): LocalDate =
        testDay(test.finishedAt(), zone) { starts.getOrPut(test.sessionId) { sessionStart(sessionOf(test.sessionId)) } }

    companion object {
        /** The days of the tests [history], which holds every test of each of its sessions. */
        fun within(history: List<HistoryEntry>, zone: ZoneId): TestDays {
            val sessions = history.groupBy { it.sessionId }
            return TestDays(zone) { sessions.getValue(it) }
        }
    }
}

internal fun dateOf(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

/** The moment [day] begins in [zone]. */
internal fun startOf(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()
