package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase

/**
 * The app's own database. Every change to its tables is a [Migration] appended here, with a
 * device test that a database at the previous version keeps its records through it.
 *
 * One table per part of the state, so each part syncs on its own. Times are epoch
 * milliseconds; booleans are 0 or 1; lists of ids are joined by commas, which a random id never
 * holds. Rows of a part are never deleted, only marked `deleted`, and history rows are never
 * changed or deleted: sqlite itself refuses both.
 */
object AppSchema {
    private val parts = Migration(
        """
        CREATE TABLE settings (
            key TEXT PRIMARY KEY NOT NULL,
            value TEXT NOT NULL,
            updated_at INTEGER NOT NULL
        )
        """,
        """
        CREATE TABLE passages (
            id TEXT PRIMARY KEY NOT NULL,
            updated_at INTEGER NOT NULL,
            deleted INTEGER NOT NULL DEFAULT 0 CHECK (deleted IN (0, 1)),
            created_at INTEGER NOT NULL,
            translation_id TEXT,
            book INTEGER NOT NULL,
            start_chapter INTEGER NOT NULL,
            start_verse INTEGER NOT NULL,
            end_chapter INTEGER,
            end_verse INTEGER,
            text TEXT NOT NULL,
            tag_ids TEXT NOT NULL DEFAULT '',
            level INTEGER NOT NULL,
            max_level INTEGER NOT NULL,
            level_up_available INTEGER NOT NULL CHECK (level_up_available IN (0, 1)),
            level_1_reached_at INTEGER,
            level_2_reached_at INTEGER,
            level_3_reached_at INTEGER,
            level_4_reached_at INTEGER,
            level_5_reached_at INTEGER,
            repeat_every_days INTEGER,
            repeat_reminder_on INTEGER NOT NULL CHECK (repeat_reminder_on IN (0, 1)),
            collapsed INTEGER NOT NULL CHECK (collapsed IN (0, 1))
        )
        """,
        """
        CREATE TABLE tags (
            id TEXT PRIMARY KEY NOT NULL,
            updated_at INTEGER NOT NULL,
            deleted INTEGER NOT NULL DEFAULT 0 CHECK (deleted IN (0, 1)),
            name TEXT NOT NULL
        )
        """,
        """
        CREATE TABLE train_modes (
            id TEXT PRIMARY KEY NOT NULL,
            updated_at INTEGER NOT NULL,
            deleted INTEGER NOT NULL DEFAULT 0 CHECK (deleted IN (0, 1)),
            name TEXT NOT NULL,
            built_in INTEGER NOT NULL CHECK (built_in IN (0, 1)),
            enabled INTEGER NOT NULL CHECK (enabled IN (0, 1)),
            session_length INTEGER,
            translation_id TEXT,
            include_tag_ids TEXT NOT NULL DEFAULT '',
            exclude_tag_ids TEXT NOT NULL DEFAULT '',
            test_as_level INTEGER,
            passage_order TEXT NOT NULL
        )
        """,
        // The lists of a test (tries, question, errors) are one encoded text each: they are
        // written once and read whole; a query only tells an empty one from the others.
        """
        CREATE TABLE history (
            id TEXT PRIMARY KEY NOT NULL,
            created_at INTEGER NOT NULL,
            session_id TEXT NOT NULL,
            passage_id TEXT NOT NULL,
            level INTEGER NOT NULL,
            tries TEXT NOT NULL,
            question TEXT NOT NULL,
            error_count INTEGER NOT NULL,
            error_kinds TEXT NOT NULL,
            wrong_addresses TEXT NOT NULL,
            wrong_passage_ids TEXT NOT NULL,
            wrong_words TEXT NOT NULL
        )
        """,
        "CREATE INDEX history_passage ON history (passage_id, created_at)",
        "CREATE INDEX history_created ON history (created_at)",
        appendOnly("history"),
        neverDeleted("history"),
        neverDeleted("passages"),
        neverDeleted("tags"),
        neverDeleted("train_modes"),
    )

