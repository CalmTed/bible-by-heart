package com.calmted.biblebyheart.backup

import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Storage
import org.junit.Test
import java.io.File

/**
 * Writes `backup-android.db`, the backup of [BackupSample] made by the app's own export, into
 * `fixtures/` of the app's cache, where `scripts/emulator.ps1 fixtures` takes it to the repo's
 * `fixtures/` for the iPhone app's tests. Its name does not end in `Test`, so only that command runs it.
 */
class BackupFixtures {
    @Test
    fun writeTheAndroidBackup() {
        val folder = File(DeviceTestRunner.appContext.cacheDir, FOLDER)
        Database.open(newFile("backup-fixture"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { BackupSample.NOW }
            BackupSample.write(parts)
            val made = BackupExport.write(parts, folder)
            val target = File(folder, BackupSample.ANDROID_FILE)
            target.delete()
            check(made.renameTo(target)) { "the backup could not be named ${target.name}" }
        }
    }

    private companion object {
        /** The folder in the app's cache the command takes the fixtures from. */
        const val FOLDER = "fixtures"
    }
}
