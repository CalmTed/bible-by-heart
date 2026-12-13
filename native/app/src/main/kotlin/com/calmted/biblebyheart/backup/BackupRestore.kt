package com.calmted.biblebyheart.backup

import android.content.Context
import android.net.Uri
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.oldapp.OldBackupImport
import java.io.File
import java.io.IOException

/**
 * Restores a backup file the person picked: a copy of this app's database, or a file the old app
 * exported. The file is copied into the cache on a worker first; a database goes to
 * [Storage.restore], anything else is read as the old app's backup by [OldBackupImport].
 */
object BackupRestore {
    /**
     * Restores the file at [uri] over the whole state. The result reaches [onResult] on the main
     * thread; on a failure the state stays as it was.
     */
    fun start(storage: Storage, context: Context, uri: Uri, now: Long, onResult: (Result<Unit>) -> Unit) {
        val resolver = context.applicationContext.contentResolver
        val copy = File(context.cacheDir, COPY_NAME)
        val done: (Result<Unit>) -> Unit = { result ->
            copy.delete()
            onResult(result)
        }
        TaskExecutor.forApp().run({ copyAndRead(resolver, uri, copy) }) { read ->
            read.fold(
                onSuccess = { kind ->
                    when (kind) {
                        is Kind.Database -> storage.restore(copy, done)
                        is Kind.OldApp -> OldBackupImport.restore(storage, kind.text, now, done)
                    }
                },
                onFailure = { error ->
                    copy.delete()
                    onResult(Result.failure(error))
                },
            )
        }
    }

    /** What the picked file holds: a database copy, or the text of an old-app backup. */
    private sealed class Kind {
        object Database : Kind()
        class OldApp(val text: String) : Kind()
    }

    /** Runs on a worker: copies [uri] to [copy] and says what it holds. */
    private fun copyAndRead(resolver: android.content.ContentResolver, uri: Uri, copy: File): Kind {
        val input = resolver.openInputStream(uri) ?: throw IOException("the backup file could not be opened")
        input.use { source -> copy.outputStream().use { source.copyTo(it) } }
        return if (startsAsDatabase(copy)) Kind.Database else Kind.OldApp(copy.readText())
    }

    private fun startsAsDatabase(file: File): Boolean {
        val head = ByteArray(SQLITE_HEADER.size)
        val read = file.inputStream().use { it.read(head) }
        return read == SQLITE_HEADER.size && head.contentEquals(SQLITE_HEADER)
    }

    /** The name the picked file is copied under in the cache. */
    private const val COPY_NAME = "bible-by-heart-restore.file"

    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
}
