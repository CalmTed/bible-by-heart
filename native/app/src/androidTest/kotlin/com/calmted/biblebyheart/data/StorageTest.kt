package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import android.os.Looper
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.rows
import com.calmted.biblebyheart.feedback.Report
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/** The stores of every part, on the phone's own sqlite. */
class StorageTest {
    /** The time the stores see; tests move it by hand. */
    private var now = 1_000L

    private fun open(name: String): Pair<SQLiteDatabase, Storage.Parts> {
        val db = Database.open(newFile(name), AppSchema.schema)
        return db to Storage.Parts(db) { now }
    }

    private val john316 = Passage(
        id = "p1",
        updatedAt = 0,
        createdAt = 500,
        translationId = "ukr-turk",
        address = Address(42, 3, 16),
        text = "Бо так полюбив Бог світ",
        tagIds = listOf("t1", "t2"),
    )

    @Test
    fun aPassageWithEveryFieldSetReadsBackAsSaved() {
        val (db, parts) = open("store-passage")
        db.use {
            val passage = john316.copy(
                address = Address(42, 3, 16, 4, 2),
                level = PassageLevel.THREE,
                maxLevel = PassageLevel.FOUR,
                levelUpAvailable = true,
                levelReachedAt = mapOf(PassageLevel.ONE to 10L, PassageLevel.FOUR to 40L),
                repeatEveryDays = 7,
                repeatReminderOn = true,
                collapsed = true,
            )
            val saved = parts.passages.save(passage)
            assertEquals(passage.copy(updatedAt = now), saved)
            assertEquals(listOf(saved), parts.passages.all())
            assertEquals(saved, parts.passages.get("p1"))
        }
    }

    @Test
    fun aPassageWithEveryOptionalFieldEmptyReadsBackAsSaved() {
        val (db, parts) = open("store-passage-empty")
        db.use {
            val passage = john316.copy(translationId = null, tagIds = emptyList())
            assertEquals(listOf(parts.passages.save(passage)), parts.passages.all())
        }
    }

    @Test
    fun savingAgainReplacesTheRecordAndMovesItsTime() {
        val (db, parts) = open("store-replace")
        db.use {
            parts.passages.save(john316)
            now = 2_000
            val changed = parts.passages.save(john316.copy(text = "Бо так Бог полюбив світ"))
            assertEquals(2_000, changed.updatedAt)
            assertEquals(listOf(changed), parts.passages.all())
        }
    }

    @Test
    fun aClockSetBackStillMovesTheTimeForward() {
        val (db, parts) = open("store-clock")
        db.use {
            parts.tags.save(Tag("t1", 0, name = "Hope"))
            now = 10
            assertEquals(1_001, parts.tags.save(Tag("t1", 0, name = "Faith")).updatedAt)
            parts.tags.delete("t1")
            assertEquals(listOf(listOf("1", "1002")), rows(db, "SELECT deleted, updated_at FROM tags"))
        }
    }

    @Test
    fun deletingLeavesATombstoneThatReadingSkips() {
        val (db, parts) = open("store-tombstone")
        db.use {
            parts.passages.save(john316)
            parts.passages.save(john316.copy(id = "p2"))
            now = 3_000
            assertTrue(parts.passages.delete("p1"))
            assertEquals(listOf("p2"), parts.passages.all().map { it.id })
            assertNull(parts.passages.get("p1"))
            val withDeleted = parts.passages.allWithDeleted()
            assertEquals(listOf("p1" to true, "p2" to false), withDeleted.map { it.id to it.deleted })
            assertEquals(john316.address, withDeleted.first().address)
            assertEquals(
                listOf(listOf("p1", "1", "3000", "Бо так полюбив Бог світ"), listOf("p2", "0", "1000", "Бо так полюбив Бог світ")),
                rows(db, "SELECT id, deleted, updated_at, text FROM passages ORDER BY id"),
            )
            assertFalse("a tombstone is not deleted twice", parts.passages.delete("p1"))
            assertFalse(parts.passages.delete("missing"))
        }
    }

    @Test
    fun aPartWithOnlyTombstonesIsEmpty() {
        val (db, parts) = open("store-empty")
        db.use {
            assertTrue(parts.passages.isEmpty())
            parts.passages.save(john316)
            assertFalse(parts.passages.isEmpty())
            parts.passages.delete("p1")
            assertTrue(parts.passages.isEmpty())
        }
    }

