package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.rows
import com.calmted.biblebyheart.data.MigrationHarness.tables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test

/** The app's real migrations run on the phone's own sqlite. */
class AppSchemaTest {
    private fun fresh(name: String): SQLiteDatabase = Database.open(newFile(name), AppSchema.schema)

    @Test
    fun buildsFromNothing() {
        val schema = AppSchema.schema
        fresh("app-fresh").use { db ->
            assertEquals(schema.version, db.version)
            assertEquals(listOf("app_log", "device", "history", "history_day_sessions", "history_days", "history_latest", "named_translations", "passage_texts", "passages", "reports", "settings", "sync_copies", "sync_logs", "tags", "train_modes"), tables(db))
        }
    }

    @Test
    fun theLogComesInEmptyAtTheSeventhVersionAndKeepsTheOlderRecords() {
        MigrationHarness.migrateOneStep(newFile("app-v6-to-v7"), AppSchema.schema, from = 6) { db ->
            insertEveryPart(db)
        }.use { db ->
            assertEquals(7, db.version)
            assertEquals(emptyList<List<String?>>(), rows(db, "SELECT * FROM app_log"))
            assertEquals(listOf(listOf("p1", "0")), rows(db, "SELECT id, deleted FROM passages"))
        }
    }

    @Test
    fun theOwnTextFlagComesUnsetAndKeepsTheOlderPassages() {
        MigrationHarness.migrateOneStep(newFile("app-v7-to-v8"), AppSchema.schema, from = 7) { db ->
            insertEveryPart(db)
        }.use { db ->
            assertEquals(8, db.version)
            assertEquals(listOf(listOf("p1", "0")), rows(db, "SELECT id, own_text FROM passages"))
        }
    }

    @Test
    fun throughTheNinthVersionANamedTranslationsPassagesAndModesBecomeOwnText() {
        MigrationHarness.migrateOneStep(newFile("app-v8-to-v9"), AppSchema.schema, from = 8) { db ->
            insertEveryPart(db)
            db.execSQL(
                "INSERT INTO passages (id, updated_at, created_at, translation_id, book, start_chapter, " +
                    "start_verse, text, level, max_level, level_up_available, repeat_reminder_on, collapsed) " +
                    "VALUES ('p2', 1, 1, 'n1', 19, 23, 1, 'Господь мій пастир', 1, 1, 0, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO train_modes (id, updated_at, name, built_in, enabled, session_length, translation_id, passage_order) " +
                    "VALUES ('m2', 1, 'Mine', 0, 1, 10, 'n1', 'oldest-trained')",
            )
        }.use { db ->
            assertEquals(9, db.version)
            assertEquals(
                listOf(listOf("p1", "ukr-turk", "1", "Бо так полюбив Бог світ"), listOf("p2", null, "changed", "Господь мій пастир")),
                rows(db, "SELECT id, translation_id, CASE WHEN updated_at > 1000 THEN 'changed' ELSE updated_at END, text FROM passages ORDER BY id"),
            )
            assertEquals(
                listOf(listOf("m1", null, "1"), listOf("m2", null, "changed")),
                rows(db, "SELECT id, translation_id, CASE WHEN updated_at > 1000 THEN 'changed' ELSE updated_at END FROM train_modes ORDER BY id"),
            )
            assertEquals(listOf(listOf("n1", "1", "Моя")), rows(db, "SELECT id, deleted, name FROM named_translations"))
        }
    }

    @Test
    fun theDayTotalsComeInEmptyAtTheTenthVersionToBeCountedOnTheFirstRead() {
        MigrationHarness.migrateOneStep(newFile("app-v9-to-v10"), AppSchema.schema, from = 9) { db ->
            insertEveryPart(db)
        }.use { db ->
            assertEquals(10, db.version)
            assertEquals(listOf(listOf("h1")), rows(db, "SELECT id FROM history"))
            assertEquals(emptyList<List<String?>>(), rows(db, "SELECT * FROM history_days"))
            assertEquals(emptyList<List<String?>>(), rows(db, "SELECT * FROM history_day_sessions"))
            assertEquals(emptyList<List<String?>>(), rows(db, "SELECT * FROM device WHERE key = 'history-days-zone'"))
        }
    }

