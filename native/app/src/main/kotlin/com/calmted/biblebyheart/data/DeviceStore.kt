package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

/**
 * What this device knows about its own copy of the state, never synced: one row per fact. Disk
 * work: run it on the [TaskExecutor], through [Storage].
 */
class DeviceStore internal constructor(private val db: SQLiteDatabase) {
    /** When the old app's data was moved over, or found absent; null while that is still to do. */
    fun oldAppMovedAt(): Long? =
        db.rawQuery("SELECT value FROM device WHERE key = ?", arrayOf(OLD_APP_MOVED_AT)).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val text = cursor.getString(0)
            text.toLongOrNull() ?: throw StoredDataException("unreadable $OLD_APP_MOVED_AT: $text")
        }

    fun setOldAppMovedAt(at: Long) {
        val values = ContentValues().apply {
            put("key", OLD_APP_MOVED_AT)
            put("value", at.toString())
        }
        db.insertWithOnConflict("device", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private companion object {
        /** Never renamed: a device that has moved its old data keeps this row. */
        const val OLD_APP_MOVED_AT = "old-app-moved-at"
    }
}
