package com.calmted.biblebyheart.backup

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * The backup file of the whole state: a copy of the database at its current version, kept in
 * the app's cache folder. Other apps reach it only through [BackupProvider], under the one
 * name [NAME].
 */
object BackupFile {
    /** The name the backup is kept under and served as. */
    const val NAME = "bible-by-heart-backup.db"

    /** The media type of the backup: a sqlite database. */
    const val MIME_TYPE = "application/x-sqlite3"

    private const val FOLDER = "backup"

    /** The folder the backup file is written to. */
    fun folder(context: Context): File = File(context.cacheDir, FOLDER)

    /** The authority of [BackupProvider]: the app's package id with a suffix, unique per install. */
    fun authority(context: Context): String = context.packageName + ".backup"

    /** The content address of the backup file. */
    fun uri(context: Context): Uri = Uri.Builder()
        .scheme("content")
        .authority(authority(context))
        .appendPath(NAME)
        .build()
}