    @Test
    fun theHistoryIsIndexedBySessionAtTheEleventhVersionAndKeepsItsEntries() {
        MigrationHarness.migrateOneStep(newFile("app-v10-to-v11"), AppSchema.schema, from = 10) { db ->
            insertEveryPart(db)
        }.use { db ->
            assertEquals(11, db.version)
            assertEquals(listOf(listOf("h1")), rows(db, "SELECT id FROM history"))
            assertEquals(
                listOf(listOf("history_session")),
                rows(db, "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'history_session'"),
            )
        }
    }

    @Test
    fun eachPassagesNewestTestIsKeptAtTheTwelfthVersion() {
        MigrationHarness.migrateOneStep(newFile("app-v11-to-v12"), AppSchema.schema, from = 11) { db ->
            insertEveryPart(db)
            fun test(id: String, at: Int, session: String, passage: String) = db.execSQL(
                "INSERT INTO history VALUES ('$id', $at, '$session', '$passage', 10, '[]', '{}', 0, '[]', '[]', '[]', '[]')",
            )
            test("a1", 5, "s2", "p1")
            test("a2", 3, "s3", "p1")
            test("b1", 7, "s4", "p2")
            test("b2", 7, "s5", "p2")
        }.use { db ->
            assertEquals(12, db.version)
            assertEquals(
                listOf(listOf("p1", "s2", "5"), listOf("p2", "s5", "7")),
                rows(db, "SELECT passage_id, session_id, created_at FROM history_latest ORDER BY passage_id"),
            )
        }
    }

    @Test
    fun levelsEarnedBeforeTheThirteenthVersionKeepRisingAsFarAsTheyHad() {
        fun targetAt(highest: Int, deleted: Int = 0) =
            MigrationHarness.migrateOneStep(newFile("app-v12-to-v13-$highest-$deleted"), AppSchema.schema, from = 12) { db ->
                insertEveryPart(db)
                db.execSQL(
                    "INSERT INTO passages (id, updated_at, deleted, created_at, book, start_chapter, " +
                        "start_verse, text, level, max_level, level_up_available, repeat_reminder_on, collapsed) " +
                        "VALUES ('p2', 1, $deleted, 1, 19, 23, 1, 'The Lord is my shepherd', 1, $highest, 0, 0, 0)",
                )
            }.use { db ->
                assertEquals(13, db.version)
                assertEquals(listOf(listOf("p1", "1", "1"), listOf("p2", "1", "$highest")), rows(db, "SELECT id, level, max_level FROM passages ORDER BY id"))
                SettingsStore(db, { 1L }).read().levelTarget
            }
        // The same as the rule gives a person moved from the old app.
        for (highest in PassageLevel.entries) assertEquals(LevelTarget.reaching(highest), targetAt(highest.number))
        assertEquals(null, targetAt(5, deleted = 1))
    }

    @Test
    fun theDayTotalsAreCountedAnewFromTheFourteenthVersionOn() {
        MigrationHarness.migrateOneStep(newFile("app-v13-to-v14"), AppSchema.schema, from = 13) { db ->
            insertEveryPart(db)
            db.execSQL("INSERT INTO history_days VALUES (5, 'p1', 1, 0)")
            db.execSQL("INSERT INTO history_day_sessions VALUES (5, 's1')")
            db.execSQL("INSERT INTO device VALUES ('history-days-zone', 'UTC')")
            db.execSQL("INSERT INTO device VALUES ('old-app-moved-at', '42')")
        }.use { db ->
            assertEquals(14, db.version)
            assertEquals(listOf(listOf("old-app-moved-at", "42")), rows(db, "SELECT key, value FROM device"))
            assertEquals(listOf(listOf("h1", "p1")), rows(db, "SELECT id, passage_id FROM history"))
            val device = DeviceStore(db)
            val days = HistoryStore(db, device).days(ZoneId.of("UTC"), testsFrom = null)
            // The test was made in the first millisecond of 1970, not on the fifth day the old totals told.
            assertEquals(setOf(LocalDate.EPOCH), days.days)
            assertEquals(mapOf(LocalDate.EPOCH to 1), days.sessionsByDay)
            assertEquals("UTC", device.historyDaysZone())
        }
    }