    /**
     * Translations the person named, as a part of their own, and the facts this device keeps
     * about its own copy, which never sync.
     */
    private val namedTranslationsAndDevice = Migration(
        """
        CREATE TABLE named_translations (
            id TEXT PRIMARY KEY NOT NULL,
            updated_at INTEGER NOT NULL,
            deleted INTEGER NOT NULL DEFAULT 0 CHECK (deleted IN (0, 1)),
            name TEXT NOT NULL,
            book_names TEXT NOT NULL
        )
        """,
        neverDeleted("named_translations"),
        """
        CREATE TABLE device (
            key TEXT PRIMARY KEY NOT NULL,
            value TEXT NOT NULL
        )
        """,
    )

    /**
     * Passage text fetched from the API, kept so the same passage is not fetched twice. Never
     * synced: any device can fetch it again. One row per translation and address; a single
     * verse has no end, and the unique index counts that as one address.
     */
    private val passageTexts = Migration(
        """
        CREATE TABLE passage_texts (
            translation_id TEXT NOT NULL,
            book INTEGER NOT NULL,
            start_chapter INTEGER NOT NULL,
            start_verse INTEGER NOT NULL,
            end_chapter INTEGER,
            end_verse INTEGER,
            text TEXT NOT NULL,
            fetched_at INTEGER NOT NULL
        )
        """,
        "CREATE UNIQUE INDEX passage_texts_address ON passage_texts " +
            "(translation_id, book, start_chapter, start_verse, IFNULL(end_chapter, 0), IFNULL(end_verse, 0))",
    )

    /**
     * An ESV passage keeps no text of its own: its text is the cached one of its address, kept
     * within the ESV limit, or fetched. The API serves the text again whenever it is needed.
     */
    private val esvPassagesWithoutText = Migration(
        "UPDATE passages SET text = '' WHERE translation_id = 'esv'",
    )

    /**
     * Reports from the report button waiting for the API to take them, never synced. A report
     * leaves the table once the API has it.
     */
    private val waitingReports = Migration(
        """
        CREATE TABLE reports (
            id TEXT PRIMARY KEY NOT NULL,
            created_at INTEGER NOT NULL,
            text TEXT NOT NULL,
            screen TEXT NOT NULL,
            app_version TEXT NOT NULL,
            android_version TEXT NOT NULL
        )
        """,
    )

    /** The email a person gave for a reply to a waiting report; none when they gave none. */
    private val reportReplyEmail = Migration(
        "ALTER TABLE reports ADD COLUMN email TEXT",
    )

    /**
     * The device's log of events and errors, never synced. Its rows are only ever added and
     * trimmed by [LogStore], which keeps the newest entries.
     */
    private val deviceLog = Migration(
        """
        CREATE TABLE app_log (
            id TEXT PRIMARY KEY NOT NULL,
            created_at INTEGER NOT NULL,
            kind TEXT NOT NULL CHECK (kind IN ('EVENT', 'ERROR')),
            tag TEXT NOT NULL,
            message TEXT NOT NULL
        )
        """,
    )

    /**
     * A verse the person typed by hand in ESV is flagged: its text is the passage's own, kept on
     * the device and counted toward the ESV limit like fetched text. Every passage before has none.
     */
    private val esvOwnTextFlag = Migration(
        "ALTER TABLE passages ADD COLUMN own_text INTEGER NOT NULL DEFAULT 0 CHECK (own_text IN (0, 1))",
    )

    /**
     * A passage or train mode of a translation the person named becomes own text: no translation.
     * The named translations stay as tombstones with their names. Each changed record is stamped
     * with the time of the change.
     */
    private val namedTranslationsAsOwnText = Migration(
        "UPDATE passages SET translation_id = NULL, updated_at = max(updated_at + 1, $NOW_MS) " +
            "WHERE translation_id IN (SELECT id FROM named_translations)",
        "UPDATE train_modes SET translation_id = NULL, updated_at = max(updated_at + 1, $NOW_MS) " +
            "WHERE translation_id IN (SELECT id FROM named_translations)",
        "UPDATE named_translations SET deleted = 1, updated_at = max(updated_at + 1, $NOW_MS) WHERE deleted = 0",
    )