    @Test
    fun savingATombstonedIdBringsItBack() {
        val (db, parts) = open("store-revive")
        db.use {
            parts.tags.save(Tag("t1", 0, name = "Hope"))
            parts.tags.delete("t1")
            now = 5_000
            val back = parts.tags.save(Tag("t1", 0, deleted = true, name = "Hope"))
            assertFalse(back.deleted)
            assertEquals(listOf(back), parts.tags.all())
        }
    }

    @Test
    fun trainModesReadBackAsSaved() {
        val (db, parts) = open("store-modes")
        db.use {
            val builtIn = TrainMode("m1", 0, name = "Default", builtIn = true)
            val custom = TrainMode(
                id = "m2",
                updatedAt = 0,
                name = "Psalms",
                enabled = false,
                sessionLength = null,
                translationId = "ukr-ogi",
                includeTagIds = listOf("t1"),
                excludeTagIds = listOf("t2", "t3"),
                testAsLevel = PassageLevel.FIVE,
                order = PassageOrder.ADDRESS,
            )
            val saved = listOf(parts.trainModes.save(builtIn), parts.trainModes.save(custom))
            assertEquals(saved, parts.trainModes.all())
        }
    }

    @Test
    fun anUnreadableRowIsReportedNotGuessed() {
        val (db, parts) = open("store-damaged")
        db.use {
            parts.passages.save(john316)
            db.execSQL("UPDATE passages SET level = 9")
            assertThrows(StoredDataException::class.java) { parts.passages.all() }
            assertTrue("a damaged record can still be deleted", parts.passages.delete("p1"))
            assertEquals(emptyList<Passage>(), parts.passages.all())
        }
    }

    @Test
    fun historyEntriesReadBackOldestFirst() {
        val (db, parts) = open("store-history")
        db.use {
            val later = HistoryEntry(
                id = "h2",
                createdAt = 2_000,
                sessionId = "s1",
                passageId = "p1",
                level = TestLevel.L21,
                tries = listOf(TestTry(1_900, 1_950), TestTry(1_960, 2_000)),
                question = TestQuestion(addressOptions = listOf(Address(42, 3, 16), Address(0, 1, 1)), showsAddress = true),
                errorCount = 1,
                errorKinds = listOf(TestErrorKind.WRONG_ADDRESS_FOR_TEXT),
                wrongAddresses = listOf(Address(0, 1, 1)),
                wrongPassageIds = listOf("p9"),
                wrongWords = listOf(WrongWord(2, "любив")),
            )
            val earlier = HistoryEntry(
                id = "h1",
                createdAt = 1_000,
                sessionId = "s1",
                passageId = "p1",
                level = TestLevel.L10,
                tries = listOf(TestTry(900, 1_000)),
                question = TestQuestion(),
                errorCount = 0,
            )
            parts.history.append(later)
            parts.history.append(earlier)
            assertEquals(listOf(earlier, later), parts.history.all())
        }
    }

    @Test
    fun aHistoryEntryIsNeverAddedTwice() {
        val (db, parts) = open("store-history-twice")
        db.use {
            val entry = HistoryEntry("h1", 1, "s1", "p1", TestLevel.L10, listOf(TestTry(0, 1)), TestQuestion(), 0)
            parts.history.append(entry)
            assertThrows(Exception::class.java) { parts.history.append(entry.copy(errorCount = 3)) }
            assertEquals(listOf(entry), parts.history.all())
        }
    }

    @Test
    fun settingsNeverStoredReadAsDefaults() {
        val (db, parts) = open("settings-defaults")
        db.use {
            assertEquals(Settings(), parts.settings.read())
            parts.settings.save(Settings())
            assertEquals("saving the defaults stores nothing", emptyList<List<String?>>(), rows(db, "SELECT key FROM settings"))
        }
    }

