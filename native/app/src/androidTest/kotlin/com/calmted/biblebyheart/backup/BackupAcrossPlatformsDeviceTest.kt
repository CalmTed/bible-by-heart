package com.calmted.biblebyheart.backup

import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.Executor

/** A backup made by either app restores here with every record of [BackupSample]. */
class BackupAcrossPlatformsDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }

    /** Restores [backup] over a new storage and asserts it then holds the sample. */
    private fun assertRestoresTheSample(backup: File, name: String) {
        val storage = Storage(newFile("$name-live"), inline) { BackupSample.NOW }
        var restored: Result<Unit>? = null
        storage.restore(backup) { restored = it }
        assertTrue("restored: $restored", restored?.isSuccess == true)
        var held: Result<Unit>? = null
        storage.run({ parts -> BackupSample.assertHeldBy(parts) }) { held = it }
        held?.getOrThrow() ?: throw AssertionError("the storage did not answer at once")
    }

    @Test
    fun thisAppsBackupOfTheSampleRestoresWithEveryRecord() {
        val folder = File(DeviceTestRunner.appContext.cacheDir, "test-backup-sample")
        val backup = Database.open(newFile("backup-sample"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { BackupSample.NOW }
            BackupSample.write(parts)
            BackupExport.write(parts, folder)
        }
        assertRestoresTheSample(backup, "backup-sample")
    }

    /**
     * The iPhone app's backup comes in the test APK's assets from the repo's `fixtures/`, where
     * the iPhone app's tests write it. Until they first run it is missing, and the test is skipped.
     */
    @Test
    fun theIPhoneAppsBackupOfTheSampleRestoresWithEveryRecord() {
        val copy = newFile("backup-ios")
        val found = try {
            DeviceTestRunner.testContext.assets.open(BackupSample.IOS_FILE).use { input ->
                copy.outputStream().use { input.copyTo(it) }
            }
            true
        } catch (_: FileNotFoundException) {
            false
        }
        assumeTrue("fixtures/${BackupSample.IOS_FILE} is written by swift test in ios/Core", found)
        assertRestoresTheSample(copy, "backup-ios")
    }
}