    /**
     * Each day's totals of the history, kept beside it so screens that count days read a row a
     * day: per day and passage the tests and their time, and the sessions with a test on each day.
     * Days are counted in one time zone, kept in the device table; the totals come in empty with
     * no zone, so the first read counts them from every entry. They are never synced: any device
     * counts them again.
     */
    private val historyDayTotals = Migration(
        """
        CREATE TABLE history_days (
            day INTEGER NOT NULL,
            passage_id TEXT NOT NULL,
            tests INTEGER NOT NULL,
            time_ms INTEGER NOT NULL,
            PRIMARY KEY (day, passage_id)
        ) WITHOUT ROWID
        """,
        """
        CREATE TABLE history_day_sessions (
            day INTEGER NOT NULL,
            session_id TEXT NOT NULL,
            PRIMARY KEY (day, session_id)
        ) WITHOUT ROWID
        """,
        "DELETE FROM device WHERE key = 'history-days-zone'",
    )

    /** A session's tests are read together: the finish screen and the day's level-ups read them by session. */
    private val historyBySession = Migration("CREATE INDEX history_session ON history (session_id)")

    /**
     * Each passage's newest test, kept beside the history so the screens that ask when a passage
     * was last trained, or what its last session was, read a row a passage: its session and time.
     * Filled from the history as it is; never synced: any device fills it again.
     */
    private val historyLatest = Migration(
        """
        CREATE TABLE history_latest (
            passage_id TEXT PRIMARY KEY NOT NULL,
            session_id TEXT NOT NULL,
            created_at INTEGER NOT NULL
        ) WITHOUT ROWID
        """,
        FILL_HISTORY_LATEST,
    )

    /** Fills the empty `history_latest` from the history as it is. */
    internal const val FILL_HISTORY_LATEST =
        "INSERT INTO history_latest (passage_id, session_id, created_at) " +
            "SELECT h.passage_id, h.session_id, h.created_at FROM (SELECT DISTINCT passage_id FROM history) p " +
            "JOIN history h ON h.rowid = (SELECT rowid FROM history WHERE passage_id = p.passage_id ORDER BY created_at DESC, rowid DESC LIMIT 1)"

    /**
     * How far levels rise by themselves, for a person whose passages earned levels past the second
     * before there was a choice: the lowest target that reaches the highest of them, as
     * [LevelTarget.reaching] says. Stamped with no time, so any choice made is newer.
     */
    private val levelTargetReached = Migration(
        """
        INSERT INTO settings (key, value, updated_at)
        SELECT 'level-target', CASE WHEN earned > 4 THEN '"whole"' ELSE '"words"' END, 0
        FROM (SELECT max(max_level) AS earned FROM passages WHERE deleted = 0) WHERE earned > 2
        """,
    )

    /**
     * A training begun just before midnight counts for the day it began: each session of a day keeps
     * when its last test of that day past midnight finished, none when there is none. The totals are
     * counted anew from every entry.
     */
    private val lateTrainings = Migration(
        "ALTER TABLE history_day_sessions ADD COLUMN late_until INTEGER",
        "DELETE FROM device WHERE key = 'history-days-zone'",
    )

    /**
     * Sync with the account. A deleted passage, tag or train mode names the record it was joined
     * into. Per log, the account it belongs to, up to which number the phone has seen it and why it
     * may lack copies; per record, the account's copy as last synced with its mark (a test's copy
     * is its id alone). Tests moved from the old app get ids made from what they hold, so one old
     * history moved on two phones is one history: see [OLD_TEST_ID].
     */
    private val syncCopies = Migration(
        "ALTER TABLE passages ADD COLUMN joined_into TEXT",
        "ALTER TABLE tags ADD COLUMN joined_into TEXT",
        "ALTER TABLE train_modes ADD COLUMN joined_into TEXT",
        """
        CREATE TABLE sync_logs (
            log TEXT PRIMARY KEY NOT NULL CHECK (log IN ('records', 'history')),
            account TEXT NOT NULL,
            seen_number INTEGER NOT NULL,
            start TEXT NOT NULL CHECK (start IN ('first-sync', 'restored-backup', 'again'))
        )
        """,
        """
        CREATE TABLE sync_copies (
            part TEXT NOT NULL,
            id TEXT NOT NULL,
            mark TEXT NOT NULL,
            record TEXT,
            PRIMARY KEY (part, id)
        ) WITHOUT ROWID
        """,
        "DROP TRIGGER history_append_only",
        "UPDATE history SET id = $OLD_TEST_ID " +
            "WHERE created_at <= (SELECT CAST(value AS INTEGER) FROM device WHERE key = 'old-app-moved-at')",
        appendOnly("history"),
    )