    @Test
    fun everySettingReadsBackAsSaved() {
        val (db, parts) = open("settings-all")
        db.use {
            val settings = Settings(
                language = AppLanguage.UKRAINIAN,
                appearance = Theme.Appearance.DARK,
                haptics = false,
                scriptureSize = ScriptureSize.LARGE,
                autoLevelUp = false,
                levelTarget = LevelTarget.WORDS,
                swipeTagId = "t1",
                defaultTranslationId = "esv",
                reminders = false,
                smartReminderTime = false,
                reminderTime = LocalTime.of(19, 30),
                weeklyMetric = WeeklyMetric.MINUTES,
                activeTrainModeId = "m2",
                developerMode = true,
                passageListOrder = PassageOrder.LEVEL,
                passageListFilter = PassageFilter(
                    levels = LevelRange(PassageLevel.TWO, PassageLevel.FOUR),
                    hiddenTagIds = setOf("t2", "t1"),
                    hideArchived = false,
                    hideUntagged = true,
                    hiddenTranslationIds = setOf("esv"),
                ),
            )
            // Every setting differs from its default, so this test covers each one.
            Settings.Key.entries.forEach { key ->
                assertNotEquals(key.code, Settings(), onlySetting(settings, key))
            }
            parts.settings.save(settings)
            assertEquals(settings, parts.settings.read())
            assertEquals(Settings.Key.entries.size, rows(db, "SELECT key FROM settings").size)
        }
    }

    @Test
    fun onlyAChangedSettingGetsANewTime() {
        val (db, parts) = open("settings-changed")
        db.use {
            parts.settings.save(Settings(haptics = false, appearance = Theme.Appearance.LIGHT))
            now = 2_000
            parts.settings.save(Settings(haptics = false, appearance = Theme.Appearance.DARK))
            assertEquals(
                listOf(listOf("appearance", "\"dark\"", "2000"), listOf("haptics", "false", "1000")),
                rows(db, "SELECT key, value, updated_at FROM settings ORDER BY key"),
            )
            now = 3_000
            parts.settings.save(Settings(appearance = Theme.Appearance.DARK))
            assertEquals(
                "a setting set back to its default is stored as the change it is",
                listOf("haptics", "true", "3000"),
                rows(db, "SELECT key, value, updated_at FROM settings WHERE key = 'haptics'").single(),
            )
        }
    }

    @Test
    fun aSettingFromANewerAppIsKeptAndSkipped() {
        val (db, parts) = open("settings-newer")
        db.use {
            db.execSQL("INSERT INTO settings VALUES ('font-size', '18', 1)")
            db.execSQL("INSERT INTO settings VALUES ('haptics', 'false', 1)")
            assertEquals(Settings(haptics = false), parts.settings.read())
            parts.settings.save(Settings(haptics = true))
            assertEquals(listOf(listOf("18")), rows(db, "SELECT value FROM settings WHERE key = 'font-size'"))
        }
    }

    @Test
    fun aFilterStoredAsHiddenLevelsReadsAsTheRangeAroundTheShownOnes() {
        val (db, parts) = open("settings-hidden-levels")
        db.use {
            db.execSQL(
                "INSERT INTO settings VALUES ('passage-list-filter', " +
                    "'{\"levels\":[1,3],\"max-levels\":[5],\"tags\":[],\"archived\":true,\"untagged\":false,\"translations\":[]}', 1)",
            )
            val filter = parts.settings.read().passageListFilter
            assertEquals(LevelRange(PassageLevel.TWO, PassageLevel.FIVE), filter.levels)
            parts.settings.save(Settings(passageListFilter = filter))
            assertEquals(Settings(passageListFilter = filter), parts.settings.read())
            assertEquals(
                listOf(listOf("""{"level-range":[2,5],"tags":[],"archived":true,"untagged":false,"translations":[]}""")),
                rows(db, "SELECT value FROM settings WHERE key = 'passage-list-filter'"),
            )
        }
    }

    @Test
    fun aTransactionThatFailsKeepsNoneOfItsWrites() {
        val (db, parts) = open("store-transaction")
        db.use {
            runCatching {
                parts.inTransaction {
                    parts.tags.save(Tag("t1", 0, name = "Hope"))
                    parts.passages.save(john316)
                    error("stop")
                }
            }
            assertEquals(emptyList<Tag>(), parts.tags.all())
            assertEquals(emptyList<Passage>(), parts.passages.all())
        }
    }

