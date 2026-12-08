package com.calmted.biblebyheart.oldapp

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.StartRoute
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.LogKind
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.rows
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.oldapp.OldAppMove.Outcome
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Moving the old app's data into the app's own storage, on the phone's own sqlite. */
class OldAppMoveTest {
    private val now = 1_800_000_000_000L

    private class Store(val db: SQLiteDatabase, val parts: Storage.Parts)

    private fun store(name: String): Store {
        val db = Database.open(newFile("move-$name"), AppSchema.schema)
        return Store(db, Storage.Parts(db) { now })
    }

    /** An `RKStorage` file as the old app leaves it, with [rows] (key to stored text). */
    private fun oldFile(name: String, rows: Map<String, String>): File {
        val folder = File(DeviceTestRunner.appContext.cacheDir, "move-old-$name")
        folder.deleteRecursively()
        folder.mkdirs()
        val file = File(folder, OldAppStorage.FILE_NAME)
        if (rows.isEmpty()) return file
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE catalystLocalStorage (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            for ((key, value) in rows) {
                db.execSQL("INSERT INTO catalystLocalStorage (key, value) VALUES (?, ?)", arrayOf(key, value))
            }
        }
        return file
    }

    private fun oldFileWith(name: String, state: String = sampleState) = oldFile(name, mapOf("data" to """{"rawData":$state}"""))

    /** Ids made in order, so a second conversion with a fresh counter gives the same ones. */
    private fun counter(): () -> String {
        var next = 0
        return { "id${++next}" }
    }

    private fun move(store: Store, file: File) = OldAppMove.run(store.parts, file, now, counter())

    /** The number of rows in each table of the app's own data, tombstones and history included. */
    private fun counts(db: SQLiteDatabase): List<String?> =
        listOf("named_translations", "tags", "passages", "train_modes", "history", "settings", "device")
            .map { rows(db, "SELECT count(*) FROM $it").single().single() }

    private val empty = listOf("0", "0", "0", "0", "0", "0", "0")

    @Test
    fun everyRecordArrivesAsConvertedAndTheMoveIsRemembered() {
        val s = store("full")
        s.db.use {
            assertEquals(Outcome.Moved("data", null), move(s, oldFileWith("full")))
            val expected = OldStateConverter.convert(Json.decode(sampleState) as JsonObject, now, counter())
            assertEquals(expected.namedTranslations, s.parts.namedTranslations.all())
            assertEquals(expected.tags, s.parts.tags.all())
            // The store stamps every record it saves with its clock.
            assertEquals(expected.passages.map { it.copy(updatedAt = now) }, s.parts.passages.all())
            assertEquals(expected.trainModes, s.parts.trainModes.all())
            // The history reads back oldest first; the old list is not in that order.
            assertEquals(expected.history.sortedBy { it.createdAt }, s.parts.history.all())
            assertEquals(expected.settings, s.parts.settings.read())
            assertEquals(now, s.parts.device.oldAppMovedAt())
            assertEquals(listOf("Моя"), s.parts.namedTranslations.all().map { it.name })
            assertEquals(2, s.parts.history.all().size)
        }
    }

    @Test
    fun anEsvPassageArrivesWithoutTextAndItsOldTextIsCached() {
        val s = store("esv")
        s.db.use {
            move(s, oldFileWith("esv"))
            val john = s.parts.passages.all().single { it.translationId == "esv" }
            assertEquals("", john.text)
            assertEquals("For God so loved the world, that he gave his only Son.", s.parts.passageTexts.get("esv", john.address))
        }
    }

    @Test
    fun anEsvPassagePastTheLimitArrivesWithItsTextLeftToFetch() {
        val s = store("esv-past-limit")
        s.db.use {
            // Genesis 1:1 to 20:18 holds 534 verses, past the 500 the ESV allows.
            val genesis = """"bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": 19, "endVerseNum": 17"""
            val state = sampleState.replace(""""bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15, "endChapterNum": 2, "endVerseNum": 16""", genesis)
            assertTrue(move(s, oldFileWith("esv-past-limit", state)) is Outcome.Moved)
            val genesisPassage = s.parts.passages.all().single { it.translationId == "esv" }
            assertEquals(Address(0, 1, 1, 20, 18), genesisPassage.address)
            assertEquals("", genesisPassage.text)
            assertEquals(emptyList<Address>(), s.parts.passageTexts.kept("esv"))
        }
    }