    @Test
    fun atTheFifteenthVersionMovedTestsTakeTheIdsTheirContentsMakeAndSyncComesInEmpty() {
        MigrationHarness.migrateOneStep(newFile("app-v14-to-v15"), AppSchema.schema, from = 14) { db ->
            insertEveryPart(db)
            fun test(id: String, at: Long, level: Int) = db.execSQL(
                "INSERT INTO history VALUES ('$id', $at, 's1', 'p1', $level, '[]', '{}', 0, '[]', '[]', '[]', '[]')",
            )
            test("r1", 5, 10)
            test("r2", 5, 10)
            test("r3", 5, 20)
            test("r4", 5, 10)
            test("r5", 50, 10)
            db.execSQL("INSERT INTO device VALUES ('old-app-moved-at', '42')")
        }.use { db ->
            assertEquals(15, db.version)
            // Finished before the move: moved from the old app, given the ids OldTestIds gives (its unit test holds the
            // same list). r5 was trained after the move and keeps its own.
            assertEquals(
                listOf(listOf("old-1-10"), listOf("old-5-10"), listOf("old-5-10-1"), listOf("old-5-20"), listOf("old-5-10-2"), listOf("r5")),
                rows(db, "SELECT id FROM history ORDER BY rowid"),
            )
            assertRefused(AppSchema.APPEND_ONLY) { db.execSQL("UPDATE history SET error_count = 0") }
            assertEquals(listOf(listOf("p1", null)), rows(db, "SELECT id, joined_into FROM passages"))
            assertEquals(emptyList<List<String?>>(), rows(db, "SELECT * FROM sync_logs"))
            assertEquals(emptyList<List<String?>>(), rows(db, "SELECT * FROM sync_copies"))
        }
    }

    @Test
    fun withNoMoveRecordedNoTestChangesItsIdAtTheFifteenthVersion() {
        MigrationHarness.migrateOneStep(newFile("app-v14-to-v15-none"), AppSchema.schema, from = 14) { db ->
            insertEveryPart(db)
        }.use { db -> assertEquals(listOf(listOf("h1")), rows(db, "SELECT id FROM history")) }
    }

    @Test
    fun aRowOfEveryPartIsStoredAndReadBack() {
        fresh("app-rows").use { db ->
            insertEveryPart(db)
            assertEquals(listOf(listOf("haptics", "false")), rows(db, "SELECT key, value FROM settings"))
            assertEquals(
                listOf(listOf("p1", "0", "42", "3", "16", null, null, "t1,t2")),
                rows(db, "SELECT id, deleted, book, start_chapter, start_verse, end_chapter, end_verse, tag_ids FROM passages"),
            )
            assertEquals(listOf(listOf("t1", "Hope")), rows(db, "SELECT id, name FROM tags"))
            assertEquals(listOf(listOf("m1", "oldest-trained")), rows(db, "SELECT id, passage_order FROM train_modes"))
            assertEquals(listOf(listOf("h1", "p1", "10")), rows(db, "SELECT id, passage_id, level FROM history"))
            assertEquals(listOf(listOf("n1", "Моя", "uk")), rows(db, "SELECT id, name, book_names FROM named_translations"))
        }
    }

    @Test
    fun theRecordsOfTheFirstVersionKeepThroughTheNextOne() {
        val file = newFile("app-v1-to-v2")
        MigrationHarness.migrateOneStep(file, AppSchema.schema, from = 1) { db ->
            insertEveryPart(db, namedTranslation = false)
        }.use { db ->
            assertEquals(2, db.version)
            assertEquals(listOf(listOf("haptics", "false")), rows(db, "SELECT key, value FROM settings"))
            assertEquals(listOf(listOf("p1", "t1,t2")), rows(db, "SELECT id, tag_ids FROM passages"))
            assertEquals(listOf(listOf("t1", "Hope")), rows(db, "SELECT id, name FROM tags"))
            assertEquals(listOf(listOf("m1")), rows(db, "SELECT id FROM train_modes"))
            assertEquals(listOf(listOf("h1", "p1")), rows(db, "SELECT id, passage_id FROM history"))
            assertEquals(emptyList<Any>(), rows(db, "SELECT * FROM named_translations"))
            assertEquals(emptyList<Any>(), rows(db, "SELECT * FROM device"))
        }
    }

