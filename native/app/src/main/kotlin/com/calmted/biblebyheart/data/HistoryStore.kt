package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.stats.testDay
import com.calmted.biblebyheart.stats.timeMs
import java.time.LocalDate
import java.time.ZoneId
import java.util.TreeMap

/**
 * The history of finished tests. Entries are only appended: sqlite refuses changing or
 * deleting one. Beside the entries it keeps each day's totals, counted in one time zone, so a
 * screen that counts days reads a row a day instead of every entry, and each passage's newest
 * entry's session and time, so a screen asking when a passage was last trained or what its last
 * session was reads a row a passage. Disk work: run it on the
 * [TaskExecutor], through [Storage].
 */
class HistoryStore internal constructor(private val db: SQLiteDatabase, private val device: DeviceStore) {
    /**
     * Adds [entry] and counts it into its day's totals. An entry with the same id already stored
     * is refused with an exception, and nothing of it is kept.
     */
    fun append(entry: HistoryEntry) = db.inTransaction {
        val values = ContentValues().apply {
            put("id", entry.id)
            put("created_at", entry.createdAt)
            put("session_id", entry.sessionId)
            put("passage_id", entry.passageId)
            put("level", entry.level.code)
            put("tries", HistoryJson.tries(entry.tries))
            put("question", HistoryJson.question(entry.question))
            put("error_count", entry.errorCount)
            put("error_kinds", HistoryJson.errorKinds(entry.errorKinds))
            put("wrong_addresses", HistoryJson.addresses(entry.wrongAddresses))
            put("wrong_passage_ids", HistoryJson.ids(entry.wrongPassageIds))
            put("wrong_words", HistoryJson.wrongWords(entry.wrongWords))
        }
        db.insertOrThrow("history", null, values)
        // Totals not counted yet, or counted in a zone this phone cannot name, are counted anew when read.
        val zone = device.historyDaysZone()?.let { runCatching { ZoneId.of(it) }.getOrNull() }
        if (zone != null) {
            val day = testDay(entry.tries, entry.createdAt, zone).toEpochDay()
            db.execSQL(
                "UPDATE history_days SET tests = tests + 1, time_ms = time_ms + ? WHERE day = ? AND passage_id = ?",
                arrayOf<Any>(timeMs(entry.tries), day, entry.passageId),
            )
            db.execSQL(
                "INSERT OR IGNORE INTO history_days (day, passage_id, tests, time_ms) VALUES (?, ?, 1, ?)",
                arrayOf<Any>(day, entry.passageId, timeMs(entry.tries)),
            )
            db.execSQL("INSERT OR IGNORE INTO history_day_sessions (day, session_id) VALUES (?, ?)", arrayOf<Any>(day, entry.sessionId))
        }
        // An entry made at the same time as the newest one was added after it, so it is newer.
        db.execSQL(
            "UPDATE history_latest SET session_id = ?, created_at = ? WHERE passage_id = ? AND created_at <= ?",
            arrayOf<Any>(entry.sessionId, entry.createdAt, entry.passageId, entry.createdAt),
        )
        db.execSQL(
            "INSERT OR IGNORE INTO history_latest (passage_id, session_id, created_at) VALUES (?, ?, ?)",
            arrayOf<Any>(entry.passageId, entry.sessionId, entry.createdAt),
        )
    }

    /** Every entry, oldest first; entries made in the same millisecond in the order added. */
    fun all(): List<HistoryEntry> = entries("SELECT * FROM history ORDER BY created_at, rowid")

    /** The entries made at [from] or later, in the order of [all]. */
    fun since(from: Long): List<HistoryEntry> =
        entries("SELECT * FROM history WHERE created_at >= ? ORDER BY created_at, rowid", from.toString())

    /** The entries made from [from] up to, not including, [until], in the order of [all]. */
    fun between(from: Long, until: Long): List<HistoryEntry> = entries(
        "SELECT * FROM history WHERE created_at >= ? AND created_at < ? ORDER BY created_at, rowid",
        from.toString(),
        until.toString(),
    )

    /** The entries of [passageId], in the order of [all]. */
    fun ofPassage(passageId: String): List<HistoryEntry> =
        entries("SELECT * FROM history WHERE passage_id = ? ORDER BY created_at, rowid", passageId)

    /** The entries of the session [sessionId], in the order of [all]. */
    fun session(sessionId: String): List<HistoryEntry> =
        entries("SELECT * FROM history WHERE session_id = ? ORDER BY created_at, rowid", sessionId)