    @Test
    fun aSecondStartMovesNothingAgain() {
        val s = store("twice")
        s.db.use {
            val file = oldFileWith("twice")
            move(s, file)
            val after = counts(s.db)
            assertEquals(Outcome.AlreadyDone, move(s, file))
            assertEquals(after, counts(s.db))
        }
    }

    @Test
    fun aMoveFinishedMeanwhileByAnotherRunIsNotStoredAgain() {
        val s = store("meanwhile")
        s.db.use {
            val ids = counter()
            // The conversion runs before the transaction; another run finishing then is what this stands for.
            val outcome = OldAppMove.run(s.parts, oldFileWith("meanwhile"), now) {
                if (s.parts.device.oldAppMovedAt() == null) s.parts.device.setOldAppMovedAt(now - 1)
                ids()
            }
            assertEquals(Outcome.AlreadyDone, outcome)
            assertEquals(listOf("0", "0", "0", "0", "0", "0", "1"), counts(s.db))
            assertEquals(now - 1, s.parts.device.oldAppMovedAt())
        }
    }

    @Test
    fun noOldAppMeansNothingToMoveAndIsRemembered() {
        val s = store("none")
        s.db.use {
            val file = oldFile("none", emptyMap())
            assertEquals(Outcome.NothingToMove, move(s, file))
            assertEquals(now, s.parts.device.oldAppMovedAt())
            assertEquals(Outcome.AlreadyDone, move(s, file))
            assertEquals(listOf("0", "0", "0", "0", "0", "0", "1"), counts(s.db))
        }
    }

    @Test
    fun theBackupRowIsMovedWhenTheDataRowCannotBeRead() {
        val s = store("backup")
        s.db.use {
            val file = oldFile("backup", mapOf("data" to """{"rawData":""", "backup" to """{"rawData":$sampleState}"""))
            val outcome = move(s, file) as Outcome.Moved
            assertEquals("backup", outcome.row)
            assertTrue(outcome.skipped.orEmpty(), outcome.skipped.orEmpty().startsWith("data: "))
            assertTrue(outcome.fromCopy)
            assertEquals(2, s.parts.passages.all().size)
        }
    }

    @Test
    fun aMoveFromTheCopyRemembersWhenTheCopyWasLastChanged() {
        val s = store("copied-at")
        s.db.use {
            // The copy's own last change is later than its newest test.
            val changed = sampleState.replaceFirst("\"version\": \"0.1.1\",", "\"version\": \"0.1.1\", \"lastChange\": 1796030000000,")
            val file = oldFile("copied-at", mapOf("backup" to """{"rawData":$changed}"""))
            assertEquals(Outcome.Moved("backup", null, 1_796_030_000_000L), move(s, file))
            assertEquals(1_796_030_000_000L, s.parts.device.oldAppCopiedAt())
        }
    }

    @Test
    fun aCopyWithNoRecordOfItsLastChangeIsDatedByItsNewestTest() {
        val s = store("copied-at-test")
        s.db.use {
            val file = oldFile("copied-at-test", mapOf("backup" to """{"rawData":$sampleState}"""))
            assertEquals(Outcome.Moved("backup", null, 1_796_029_220_000L), move(s, file))
            assertEquals(1_796_029_220_000L, s.parts.device.oldAppCopiedAt())
        }
    }

    @Test
    fun aMoveOfTheLatestDataRemembersNoCopy() {
        val s = store("no-copy")
        s.db.use {
            val outcome = move(s, oldFileWith("no-copy")) as Outcome.Moved
            assertEquals(false, outcome.fromCopy)
            assertNull(outcome.copiedAt)
            assertNull(s.parts.device.oldAppCopiedAt())
        }
    }

