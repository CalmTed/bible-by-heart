package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.stats.dateOf
import com.calmted.biblebyheart.stats.finishedAt
import com.calmted.biblebyheart.stats.lateDay
import com.calmted.biblebyheart.stats.sessionStart
import com.calmted.biblebyheart.stats.startedAt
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
 *
 * What it reads counts every test in the passage it counts in ([PassageHomes]): a passage a sync
 * joined into its twin brings its tests there. The tests themselves are never changed; only
 * [except], which hands them to a sync, gives them as stored.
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
        // Totals not counted yet, or counted in a zone this phone cannot name, are counted anew when read.
        val zone = device.historyDaysZone()?.let { runCatching { ZoneId.of(it) }.getOrNull() }
        val earlier = if (zone != null) session(entry.sessionId) else emptyList()
        db.insertOrThrow("history", null, values)
        if (zone != null && movesEarlierTests(entry, earlier, zone)) {
            device.forgetHistoryDaysZone()
        } else if (zone != null) {
            val finishedAt = entry.finishedAt()
            val testDay = testDay(finishedAt, zone) { sessionStart(earlier + entry) }
            val day = testDay.toEpochDay()
            db.execSQL(
                "UPDATE history_days SET tests = tests + 1, time_ms = time_ms + ? WHERE day = ? AND passage_id = ?",
                arrayOf<Any>(timeMs(entry.tries), day, entry.passageId),
            )
            db.execSQL(
                "INSERT OR IGNORE INTO history_days (day, passage_id, tests, time_ms) VALUES (?, ?, 1, ?)",
                arrayOf<Any>(day, entry.passageId, timeMs(entry.tries)),
            )
            db.execSQL("INSERT OR IGNORE INTO history_day_sessions (day, session_id) VALUES (?, ?)", arrayOf<Any>(day, entry.sessionId))
            if (testDay != dateOf(finishedAt, zone)) {
                db.execSQL(
                    "UPDATE history_day_sessions SET late_until = max(ifnull(late_until, ?), ?) WHERE day = ? AND session_id = ?",
                    arrayOf<Any>(finishedAt, finishedAt, day, entry.sessionId),
                )
            }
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

    /**
     * Whether [entry], a test of the session of the tests [earlier], can change the days they count
     * for in [zone]: it began before them all, and by one start or the other the training began just
     * before midnight.
     */
    private fun movesEarlierTests(entry: HistoryEntry, earlier: List<HistoryEntry>, zone: ZoneId): Boolean {
        if (earlier.isEmpty()) return false
        val before = sessionStart(earlier)
        val after = entry.startedAt()
        return after < before && (lateDay(before, zone) != null || lateDay(after, zone) != null)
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
    fun ofPassage(passageId: String): List<HistoryEntry> {
        val ids = homes().members(listOf(passageId))
        return entries("SELECT * FROM history WHERE passage_id IN (${ids.joinToString { "?" }}) ORDER BY created_at, rowid", *ids.toTypedArray())
    }

    /** The id of every entry. */
    fun ids(): List<String> = db.rawQuery("SELECT id FROM history", null).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }

    /** Those of [ids] an entry has. */
    fun storedOf(ids: Collection<String>): Set<String> = ids.chunked(IDS_AT_ONCE).flatMapTo(HashSet()) { chunk ->
        db.rawQuery("SELECT id FROM history WHERE id IN (${chunk.joinToString { "?" }})", chunk.toTypedArray()).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
    }

    /** The entries whose id is not in [known], in the order of [all]. */
    fun except(known: Set<String>): List<HistoryEntry> {
        val wanted = ids().filter { it !in known }
        return wanted.chunked(IDS_AT_ONCE).flatMap { ids ->
            entries("SELECT * FROM history WHERE id IN (${ids.joinToString { "?" }}) ORDER BY created_at, rowid", *ids.toTypedArray(), homes = null)
        }.sortedWith(compareBy { it.createdAt })
    }

    /** The entries of the session [sessionId], in the order of [all]. */
    fun session(sessionId: String): List<HistoryEntry> =
        entries("SELECT * FROM history WHERE session_id = ? ORDER BY created_at, rowid", sessionId)

    /** Whether [passageId] has an entry of a session other than [sessionId] made from [from] to [until], both included. */
    fun testedInOtherSession(passageId: String, sessionId: String, from: Long, until: Long): Boolean {
        val ids = homes().members(listOf(passageId))
        return db.rawQuery(
            "SELECT EXISTS (SELECT 1 FROM history WHERE passage_id IN (${ids.joinToString { "?" }}) AND created_at BETWEEN ? AND ? AND session_id <> ?)",
            (ids + listOf(from.toString(), until.toString(), sessionId)).toTypedArray(),
        ).use { cursor -> cursor.moveToFirst() && cursor.getInt(0) == 1 }
    }

    /** The entries of [passageIds] in which a wrong word or a wrong address was given, in the order of [all]. */
    fun withWrongAnswers(passageIds: Collection<String>): List<HistoryEntry> {
        val homes = homes()
        return homes.members(passageIds).chunked(IDS_AT_ONCE).flatMap { ids ->
            entries(
                "SELECT * FROM history WHERE passage_id IN (${ids.joinToString { "?" }}) AND (wrong_words <> ? OR wrong_addresses <> ?) " +
                    "ORDER BY created_at, rowid",
                *ids.toTypedArray(),
                HistoryJson.wrongWords(emptyList()),
                HistoryJson.addresses(emptyList()),
                homes = homes,
            )
        }.sortedBy { it.createdAt }
    }

    /** When each passage with any history was last trained, by its latest entry, the day in [zone]; by passage id. */
    fun lastTrained(zone: ZoneId): Map<String, LastTrained> {
        val dayOf = dayBySession(zone)
        val homes = homes()
        return db.rawQuery("SELECT passage_id, created_at, session_id FROM history_latest", null).use { cursor ->
            val latest = HashMap<String, Pair<Long, String>>()
            while (cursor.moveToNext()) {
                val home = homes.of(cursor.getString(0))
                val at = cursor.getLong(1)
                if ((latest[home]?.first ?: Long.MIN_VALUE) < at) latest[home] = at to cursor.getString(2)
            }
            latest.mapValues { (_, last) -> LastTrained(last.first, dayOf(last.first, last.second)) }
        }
    }

    /** The day in [zone] an entry made at a time in a session counts for; a session is read once, only where its start matters. */
    private fun dayBySession(zone: ZoneId): (Long, String) -> LocalDate {
        val starts = HashMap<String, Long>()
        return { at, sessionId -> testDay(at, zone) { starts.getOrPut(sessionId) { sessionStart(session(sessionId)) } } }
    }

    /**
     * How many of each passage's [recent] latest entries have any error, by passage id; a passage
     * none of whose latest entries has one is left out.
     */
    fun recentSlips(recent: Int): Map<String, Int> {
        // A passage at a time: its latest entries are read by rowid off its index, never its whole history.
        val slips = db.rawQuery(
            "SELECT l.passage_id, (SELECT COUNT(*) FROM history h WHERE h.error_count > 0 AND h.rowid IN " +
                "(SELECT rowid FROM history WHERE passage_id = l.passage_id ORDER BY created_at DESC, rowid DESC LIMIT $recent)) " +
                "FROM history_latest l",
            null,
        ).use { cursor ->
            buildMap { while (cursor.moveToNext()) cursor.getInt(1).takeIf { it > 0 }?.let { put(cursor.getString(0), it) } }
        }.toMutableMap()
        // A passage joined with its twins: the latest entries of them all together.
        for ((home, ids) in homes().groups()) {
            ids.forEach(slips::remove)
            db.rawQuery(
                "SELECT COUNT(*) FROM (SELECT error_count FROM history WHERE passage_id IN (${ids.joinToString { "?" }}) " +
                    "ORDER BY created_at DESC, rowid DESC LIMIT $recent) WHERE error_count > 0",
                ids.toTypedArray(),
            ).use { cursor -> if (cursor.moveToFirst() && cursor.getInt(0) > 0) slips[home] = cursor.getInt(0) }
        }
        return slips
    }

    /**
     * When each test of [passageIds] was made, its day in [zone] and whether it slipped, oldest
     * first, by passage id; a passage with no history is left out. Only small columns are read, a
     * test's tries only soon after midnight, where its session's start matters.
     */
    fun outcomes(passageIds: Collection<String>, zone: ZoneId): Map<String, List<TestOutcome>> {
        val dayOf = dayBySession(zone)
        val homes = homes()
        val byPassage = HashMap<String, MutableList<TestOutcome>>()
        for (ids in homes.members(passageIds).chunked(IDS_AT_ONCE)) {
            db.rawQuery(
                "SELECT passage_id, created_at, error_count > 0, session_id FROM history WHERE passage_id IN (${ids.joinToString { "?" }}) " +
                    "ORDER BY created_at, rowid",
                ids.toTypedArray(),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val at = cursor.getLong(1)
                    byPassage.getOrPut(homes.of(cursor.getString(0))) { ArrayList() } +=
                        TestOutcome(at, dayOf(at, cursor.getString(3)), cursor.getInt(2) == 1)
                }
            }
        }
        // Twins in two chunks come in two runs: each list is put in time order again (a stable sort).
        byPassage.values.forEach { outcomes -> outcomes.sortBy { it.at } }
        return byPassage
    }

    /**
     * The newest entries of [passageId], newest first, down to and with the first for which
     * [last] is true; every one of them when none is.
     */
    fun newestUntil(passageId: String, last: (HistoryEntry) -> Boolean): List<HistoryEntry> {
        val homes = homes()
        val ids = homes.members(listOf(passageId))
        val newestFirst = ArrayList<HistoryEntry>()
        // Read a page at a time: a cursor copies every row its query gives before the first is read.
        var page = 0
        var more = true
        while (more) {
            more = db.rawQuery(
                "SELECT * FROM history WHERE passage_id IN (${ids.joinToString { "?" }}) " +
                    "ORDER BY created_at DESC, rowid DESC LIMIT $NEWEST_PAGE OFFSET ${page * NEWEST_PAGE}",
                ids.toTypedArray(),
            ).use { cursor ->
                var rows = 0
                while (cursor.moveToNext()) {
                    val entry = read(cursor, homes)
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
    fun latestSessions(passageIds: Collection<String>): Map<String, List<HistoryEntry>> {
        val homes = homes()
        val groups = homes.groups()
        val (joined, alone) = passageIds.distinct().partition { it in groups }
        val sessions = alone.chunked(IDS_AT_ONCE).flatMap { ids ->
            // The unary plus keeps sqlite on the session index: a passage's index reads its every entry.
            entries(
                "SELECT h.* FROM history_latest l JOIN history h ON h.session_id = l.session_id AND +h.passage_id = l.passage_id " +
                    "WHERE l.passage_id IN (${ids.joinToString { "?" }}) ORDER BY h.created_at, h.rowid",
                *ids.toTypedArray(),
                homes = homes,
            )
        }.groupBy { it.passageId }.toMutableMap()
        // A passage joined with its twins: the session of the newest entry of them all.
        for (home in joined) {
            val ids = groups.getValue(home)
            val marks = ids.joinToString { "?" }
            val session = db.rawQuery(
                "SELECT session_id FROM history_latest WHERE passage_id IN ($marks) ORDER BY created_at DESC LIMIT 1",
                ids.toTypedArray(),
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } ?: continue
            sessions[home] = entries(
                "SELECT * FROM history WHERE session_id = ? AND passage_id IN ($marks) ORDER BY created_at, rowid",
                session,
                *ids.toTypedArray(),
                homes = homes,
            )
        }
        return sessions
    }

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
        val lateUntil = HashMap<LocalDate, Long>()
        db.rawQuery("SELECT day, COUNT(*), MAX(late_until) FROM history_day_sessions GROUP BY day", null).use { cursor ->
            while (cursor.moveToNext()) {
                val day = LocalDate.ofEpochDay(cursor.getLong(0))
                sessionsByDay[day] = cursor.getInt(1)
                if (!cursor.isNull(2)) lateUntil[day] = cursor.getLong(2)
            }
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
                val homes = homes()
                while (cursor.moveToNext()) {
                    tests.getOrPut(LocalDate.ofEpochDay(cursor.getLong(0))) { HashMap() }.merge(homes.of(cursor.getString(1)), cursor.getInt(2), Int::plus)
                }
            }
        }
        return HistoryDays(time, testCounts, sessionsByDay, sessions, testsFrom, tests, lateUntil)
    }

    /** Counts every entry's day in [zone] anew, all or nothing, and keeps [zone] as the zone of the totals. */
    private fun recount(zone: ZoneId) = db.inTransaction {
        val tests = ArrayList<CountedTest>()
        val starts = HashMap<String, Long>()
        db.rawQuery("SELECT passage_id, session_id, created_at, tries FROM history", null).use { cursor ->
            while (cursor.moveToNext()) {
                val tries = HistoryJson.tries(cursor.getString(3))
                val sessionId = cursor.getString(1)
                starts.merge(sessionId, startedAt(tries, cursor.getLong(2)), ::minOf)
                tests += CountedTest(cursor.getString(0), sessionId, finishedAt(tries, cursor.getLong(2)), timeMs(tries))
            }
        }
        // Per day and passage: the tests and their time.
        val totals = HashMap<Pair<Long, String>, LongArray>()
        // Per day and session: when its last test of that day past midnight finished, null for none.
        val sessions = HashMap<Pair<Long, String>, Long?>()
        for (test in tests) {
            val testDay = testDay(test.finishedAt, zone) { starts.getValue(test.sessionId) }
            val day = testDay.toEpochDay()
            val total = totals.getOrPut(day to test.passageId) { LongArray(2) }
            total[0]++
            total[1] += test.timeMs
            val late = test.finishedAt.takeIf { testDay != dateOf(it, zone) }
            sessions[day to test.sessionId] = listOfNotNull(sessions[day to test.sessionId], late).maxOrNull()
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
        db.compileStatement("INSERT INTO history_day_sessions (day, session_id, late_until) VALUES (?, ?, ?)").use { insert ->
            for ((key, lateUntil) in sessions) {
                insert.bindLong(1, key.first)
                insert.bindString(2, key.second)
                if (lateUntil != null) insert.bindLong(3, lateUntil) else insert.bindNull(3)
                insert.executeInsert()
            }
        }
        device.setHistoryDaysZone(zone.id)
    }

    /** Where each passage's tests count, read anew, as a sync may join passages between two reads. */
    private fun homes(): PassageHomes = PassageHomes.read(db)

    /** The entries [sql] selects, each counted in its passage's home of [homes]; as stored when null. */
    private fun entries(sql: String, vararg args: String, homes: PassageHomes? = homes()): List<HistoryEntry> =
        db.rawQuery(sql, args).use { cursor -> buildList { while (cursor.moveToNext()) add(read(cursor, homes)) } }

    private fun read(row: Cursor, homes: PassageHomes?): HistoryEntry {
        val entry = asStored(row)
        if (homes == null) return entry
        return entry.copy(passageId = homes.of(entry.passageId), wrongPassageIds = entry.wrongPassageIds.map(homes::of))
    }

    private fun asStored(row: Cursor): HistoryEntry {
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

    /** What [recount] keeps of an entry until every session's start is known. */
    private class CountedTest(val passageId: String, val sessionId: String, val finishedAt: Long, val timeMs: Long)

    private companion object {
        /** The entries [newestUntil] reads at once; a session rarely trains a passage more often. */
        const val NEWEST_PAGE = 16

        /** The most passage ids one query names, well under sqlite's limit of query arguments. */
        const val IDS_AT_ONCE = 500
    }
}