    @Test
    fun theRecordsOfTheSecondVersionKeepThroughTheThirdOne() {
        val file = newFile("app-v2-to-v3")
        MigrationHarness.migrateOneStep(file, AppSchema.schema, from = 2) { db ->
            insertEveryPart(db)
            db.execSQL("INSERT INTO device VALUES ('old-app-moved-at', '42')")
        }.use { db ->
            assertEquals(3, db.version)
            assertEquals(listOf(listOf("haptics", "false")), rows(db, "SELECT key, value FROM settings"))
            assertEquals(listOf(listOf("p1", "t1,t2")), rows(db, "SELECT id, tag_ids FROM passages"))
            assertEquals(listOf(listOf("t1", "Hope")), rows(db, "SELECT id, name FROM tags"))
            assertEquals(listOf(listOf("m1")), rows(db, "SELECT id FROM train_modes"))
            assertEquals(listOf(listOf("h1", "p1")), rows(db, "SELECT id, passage_id FROM history"))
            assertEquals(listOf(listOf("n1", "Моя")), rows(db, "SELECT id, name FROM named_translations"))
            assertEquals(listOf(listOf("old-app-moved-at", "42")), rows(db, "SELECT key, value FROM device"))
            assertEquals(emptyList<Any>(), rows(db, "SELECT * FROM passage_texts"))
        }
    }

    @Test
    fun throughTheFourthVersionAnEsvPassageLetsGoOfItsTextAndOthersKeepTheirs() {
        val file = newFile("app-v3-to-v4")
        MigrationHarness.migrateOneStep(file, AppSchema.schema, from = 3) { db ->
            insertEveryPart(db)
            db.execSQL(
                "INSERT INTO passages (id, updated_at, created_at, translation_id, book, start_chapter, " +
                    "start_verse, text, level, max_level, level_up_available, repeat_reminder_on, collapsed) " +
                    "VALUES ('p2', 1, 1, 'esv', 42, 3, 16, 'For God so loved the world', 1, 1, 0, 0, 0)",
            )
            insertPassageText(db, "NULL, NULL")
        }.use { db ->
            assertEquals(4, db.version)
            assertEquals(
                listOf(listOf("p1", "Бо так полюбив Бог світ"), listOf("p2", "")),
                rows(db, "SELECT id, text FROM passages ORDER BY id"),
            )
            assertEquals(listOf(listOf("t1", "Hope")), rows(db, "SELECT id, name FROM tags"))
            assertEquals(listOf(listOf("h1", "p1")), rows(db, "SELECT id, passage_id FROM history"))
            assertEquals(listOf(listOf("ukr-turk", "Бо так")), rows(db, "SELECT translation_id, text FROM passage_texts"))
        }
    }

    @Test
    fun theRecordsOfTheFourthVersionKeepThroughTheFifthOne() {
        val file = newFile("app-v4-to-v5")
        MigrationHarness.migrateOneStep(file, AppSchema.schema, from = 4) { db ->
            insertEveryPart(db)
            insertPassageText(db, "NULL, NULL")
            db.execSQL("INSERT INTO device VALUES ('old-app-moved-at', '42')")
        }.use { db ->
            assertEquals(5, db.version)
            assertEquals(listOf(listOf("haptics", "false")), rows(db, "SELECT key, value FROM settings"))
            assertEquals(listOf(listOf("p1", "Бо так полюбив Бог світ")), rows(db, "SELECT id, text FROM passages"))
            assertEquals(listOf(listOf("t1", "Hope")), rows(db, "SELECT id, name FROM tags"))
            assertEquals(listOf(listOf("m1")), rows(db, "SELECT id FROM train_modes"))
            assertEquals(listOf(listOf("h1", "p1")), rows(db, "SELECT id, passage_id FROM history"))
            assertEquals(listOf(listOf("n1", "Моя")), rows(db, "SELECT id, name FROM named_translations"))
            assertEquals(listOf(listOf("old-app-moved-at", "42")), rows(db, "SELECT key, value FROM device"))
            assertEquals(listOf(listOf("ukr-turk", "Бо так")), rows(db, "SELECT translation_id, text FROM passage_texts"))
            assertEquals(emptyList<Any>(), rows(db, "SELECT * FROM reports"))
        }
    }

    @Test
    fun aWaitingReportKeepsThroughTheSixthVersionWithNoEmail() {
        val file = newFile("app-v5-to-v6")
        MigrationHarness.migrateOneStep(file, AppSchema.schema, from = 5) { db ->
            insertEveryPart(db)
            db.execSQL("INSERT INTO reports VALUES ('r1', 1000, 'Слово зникло', 'home', '0.3.20', '16')")
        }.use { db ->
            assertEquals(6, db.version)
            assertEquals(listOf(listOf("haptics", "false")), rows(db, "SELECT key, value FROM settings"))
            assertEquals(listOf(listOf("p1", "Бо так полюбив Бог світ")), rows(db, "SELECT id, text FROM passages"))
            assertEquals(listOf(listOf("h1", "p1")), rows(db, "SELECT id, passage_id FROM history"))
            assertEquals(
                listOf(listOf("r1", "1000", "Слово зникло", "home", "0.3.20", "16", null)),
                rows(db, "SELECT id, created_at, text, screen, app_version, android_version, email FROM reports"),
            )
        }
    }

