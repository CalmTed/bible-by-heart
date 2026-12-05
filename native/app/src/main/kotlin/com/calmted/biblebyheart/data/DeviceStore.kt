package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

/**
 * What this device knows about its own copy of the state, never synced: one row per fact. Disk
 * work: run it on the [TaskExecutor], through [Storage].
 */
class DeviceStore internal constructor(private val db: SQLiteDatabase) {
    /** When the old app's data was moved over, or found absent; null while that is still to do. */
    fun oldAppMovedAt(): Long? = time(OLD_APP_MOVED_AT)

    fun setOldAppMovedAt(at: Long) = setTime(OLD_APP_MOVED_AT, at)

    /**
     * When the old app's daily copy was last changed, if only that copy could be moved; null when
     * its latest data was moved, or nothing was.
     */
    fun oldAppCopiedAt(): Long? = time(OLD_APP_COPIED_AT)

    fun setOldAppCopiedAt(at: Long) = setTime(OLD_APP_COPIED_AT, at)

    /** When the person went on from the note about the old app's daily copy; null while it is unseen. */
    fun copyNoteSeenAt(): Long? = time(COPY_NOTE_SEEN_AT)

    fun setCopyNoteSeenAt(at: Long) = setTime(COPY_NOTE_SEEN_AT, at)

    private fun time(key: String): Long? =
        db.rawQuery("SELECT value FROM device WHERE key = ?", arrayOf(key)).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val text = cursor.getString(0)
            text.toLongOrNull() ?: throw StoredDataException("unreadable $key: $text")
        }

    private fun setTime(key: String, at: Long) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", at.toString())
        }
        db.insertWithOnConflict("device", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private companion object {
        // Never renamed: a device that has moved its old data keeps these rows.
        const val OLD_APP_MOVED_AT = "old-app-moved-at"
        const val OLD_APP_COPIED_AT = "old-app-copied-at"
        const val COPY_NOTE_SEEN_AT = "copy-note-seen-at"
    }
}
