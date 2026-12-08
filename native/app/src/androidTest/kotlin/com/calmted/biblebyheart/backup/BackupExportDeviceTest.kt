package com.calmted.biblebyheart.backup

import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.rows
import com.calmted.biblebyheart.data.Storage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException

/** The backup file made from the phone's own database, read back through the provider. */
class BackupExportDeviceTest {
    private val context get() = DeviceTestRunner.appContext

    private fun passage(id: String, text: String) = Passage(
        id = id,
        updatedAt = 1L,
        createdAt = 1L,
        translationId = "ukr-turk",
        address = Address(42, 3, 16),
        text = text,
    )

    /** Copies what the provider serves for [uri] into a file and opens it as a database. */
    private fun readBack(uri: Uri): SQLiteDatabase {
        val copy = File(context.cacheDir, "test-backup-readback.db")
        SQLiteDatabase.deleteDatabase(copy)
        context.contentResolver.openInputStream(uri)!!.use { input ->
            copy.outputStream().use { input.copyTo(it) }
        }
        return SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    @Test
    fun theBackupFileReadsBackAsTheWholeDatabaseAtItsVersion() {
        val db = Database.open(newFile("backup-export"), AppSchema.schema)
        db.use {
            val parts = Storage.Parts(db) { 1L }
            parts.passages.save(passage("p1", "Бо так полюбив Бог світ"))
            val uri = BackupFile.uri(context)
            BackupExport.write(parts, BackupFile.folder(context))

            readBack(uri).use { copy ->
                assertEquals(AppSchema.schema.version, copy.version)
                assertEquals(
                    listOf(listOf("p1", "Бо так полюбив Бог світ")),
                    rows(copy, "SELECT id, text FROM passages"),
                )
            }
        }
    }

    @Test
    fun aLaterBackupReplacesTheEarlierOneWithTheRecordsOfNow() {
        val db = Database.open(newFile("backup-replace"), AppSchema.schema)
        db.use {
            val parts = Storage.Parts(db) { 1L }
            parts.passages.save(passage("p1", "Псалом 23"))
            BackupExport.write(parts, BackupFile.folder(context))
            parts.passages.save(passage("p2", "Псалом 24"))
            BackupExport.write(parts, BackupFile.folder(context))

            readBack(BackupFile.uri(context)).use { copy ->
                assertEquals(
                    listOf(listOf("p1"), listOf("p2")),
                    rows(copy, "SELECT id FROM passages ORDER BY id"),
                )
            }
        }
    }

    @Test
    fun theProviderServesOnlyTheBackupFileName() {
        val other = Uri.parse("content://${BackupFile.authority(context)}/other.db")
        assertThrows(FileNotFoundException::class.java) {
            context.contentResolver.openFileDescriptor(other, "r")
        }
    }

    @Test
    fun theProviderRefusesToWrite() {
        assertThrows(FileNotFoundException::class.java) {
            context.contentResolver.openFileDescriptor(BackupFile.uri(context), "rw")
        }
    }

    @Test
    fun theShareIntentCarriesTheBackupWithAReadGrant() {
        val uri = BackupFile.uri(context)
        val intent = BackupShare.intent(uri)
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals(BackupFile.MIME_TYPE, intent.type)
        assertEquals(uri, intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals(uri, intent.clipData?.getItemAt(0)?.uri)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }
}