    val schema = Schema(
        listOf(
            parts,
            namedTranslationsAndDevice,
            passageTexts,
            esvPassagesWithoutText,
            waitingReports,
            reportReplyEmail,
            deviceLog,
            esvOwnTextFlag,
            namedTranslationsAsOwnText,
            historyDayTotals,
            historyBySession,
            historyLatest,
            levelTargetReached,
            lateTrainings,
            syncCopies,
        ),
    )

    /**
     * The id of a test of `history` moved from the old app, as `OldTestIds` makes it: "old-", when
     * it finished, "-" and its level, and "-n" for the n-th earlier test that shares both.
     */
    private const val OLD_TEST_ID =
        "'old-' || created_at || '-' || level || IFNULL(NULLIF('-' || (SELECT count(*) FROM history e " +
            "WHERE e.created_at = history.created_at AND e.level = history.level AND e.rowid < history.rowid), '-0'), '')"

    /**
     * Empties the history of [db], a copy of the state about to replace it, with the day totals
     * and the newest tests kept beside it. The history's guard against deleting is lifted for
     * this alone and put back in the same transaction.
     */
    internal fun dropHistory(db: SQLiteDatabase) = db.inTransaction {
        db.execSQL("DROP TRIGGER history_never_deleted")
        listOf("history", "history_days", "history_day_sessions", "history_latest").forEach { db.execSQL("DELETE FROM $it") }
        db.execSQL(neverDeleted("history"))
    }

    /**
     * Empties [db], a copy of the state about to replace it, of the person's own records: passages
     * with their named translations, tags, train modes, the history with all that is counted from it,
     * and what was synced of them, and every setting but [phoneSettings]. The device's facts, fetched
     * texts, reports and the log stay. The guards against deleting are lifted for this alone and put
     * back in the same transaction.
     */
    internal fun dropRecords(db: SQLiteDatabase, phoneSettings: Collection<String>) = db.inTransaction {
        val guarded = listOf("history", "passages", "tags", "train_modes", "named_translations")
        guarded.forEach { db.execSQL("DROP TRIGGER ${it}_never_deleted") }
        (guarded + listOf("history_days", "history_day_sessions", "history_latest", "sync_logs", "sync_copies"))
            .forEach { db.execSQL("DELETE FROM $it") }
        guarded.forEach { db.execSQL(neverDeleted(it)) }
        db.delete("settings", "key NOT IN (${phoneSettings.joinToString(",") { "?" }})", phoneSettings.toTypedArray())
    }

    /** sqlite's message when a part's row is deleted instead of marked deleted. */
    const val NEVER_DELETED = "rows are marked deleted, never removed"

    /** sqlite's message when a history row is changed. */
    const val APPEND_ONLY = "history rows are never changed"

    /** sqlite's present time in epoch milliseconds. */
    private const val NOW_MS = "CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)"

    private fun appendOnly(table: String) =
        "CREATE TRIGGER ${table}_append_only BEFORE UPDATE ON $table " +
            "BEGIN SELECT RAISE(ABORT, '$APPEND_ONLY'); END"

    private fun neverDeleted(table: String) =
        "CREATE TRIGGER ${table}_never_deleted BEFORE DELETE ON $table " +
            "BEGIN SELECT RAISE(ABORT, '$NEVER_DELETED'); END"
}
