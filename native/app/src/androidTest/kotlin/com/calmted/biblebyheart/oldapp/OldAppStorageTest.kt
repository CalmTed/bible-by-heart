package com.calmted.biblebyheart.oldapp

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.oldapp.OldAppStorage.OldState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Reading the old app's state from an `RKStorage` file shaped like the one it leaves. */
class OldAppStorageTest {
    /** An empty folder of its own and the `RKStorage` path inside it, not created yet. */
    private fun newOldFile(name: String): File {
        val folder = File(DeviceTestRunner.appContext.cacheDir, "oldapp-$name")
        folder.deleteRecursively()
        folder.mkdirs()
        return File(folder, OldAppStorage.FILE_NAME)
    }

    /** Builds the file the way AsyncStorage does and writes [rows] (key to stored text) into it. */
    private fun writeOld(file: File, rows: Map<String, String>) {
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.execSQL("CREATE TABLE IF NOT EXISTS catalystLocalStorage (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        for ((key, value) in rows) {
            db.execSQL("INSERT OR REPLACE INTO catalystLocalStorage (key, value) VALUES (?, ?)", arrayOf(key, value))
        }
        db.close()
    }

    private fun envelope(state: String) = """{"rawData":$state}"""

    private val state = """{"version":"0.1.1","passages":[{"id":1,"verseText":"Господь мій пастир"}],"testsHistory":[]}"""

    @Test
    fun noFileMeansTheOldAppLeftNothing() {
        assertEquals(OldState.Absent, OldAppStorage.read(newOldFile("none")))
    }

    @Test
    fun aFileWithoutTheTableOrRowsMeansTheOldAppLeftNothing() {
        val noTable = newOldFile("no-table")
        SQLiteDatabase.openOrCreateDatabase(noTable, null).close()
        assertEquals(OldState.Absent, OldAppStorage.read(noTable))

        val noRows = newOldFile("no-rows")
        writeOld(noRows, mapOf("logs" to envelope("[]")))
        assertEquals(OldState.Absent, OldAppStorage.read(noRows))
    }

    @Test
    fun theStateIsTheRawDataOfTheDataRow() {
        val file = newOldFile("data")
        writeOld(file, mapOf("data" to envelope(state), "backup" to envelope("""{"version":"0.1.0"}""")))
        assertEquals(OldState.Found(Json.decode(state) as JsonObject, "data"), OldAppStorage.read(file))
    }

    @Test
    fun theBackupRowIsReadWhenTheDataRowCannotBe() {
        val broken = newOldFile("broken-data")
        writeOld(broken, mapOf("data" to """{"rawData":{"version":""", "backup" to envelope(state)))
        val fromBackup = OldAppStorage.read(broken) as OldState.Found
        assertEquals(Json.decode(state), fromBackup.state)
        assertEquals("backup", fromBackup.row)
        assertTrue(fromBackup.skipped.orEmpty(), fromBackup.skipped.orEmpty().startsWith("data: JsonException"))

        val notState = newOldFile("data-not-state")
        writeOld(notState, mapOf("data" to envelope("null"), "backup" to envelope(state)))
        assertEquals("backup", (OldAppStorage.read(notState) as OldState.Found).row)

        val missing = newOldFile("no-data-row")
        writeOld(missing, mapOf("backup" to envelope(state)))
        assertEquals("backup", (OldAppStorage.read(missing) as OldState.Found).row)
    }

    @Test
    fun rowsThatCannotBeReadAreReportedNotMistakenForNoData() {
        val file = newOldFile("unreadable")
        writeOld(file, mapOf("data" to "test", "backup" to """{"state":{}}"""))
        val result = OldAppStorage.read(file)
        assertTrue(result is OldState.Unreadable)
        val reason = (result as OldState.Unreadable).reason
        assertTrue(reason, "data:" in reason && "backup:" in reason)
    }

    @Test
    fun aValueLongerThanOnePieceArrivesWholeWithCharactersAcrossPieceEdges() {
        val file = newOldFile("pieces")
        val text = "Бо так полюбив Бог світ 🙏 — «амінь» ✝️ " .repeat(40)
        val longState = """{"version":"0.1.1","note":"$text"}"""
        writeOld(file, mapOf("data" to envelope(longState)))
        for (pieceLength in listOf(1, 7, 13, 1000)) {
            val found = OldAppStorage.read(file, pieceLength) as OldState.Found
            assertEquals(JsonString(text), found.state["note"])
        }
    }

    @Test
    fun aStateLargerThanOneCursorWindowIsRead() {
        val file = newOldFile("large")
        val history = (1..40_000).joinToString(",") { """{"i":$it,"pi":898389436,"td":[[1796029200000,1796029204000]],"l":10,"ww":[[1,"lovd"]]}""" }
        val largeState = """{"version":"0.1.1","testsHistory":[$history]}"""
        assertTrue(largeState.length > 3 * 1024 * 1024)
        writeOld(file, mapOf("data" to envelope(largeState)))
        val found = OldAppStorage.read(file) as OldState.Found
        assertEquals(Json.decode(largeState), found.state)
    }

    @Test
    fun aStateStillInThePendingWriteAheadLogIsRead() {
        val file = newOldFile("wal")
        val writer = SQLiteDatabase.openOrCreateDatabase(file, null)
        writer.use {
            it.enableWriteAheadLogging()
            it.execSQL("CREATE TABLE catalystLocalStorage (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            it.execSQL("INSERT INTO catalystLocalStorage (key, value) VALUES ('data', ?)", arrayOf(envelope(state)))
            assertTrue(File(file.path + "-wal").length() > 0)
            assertEquals(Json.decode(state), (OldAppStorage.read(file) as OldState.Found).state)
        }
    }

    @Test
    fun readingChangesNoFile() {
        val file = newOldFile("untouched")
        writeOld(file, mapOf("data" to envelope(state)))
        val folder = file.parentFile ?: error("no folder")
        val before = folder.listFiles().orEmpty().associate { it.name to it.readBytes() }
        OldAppStorage.read(file)
        val after = folder.listFiles().orEmpty().associate { it.name to it.readBytes() }
        assertEquals(before.keys, after.keys)
        for ((name, bytes) in before) assertArrayEquals(name, bytes, after[name])
    }

    @Test
    fun aFileWithADamagedPageIsReportedAndKept() {
        val file = newOldFile("damaged-page")
        writeOld(file, mapOf("data" to envelope(state)))
        val bytes = file.readBytes()
        assertTrue(bytes.size > 4096)
        for (i in 4096 until bytes.size) bytes[i] = (i * 31 + 7).toByte()
        file.writeBytes(bytes)
        assertTrue(OldAppStorage.read(file) is OldState.Unreadable)
        assertTrue(file.exists())
        assertArrayEquals(bytes, file.readBytes())
    }

    @Test
    fun aDamagedFileIsReportedAndKept() {
        val file = newOldFile("damaged")
        val garbage = ByteArray(8192) { (it * 31 + 7).toByte() }
        file.writeBytes(garbage)
        assertTrue(OldAppStorage.read(file) is OldState.Unreadable)
        assertTrue(file.exists())
        assertArrayEquals(garbage, file.readBytes())
    }
}