    @Test
    fun aStartThatMovesOnlyTheCopySaysFromWhenAndWhy() {
        val s = store("start-copy")
        s.db.use {
            val file = oldFile("start-copy", mapOf("data" to """{"rawData":""", "backup" to """{"rawData":$sampleState}"""))
            val route = StartRoute.find(s.parts, file, now)
            assertTrue("$route", route is StartRoute.Route.MovedFromCopy && route.reason.startsWith("data: "))
            assertEquals(1_796_029_220_000L, (route as StartRoute.Route.MovedFromCopy).copiedAt)
            assertEquals(StartRoute.Route.MovedFromCopy(1_796_029_220_000L, ""), StartRoute.find(s.parts, file, now))
            s.parts.device.setCopyNoteSeenAt(now)
            assertEquals(StartRoute.Route.Home, StartRoute.find(s.parts, file, now))
        }
    }

    @Test
    fun anUnreadableOldStateStoresNothingAndLeavesTheOldFileAsItWas() {
        val s = store("unreadable")
        s.db.use {
            val file = oldFile("unreadable", mapOf("data" to "not json"))
            val before = file.readBytes()
            val outcome = move(s, file)
            assertTrue("$outcome", outcome is Outcome.Missed && outcome.reason.startsWith("data: "))
            assertEquals(empty, counts(s.db))
            assertNull(s.parts.device.oldAppMovedAt())
            assertArrayEquals(before, file.readBytes())
        }
    }

    @Test
    fun aStateThatCannotBeConvertedStoresNothing() {
        val s = store("unconvertible")
        s.db.use {
            val outcome = move(s, oldFileWith("unconvertible", sampleState.replace("\"l\": 50", "\"l\": 99")))
            assertEquals(Outcome.Missed("OldStateException: testsHistory[1]: unknown test level 99"), outcome)
            assertEquals(empty, counts(s.db))
        }
    }

    @Test
    fun aRecordThatReadsBackDifferentlyUndoesTheWholeMoveAndATryAgainSucceeds() {
        val s = store("differs")
        s.db.use {
            s.db.execSQL(
                "CREATE TRIGGER rename_tag AFTER INSERT ON tags " +
                    "BEGIN UPDATE tags SET name = 'changed' WHERE id = NEW.id; END",
            )
            val file = oldFileWith("differs")
            val outcome = move(s, file)
            assertTrue("$outcome", outcome is Outcome.Missed && outcome.reason.contains("did not read back as written: tag id"))
            assertEquals(empty, counts(s.db))
            assertNull(s.parts.device.oldAppMovedAt())

            s.db.execSQL("DROP TRIGGER rename_tag")
            assertEquals(Outcome.Moved("data", null), move(s, file))
            assertEquals(2, s.parts.passages.all().size)
        }
    }

    @Test
    fun aWriteThatFailsUndoesTheWholeMove() {
        val s = store("fails")
        s.db.use {
            s.db.execSQL("CREATE TRIGGER refuse_history BEFORE INSERT ON history BEGIN SELECT RAISE(ABORT, 'disk full'); END")
            val outcome = move(s, oldFileWith("fails"))
            assertTrue("$outcome", outcome is Outcome.Missed && outcome.reason.contains("disk full"))
            assertEquals(empty, counts(s.db))
        }
    }

    @Test
    fun aStartMovesTheOldPassagesBeforeLookingForPassages() {
        val s = store("start-old")
        s.db.use {
            assertEquals(StartRoute.Route.Home, StartRoute.find(s.parts, oldFileWith("start-old"), now))
            assertEquals(now, s.parts.device.oldAppMovedAt())
        }
    }

    @Test
    fun aStartWithNoOldAppAndNoPassagesFindsNone() {
        val s = store("start-none")
        s.db.use {
            assertEquals(StartRoute.Route.Onboarding, StartRoute.find(s.parts, oldFile("start-none", emptyMap()), now))
            assertEquals(now, s.parts.device.oldAppMovedAt())
        }
    }

