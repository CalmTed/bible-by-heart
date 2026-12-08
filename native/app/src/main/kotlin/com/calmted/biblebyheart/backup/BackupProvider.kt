package com.calmted.biblebyheart.backup

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Serves the backup file to the app it is shared with, read-only, and nothing else. The provider
 * is not exported: another app reads the file only through the read grant the share intent
 * carries.
 */
class BackupProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val context = context ?: throw FileNotFoundException(uri.toString())
        if (mode != READ_MODE || uri.pathSegments != listOf(BackupFile.NAME)) {
            throw FileNotFoundException(uri.toString())
        }
        return ParcelFileDescriptor.open(
            File(BackupFile.folder(context), BackupFile.NAME),
            ParcelFileDescriptor.MODE_READ_ONLY,
        )
    }

    override fun getType(uri: Uri): String = BackupFile.MIME_TYPE

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException()

    private companion object {
        const val READ_MODE = "r"
    }
}