    /** Whether [passageId] has an entry of a session other than [sessionId] made from [from] to [until], both included. */
    fun testedInOtherSession(passageId: String, sessionId: String, from: Long, until: Long): Boolean = db.rawQuery(
        "SELECT EXISTS (SELECT 1 FROM history WHERE passage_id = ? AND created_at BETWEEN ? AND ? AND session_id <> ?)",
        arrayOf(passageId, from.toString(), until.toString(), sessionId),
    ).use { cursor -> cursor.moveToFirst() && cursor.getInt(0) == 1 }

    /** The entries of [passageIds] in which a wrong word or a wrong address was given, in the order of [all]. */
    fun withWrongAnswers(passageIds: Collection<String>): List<HistoryEntry> =
        passageIds.distinct().chunked(IDS_AT_ONCE).flatMap { ids ->
            entries(
                "SELECT * FROM history WHERE passage_id IN (${ids.joinToString { "?" }}) AND (wrong_words <> ? OR wrong_addresses <> ?) " +
                    "ORDER BY created_at, rowid",
                *ids.toTypedArray(),
                HistoryJson.wrongWords(emptyList()),
                HistoryJson.addresses(emptyList()),
            )
        }.sortedBy { it.createdAt }

    /** When each passage with any history was last trained: the time of its latest entry, by passage id. */
    fun lastTrainedAt(): Map<String, Long> =
        db.rawQuery("SELECT passage_id, created_at FROM history_latest", null).use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getLong(1)) }
        }

    /**
     * How many of each passage's [recent] latest entries have any error, by passage id; a passage
     * none of whose latest entries has one is left out.
     */
    fun recentSlips(recent: Int): Map<String, Int> =
        // A passage at a time: its latest entries are read by rowid off its index, never its whole history.
        db.rawQuery(
            "SELECT l.passage_id, (SELECT COUNT(*) FROM history h WHERE h.error_count > 0 AND h.rowid IN " +
                "(SELECT rowid FROM history WHERE passage_id = l.passage_id ORDER BY created_at DESC, rowid DESC LIMIT $recent)) " +
                "FROM history_latest l",
            null,
        ).use { cursor ->
            buildMap { while (cursor.moveToNext()) cursor.getInt(1).takeIf { it > 0 }?.let { put(cursor.getString(0), it) } }
        }

    /**
     * When each test of [passageIds] was made and whether it slipped, oldest first, by passage id;
     * a passage with no history is left out. Only two small columns are read, never a test's tries.
     */
    fun outcomes(passageIds: Collection<String>): Map<String, List<TestOutcome>> {
        val byPassage = HashMap<String, MutableList<TestOutcome>>()
        for (ids in passageIds.distinct().chunked(IDS_AT_ONCE)) {
            db.rawQuery(
                "SELECT passage_id, created_at, error_count > 0 FROM history WHERE passage_id IN (${ids.joinToString { "?" }}) " +
                    "ORDER BY created_at, rowid",
                ids.toTypedArray(),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    byPassage.getOrPut(cursor.getString(0)) { ArrayList() } += TestOutcome(cursor.getLong(1), cursor.getInt(2) == 1)
                }
            }
        }
        return byPassage
    }

    /**
     * The newest entries of [passageId], newest first, down to and with the first for which
     * [last] is true; every one of them when none is.
     */
    fun newestUntil(passageId: String, last: (HistoryEntry) -> Boolean): List<HistoryEntry> {
        val newestFirst = ArrayList<HistoryEntry>()
        // Read a page at a time: a cursor copies every row its query gives before the first is read.
        var page = 0
        var more = true
        while (more) {
            more = db.rawQuery(
                "SELECT * FROM history WHERE passage_id = ? ORDER BY created_at DESC, rowid DESC LIMIT $NEWEST_PAGE OFFSET ${page * NEWEST_PAGE}",
                arrayOf(passageId),
            ).use { cursor ->
                var rows = 0
                while (cursor.moveToNext()) {
                    val entry = read(cursor)
                    newestFirst += entry
                    rows++
                    if (last(entry)) return@use false
                }
                rows == NEWEST_PAGE
            }
            page++
        }
        return newestFirst
    }

    /**
     * The entries of each of [passageIds] in the session it was last trained in, oldest first, by
     * passage id; a passage with no history is left out. The session is that of the passage's
     * newest entry.
     */
    fun latestSessions(passageIds: Collection<String>): Map<String, List<HistoryEntry>> =
        passageIds.distinct().chunked(IDS_AT_ONCE).flatMap { ids ->
            // The unary plus keeps sqlite on the session index: a passage's index reads its every entry.
            entries(
                "SELECT h.* FROM history_latest l JOIN history h ON h.session_id = l.session_id AND +h.passage_id = l.passage_id " +
                    "WHERE l.passage_id IN (${ids.joinToString { "?" }}) ORDER BY h.created_at, h.rowid",
                *ids.toTypedArray(),
            )
        }.groupBy { it.passageId }

    /**
     * The days trained in [zone], with each passage's tests on the days from [testsFrom] on (on
     * none when null). Totals counted in another zone are first counted anew from every entry.
     */
    fun days(zone: ZoneId, testsFrom: LocalDate?): HistoryDays {
        if (device.historyDaysZone() != zone.id) recount(zone)
        val time = TreeMap<LocalDate, Long>()
        val testCounts = HashMap<LocalDate, Int>()
        db.rawQuery("SELECT day, SUM(time_ms), SUM(tests) FROM history_days GROUP BY day", null).use { cursor ->
            while (cursor.moveToNext()) {
                val day = LocalDate.ofEpochDay(cursor.getLong(0))
                time[day] = cursor.getLong(1)
                testCounts[day] = cursor.getInt(2)
            }
        }
        val sessionsByDay = HashMap<LocalDate, Int>()
        db.rawQuery("SELECT day, COUNT(*) FROM history_day_sessions GROUP BY day", null).use { cursor ->
            while (cursor.moveToNext()) sessionsByDay[LocalDate.ofEpochDay(cursor.getLong(0))] = cursor.getInt(1)
        }
        val sessions = db.rawQuery("SELECT COUNT(DISTINCT session_id) FROM history_day_sessions", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        val tests = HashMap<LocalDate, MutableMap<String, Int>>()
        if (testsFrom != null) {
            db.rawQuery(
                "SELECT day, passage_id, tests FROM history_days WHERE day >= ?",
                arrayOf(testsFrom.toEpochDay().toString()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    tests.getOrPut(LocalDate.ofEpochDay(cursor.getLong(0))) { HashMap() }[cursor.getString(1)] = cursor.getInt(2)
                }
            }
        }
        return HistoryDays(time, testCounts, sessionsByDay, sessions, testsFrom, tests)
    }

    /** Counts every entry's day in [zone] anew, all or nothing, and keeps [zone] as the zone of the totals. */
    private fun recount(zone: ZoneId) = db.inTransaction {
        // Per day and passage: the tests and their time.
        val totals = HashMap<Pair<Long, String>, LongArray>()
        val sessions = HashSet<Pair<Long, String>>()
        db.rawQuery("SELECT passage_id, session_id, created_at, tries FROM history", null).use { cursor ->
            while (cursor.moveToNext()) {
                val tries = HistoryJson.tries(cursor.getString(3))
                val day = testDay(tries, cursor.getLong(2), zone).toEpochDay()
                val total = totals.getOrPut(day to cursor.getString(0)) { LongArray(2) }
                total[0]++
                total[1] += timeMs(tries)
                sessions += day to cursor.getString(1)
            }
        }
        db.delete("history_days", null, null)
        db.delete("history_day_sessions", null, null)
        db.compileStatement("INSERT INTO history_days (day, passage_id, tests, time_ms) VALUES (?, ?, ?, ?)").use { insert ->
            for ((key, total) in totals) {
                insert.bindLong(1, key.first)
                insert.bindString(2, key.second)
                insert.bindLong(3, total[0])
                insert.bindLong(4, total[1])
                insert.executeInsert()
            }
        }
        db.compileStatement("INSERT INTO history_day_sessions (day, session_id) VALUES (?, ?)").use { insert ->
            for ((day, session) in sessions) {
                insert.bindLong(1, day)
                insert.bindString(2, session)
                insert.executeInsert()
            }
        }
        device.setHistoryDaysZone(zone.id)
    }

    private fun entries(sql: String, vararg args: String): List<HistoryEntry> =
        db.rawQuery(sql, args).use { cursor -> buildList { while (cursor.moveToNext()) add(read(cursor)) } }

    private fun read(row: Cursor): HistoryEntry {
        val id = row.string("id")
        return HistoryEntry(
            id = id,
            createdAt = row.long("created_at"),
            sessionId = row.string("session_id"),
            passageId = row.string("passage_id"),
            level = stored(TestLevel.of(row.int("level")), "test level of history entry $id"),
            tries = HistoryJson.tries(row.string("tries")),
            question = HistoryJson.question(row.string("question")),
            errorCount = row.int("error_count"),
            errorKinds = HistoryJson.errorKinds(row.string("error_kinds")),
            wrongAddresses = HistoryJson.addresses(row.string("wrong_addresses")),
            wrongPassageIds = HistoryJson.ids(row.string("wrong_passage_ids")),
            wrongWords = HistoryJson.wrongWords(row.string("wrong_words")),
        )
    }

    private companion object {
        /** The entries [newestUntil] reads at once; a session rarely trains a passage more often. */
        const val NEWEST_PAGE = 16

        /** The most passage ids one query names, well under sqlite's limit of query arguments. */
        const val IDS_AT_ONCE = 500
    }
}