    @Test
    fun aStartWhoseOldDataCannotBeMovedSaysWhy() {
        val s = store("start-missed")
        s.db.use {
            val route = StartRoute.find(s.parts, oldFile("start-missed", mapOf("data" to "not json")), now)
            assertTrue(route is StartRoute.Route.MoveMissed && route.reason.isNotEmpty())
            assertNull(s.parts.device.oldAppMovedAt())
        }
    }

    @Test
    fun aMoveAndAMissedMoveAreKeptInTheDeviceLogUnderTheOldAppTag() {
        val moved = store("log-moved")
        moved.db.use {
            move(moved, oldFileWith("log-moved"))
            assertEquals(listOf(LogKind.EVENT to "old app data moved"), logged(moved))
        }
        val missed = store("log-missed")
        missed.db.use {
            move(missed, oldFile("log-missed", mapOf("data" to "not json")))
            assertEquals(listOf(LogKind.ERROR to "unreadable old state"), logged(missed))
        }
    }

    private fun logged(s: Store) = s.parts.log.newest().map { it.kind to it.message }

    private val sampleState = """
{
  "version": "0.1.1",
  "passages": [
    {
      "id": 898389436,
      "address": { "bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15, "endChapterNum": 2, "endVerseNum": 16 },
      "verseText": "For God so loved the world, that he gave his only Son.",
      "verseTranslation": 1,
      "dateCreated": 1796029200000,
      "dateEdited": 1796029300000,
      "minIntervalDaysNum": 3,
      "selectedLevel": 2,
      "maxLevel": 3,
      "upgradeDates": { "1": 1796029200000, "2": 1796100000000, "3": 1796200000000, "4": 0, "5": 0 },
      "isNewLevelAwalible": true,
      "tags": ["Favourites"],
      "isReminderOn": true,
      "isCollapsed": true
    },
    {
      "id": 5551,
      "address": { "bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null },
      "verseText": "На початку",
      "verseTranslation": 912345678,
      "dateCreated": 1796029200000,
      "dateEdited": 1796029200000,
      "selectedLevel": 1,
      "maxLevel": 1,
      "tags": [],
      "isReminderOn": false,
      "isCollapsed": false
    }
  ],
  "testsHistory": [
    {
      "i": 1, "si": 9285709, "pi": 898389436,
      "td": [[1796029213000, 1796029220000]],
      "f": true, "l": 21,
      "d": { "missingWords": [2, 5], "showAddressOrFirstWords": true, "sentenceRange": [0, 1] },
      "en": 2, "et": ["wrongWord", "downgrading"],
      "wa": [ { "bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null } ],
      "wp": [5551], "ww": [[3, "loved"]]
    },
    {
      "i": 2, "si": 777, "pi": 123,
      "td": [[1796000000000, 1796000005000]],
      "f": true, "l": 50, "d": {}, "en": 0, "et": [], "wa": [], "wp": [], "ww": []
    }
  ],
  "testsActive": [],
  "settings": {
    "langCode": "ua",
    "theme": "dark",
    "devModeEnabled": true,
    "hapticsEnabled": false,
    "autoIncreaseLevel": false,
    "leftSwipeTag": "Archived",
    "remindersEnabled": true,
    "remindersSmartTime": false,
    "translations": [
      { "id": 1, "editable": false, "name": "ESV®", "sourceId": "esv", "addressLanguage": "en", "isDefault": true },
      { "id": 912345678, "editable": true, "name": "Моя", "sourceId": null, "addressLanguage": "ua", "isDefault": false }
    ],
    "homeScreenWeeklyMetric": "minutes",
    "trainModesList": [
      { "id": 3, "editable": false, "name": "Default training mode", "enabled": true,
        "length": 10, "translation": 0, "includeTags": [], "excludeTags": ["Archived"],
        "testAsLevel": null, "sort": "oldestToTrain" },
      { "id": 41, "editable": true, "name": "Mine", "enabled": false,
        "length": "7", "translation": 912345678, "includeTags": ["Favourites"], "excludeTags": [],
        "testAsLevel": 4, "sort": "resentlyCreated" }
    ],
    "activeTrainModeId": 41
  }
}
"""
}
