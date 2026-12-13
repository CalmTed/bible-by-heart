package com.calmted.biblebyheart.backup

import android.content.Context
import android.net.Uri
import com.calmted.biblebyheart.data.Storage
import java.io.File
import java.io.IOException

/** Makes the backup file of the whole state. */
object BackupExport {
    /**
     * Makes the backup file from the stores in [storage] on its worker thread, then hands its
     * content address to [onReady] on the main thread. A failure reaches [onReady] too.
     */
    fun start(storage: Storage, context: Context, onReady: (Result<Uri>) -> Unit) {
        val folder = BackupFile.folder(context)
        val appContext = context.applicationContext
        storage.runFor(Storage.BACKUP_TAG, { parts -> write(parts, folder) }) { result ->
            onReady(result.map { BackupFile.uri(appContext) })
        }
    }

    /**
     * Writes the copy into [folder] under [BackupFile.NAME], replacing the copy made before. The
     * copy is written beside it first and renamed into place, so a reader never sees half of it.
     */
    internal fun write(parts: Storage.Parts, folder: File): File {
        folder.mkdirs()
        val target = File(folder, BackupFile.NAME)
        val temp = File(folder, BackupFile.NAME + ".tmp")
        if (temp.isFile) temp.delete()
        try {
            parts.copyTo(temp)
            if (!temp.renameTo(target)) throw IOException("the backup file could not be written")
        } finally {
            if (temp.exists()) temp.delete()
        }
        return target
    }
}