    @Test
    fun storageOpensTheDatabaseOnAWorkerAndAnswersOnTheMainThread() {
        val file = newFile("storage-run")
        val mainThread = Looper.getMainLooper().thread
        val storage = Storage(file, TaskExecutor.forApp(), clock = { 7_000 })
        val done = CountDownLatch(1)
        var workThread: Thread? = null
        var resultThread: Thread? = null
        var result: Result<List<Tag>>? = null
        storage.run(
            { parts ->
                workThread = Thread.currentThread()
                parts.tags.save(Tag("t1", 0, name = "Hope"))
                parts.tags.all()
            },
        ) {
            resultThread = Thread.currentThread()
            result = it
            done.countDown()
        }
        assertTrue("no answer in time", done.await(10, TimeUnit.SECONDS))
        assertNotEquals(mainThread, workThread)
        assertEquals(mainThread, resultThread)
        assertEquals(listOf(Tag("t1", 7_000, name = "Hope")), result?.getOrThrow())
    }

    @Test
    fun aFailedWorkIsKeptInTheLogAsAnErrorNamedByItsClassOnly() {
        // Runs every task at once on this thread, so the log is written before the next call reads it.
        val inline = TaskExecutor(Executor { it.run() }) { it.run() }
        val storage = Storage(newFile("storage-log-error"), inline, clock = { 9_000 })
        var failure: Throwable? = null
        storage.run({ error("a passage's text") }) { failure = it.exceptionOrNull() }
        var logged: List<LogEntry> = emptyList()
        storage.run({ it.log.newest() }) { logged = it.getOrThrow() }
        assertEquals("a passage's text", failure?.message)
        val entry = logged.single()
        assertEquals(LogKind.ERROR, entry.kind)
        assertEquals("storage", entry.tag)
        assertEquals("IllegalStateException", entry.message)
        assertEquals(9_000L, entry.createdAt)
    }

    @Test
    fun aFailedFeatureWorkIsKeptInTheLogUnderTheFeatureTag() {
        val inline = TaskExecutor(Executor { it.run() }) { it.run() }
        val storage = Storage(newFile("storage-log-feature-error"), inline, clock = { 9_500 })
        var failure: Throwable? = null
        storage.runFor(Storage.PASSAGES_TAG, { error("a passage's text") }) { failure = it.exceptionOrNull() }
        var logged: List<LogEntry> = emptyList()
        storage.run({ it.log.newest() }) { logged = it.getOrThrow() }
        assertEquals("a passage's text", failure?.message)
        val entry = logged.single()
        assertEquals(LogKind.ERROR, entry.kind)
        assertEquals("passages", entry.tag)
        assertEquals("IllegalStateException", entry.message)
    }

    @Test
    fun aFailedHistoryTrainingOrTranslationWorkIsKeptUnderItsOwnTag() {
        val inline = TaskExecutor(Executor { it.run() }) { it.run() }
        val storage = Storage(newFile("storage-log-training-error"), inline, clock = { 9_700 })
        for (tag in listOf(Storage.HISTORY_TAG, Storage.TRAINING_TAG, Storage.TRANSLATIONS_TAG)) {
            storage.runFor(tag, { error("a passage's text") }) {}
        }
        var logged: List<LogEntry> = emptyList()
        storage.run({ it.log.newest() }) { logged = it.getOrThrow() }
        assertEquals(
            listOf("history", "training", "translations"),
            logged.map { it.tag }.sorted(),
        )
        assertEquals(setOf(LogKind.ERROR), logged.map { it.kind }.toSet())
        assertEquals(setOf("IllegalStateException"), logged.map { it.message }.toSet())
    }

    @Test
    fun aLoggedEventAndAnErrorAreKeptWithTheirTagAndKind() {
        val inline = TaskExecutor(Executor { it.run() }) { it.run() }
        val storage = Storage(newFile("storage-log-feature"), inline, clock = { 4_000 })
        storage.logEvent("settings", "theme changed")
        storage.logError("passages", IllegalArgumentException("a passage's text"))
        var logged: List<LogEntry> = emptyList()
        storage.run({ it.log.newest() }) { logged = it.getOrThrow() }
        assertEquals(
            listOf(
                listOf(LogKind.ERROR, "passages", "IllegalArgumentException", 4_000L),
                listOf(LogKind.EVENT, "settings", "theme changed", 4_000L),
            ),
            logged.map { listOf(it.kind, it.tag, it.message, it.createdAt) },
        )
        assertEquals(2, logged.map { it.id }.toSet().size)
    }

