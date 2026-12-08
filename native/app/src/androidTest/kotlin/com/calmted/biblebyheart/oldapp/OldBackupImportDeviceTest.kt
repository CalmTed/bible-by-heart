package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Executor

/** Restoring a backup file the old app exported over the state, on the phone's own sqlite. */
class OldBackupImportDeviceTest {
    private val now = 1_800_000_000_000L
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }

    private fun passage(id: String, text: String) = Passage(
        id = id,
        updatedAt = 1L,
        createdAt = 1L,
        translationId = "ukr-turk",
        address = Address(42, 3, 16),
        text = text,
    )

    private fun storageOver(file: File) = Storage(file, inline) { now }

    private fun <T> read(storage: Storage, work: (Storage.Parts) -> T): T {
        var result: Result<T>? = null
        storage.run(work) { result = it }
        return result!!.getOrThrow()
    }

    private fun restore(storage: Storage, content: String): Result<Unit> {
        var result: Result<Unit>? = null
        OldBackupImport.restore(storage, content, now) { result = it }
        return result!!
    }

    private fun texts(storage: Storage): List<String> =
        read(storage) { parts -> parts.passages.all().map { it.text }.sorted() }

    /** The old app's backup envelope, as it writes the file. */
    private fun envelope(state: String, version: String = "0.1.1") =
        """{"app": "bible-by-heart", "exportedAt": $now, "stateVersion": "$version", "state": $state}"""

    private val oldTexts = listOf("", "На початку").sorted()

    @Test
    fun anEnvelopeFromTheOldAppReplacesTheStateWithItsRecords() {
        val live = newFile("old-backup-live")
        val storage = storageOver(live)
        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }

        assertTrue(restore(storage, envelope(OldSampleState.json)).isSuccess)

        assertEquals(oldTexts, texts(storage))
        read(storage) { parts ->
            assertEquals(listOf("Моя"), parts.namedTranslations.all().map { it.name })
            assertEquals(2, parts.history.all().size)
            // The old app's own data is marked as moved, so a start does not move it over this state.
            assertEquals(now, parts.device.oldAppMovedAt())
        }
        assertFalse(File(live.parentFile, live.name + ".restore").exists())
    }

    @Test
    fun aBareStateFromAnOlderVersionIsConvertedForward() {
        val live = newFile("old-backup-older")
        val storage = storageOver(live)

        val older = OldSampleState.json.replace("\"version\": \"0.1.1\"", "\"version\": \"0.1.0\"")
        assertTrue(restore(storage, older).isSuccess)

        assertEquals(oldTexts, texts(storage))
    }

    @Test
    fun aStateThatCannotBeConvertedLeavesTheStateAsItWas() {
        val live = newFile("old-backup-unconvertible")
        val storage = storageOver(live)
        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }

        val broken = OldSampleState.json.replace("\"l\": 50", "\"l\": 99")
        val error = restore(storage, envelope(broken)).exceptionOrNull()
        assertTrue("refused, got $error", error is OldStateException)

        assertEquals(listOf("Псалом 23"), texts(storage))
        assertFalse(Storage.beforeRestoreFile(live).exists())
    }

    @Test
    fun aFileThatIsNotAStateLeavesTheStateAsItWas() {
        val live = newFile("old-backup-garbage")
        val storage = storageOver(live)
        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }

        assertTrue(restore(storage, "not json").isFailure)
        assertTrue(restore(storage, "[1, 2, 3]").isFailure)
        assertTrue(restore(storage, """{"app": "bible-by-heart", "state": "text"}""").isFailure)

        assertEquals(listOf("Псалом 23"), texts(storage))
    }
}