    @Test
    fun aPassageTextIsKeptOncePerTranslationAndAddress() {
        fresh("app-passage-texts").use { db ->
            insertPassageText(db, "NULL, NULL")
            insertPassageText(db, "3, 17")
            val error = runCatching { insertPassageText(db, "NULL, NULL") }.exceptionOrNull()
            assertTrue("a second single verse is refused, got $error", error is SQLiteConstraintException)
            assertEquals(listOf(listOf("2")), rows(db, "SELECT COUNT(*) FROM passage_texts"))
        }
    }

    private fun insertPassageText(db: SQLiteDatabase, end: String) {
        db.execSQL("INSERT INTO passage_texts VALUES ('ukr-turk', 42, 3, 16, $end, 'Бо так', 1)")
    }

    @Test
    fun partsAreMarkedDeletedNeverRemoved() {
        fresh("app-tombstones").use { db ->
            insertEveryPart(db)
            for (table in listOf("passages", "tags", "train_modes", "named_translations")) {
                assertRefused(AppSchema.NEVER_DELETED) { db.execSQL("DELETE FROM $table") }
                db.execSQL("UPDATE $table SET deleted = 1, updated_at = 2")
                assertEquals(listOf(listOf("1", "2")), rows(db, "SELECT deleted, updated_at FROM $table"))
            }
        }
    }

    @Test
    fun historyIsOnlyAppended() {
        fresh("app-history").use { db ->
            insertEveryPart(db)
            assertRefused(AppSchema.APPEND_ONLY) { db.execSQL("UPDATE history SET error_count = 0") }
            assertRefused(AppSchema.NEVER_DELETED) { db.execSQL("DELETE FROM history") }
            insertHistory(db, "h2")
            assertEquals(
                listOf(listOf("h1", "2"), listOf("h2", "2")),
                rows(db, "SELECT id, error_count FROM history ORDER BY id"),
            )
        }
    }

    @Test
    fun aDeletedFlagOtherThanZeroOrOneIsRefused() {
        fresh("app-check").use { db ->
            insertEveryPart(db)
            val error = runCatching { db.execSQL("UPDATE tags SET deleted = 2") }.exceptionOrNull()
            assertTrue("refused by the check, got $error", error is SQLiteConstraintException)
        }
    }

    private fun assertRefused(message: String, write: () -> Unit) {
        val error = runCatching(write).exceptionOrNull()
        assertTrue("refused with '$message', got $error", error?.message?.contains(message) == true)
    }

    private fun insertEveryPart(db: SQLiteDatabase, namedTranslation: Boolean = true) {
        db.execSQL("INSERT INTO settings VALUES ('haptics', 'false', 1)")
        db.execSQL(
            "INSERT INTO passages (id, updated_at, created_at, translation_id, book, start_chapter, " +
                "start_verse, text, tag_ids, level, max_level, level_up_available, repeat_reminder_on, collapsed) " +
                "VALUES ('p1', 1, 1, 'ukr-turk', 42, 3, 16, 'Бо так полюбив Бог світ', 't1,t2', 1, 1, 0, 0, 0)",
        )
        db.execSQL("INSERT INTO tags (id, updated_at, name) VALUES ('t1', 1, 'Hope')")
        db.execSQL(
            "INSERT INTO train_modes (id, updated_at, name, built_in, enabled, session_length, passage_order) " +
                "VALUES ('m1', 1, 'Default', 1, 1, 10, 'oldest-trained')",
        )
        insertHistory(db, "h1")
        if (namedTranslation) {
            db.execSQL("INSERT INTO named_translations (id, updated_at, name, book_names) VALUES ('n1', 1, 'Моя', 'uk')")
        }
    }

    private fun insertHistory(db: SQLiteDatabase, id: String) {
        db.execSQL(
            "INSERT INTO history VALUES ('$id', 1, 's1', 'p1', 10, '[]', '{}', 2, '[]', '[]', '[]', '[]')",
        )
    }
}