    @Test
    fun passageTextIsKeptByTranslationAndAddressAndReplacedWhenFetchedAgain() {
        val (db, parts) = open("store-passage-texts")
        db.use {
            val texts = parts.passageTexts
            val range = Address(42, 3, 16, 3, 17)
            assertNull(texts.get("ukr-turk", Address(42, 3, 16)))

            texts.keep("ukr-turk", Address(42, 3, 16), "Бо так полюбив Бог світ")
            texts.keep("ukr-turk", range, "Бо так полюбив Бог світ… Бо Бог не послав")
            texts.keep("kjv", Address(42, 3, 16), "For God so loved the world")
            now = 2_000L
            texts.keep("ukr-turk", Address(42, 3, 16), "Бо Бог так полюбив світ")

            assertEquals("Бо Бог так полюбив світ", texts.get("ukr-turk", Address(42, 3, 16)))
            assertEquals("Бо так полюбив Бог світ… Бо Бог не послав", texts.get("ukr-turk", range))
            assertEquals("For God so loved the world", texts.get("kjv", Address(42, 3, 16)))
            assertNull(texts.get("ukr-turk", Address(42, 3, 17)))
            assertEquals(
                listOf(listOf("kjv", "1000"), listOf("ukr-turk", "2000"), listOf("ukr-turk", "1000")),
                rows(db, "SELECT translation_id, fetched_at FROM passage_texts ORDER BY translation_id, end_verse"),
            )
        }
    }

    @Test
    fun reportsWaitOldestFirstUntilRemoved() {
        val (db, parts) = open("store-reports")
        db.use {
            val reports = parts.reports
            val later = Report("r2", 2_000, "Друге", "home", "0.3.19", "16")
            val first = Report("r1", 1_000, "The first\nline", "onboarding.picker", "0.3.19", "8.1.0", email = "reply@example.com")
            reports.keep(later)
            reports.keep(first)

            assertEquals(first, reports.oldest())
            reports.remove("r1")
            assertEquals(later, reports.oldest())
            reports.remove("r1")
            assertEquals(later, reports.oldest())
            reports.remove("r2")
            assertNull(reports.oldest())
        }
    }

    private fun onlySetting(settings: Settings, key: Settings.Key): Settings {
        val defaults = Settings()
        return when (key) {
            Settings.Key.LANGUAGE -> defaults.copy(language = settings.language)
            Settings.Key.APPEARANCE -> defaults.copy(appearance = settings.appearance)
            Settings.Key.HAPTICS -> defaults.copy(haptics = settings.haptics)
            Settings.Key.AUTO_LEVEL_UP -> defaults.copy(autoLevelUp = settings.autoLevelUp)
            Settings.Key.LEVEL_TARGET -> defaults.copy(levelTarget = settings.levelTarget)
            Settings.Key.SWIPE_TAG_ID -> defaults.copy(swipeTagId = settings.swipeTagId)
            Settings.Key.REMINDERS -> defaults.copy(reminders = settings.reminders)
            Settings.Key.SMART_REMINDER_TIME -> defaults.copy(smartReminderTime = settings.smartReminderTime)
            Settings.Key.REMINDER_TIME -> defaults.copy(reminderTime = settings.reminderTime)
            Settings.Key.WEEKLY_METRIC -> defaults.copy(weeklyMetric = settings.weeklyMetric)
            Settings.Key.ACTIVE_TRAIN_MODE_ID -> defaults.copy(activeTrainModeId = settings.activeTrainModeId)
            Settings.Key.DEVELOPER_MODE -> defaults.copy(developerMode = settings.developerMode)
            Settings.Key.PASSAGE_LIST_ORDER -> defaults.copy(passageListOrder = settings.passageListOrder)
            Settings.Key.PASSAGE_LIST_FILTER -> defaults.copy(passageListFilter = settings.passageListFilter)
            Settings.Key.SCRIPTURE_SIZE -> defaults.copy(scriptureSize = settings.scriptureSize)
            Settings.Key.DEFAULT_TRANSLATION_ID -> defaults.copy(defaultTranslationId = settings.defaultTranslationId)
        }
    }
}
